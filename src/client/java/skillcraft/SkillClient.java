package skillcraft;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class SkillClient implements ClientModInitializer {
    static SkillPackets.Snapshot snapshot;
    static SkillBindings bindings;
    static boolean heatRayHeld;
    static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("skillcraft");

    @Override
    public void onInitializeClient() {
        HeatRayRendering.register();
        HeatRayHud.register();
        ClientPlayNetworking.registerGlobalReceiver(SkillPackets.ToggleFeedback.TYPE, (packet, context) -> {
            if (context.client().gui.screen() instanceof SkillScreen screen) screen.showToggleFeedback(packet.text());
            else context.client().gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal(packet.text()), false);
        });
        ClientPlayNetworking.registerGlobalReceiver(SkillPackets.ImpactRules.TYPE,
            (packet, context) -> SavageImpact.setClientRules(packet));
        ClientPlayNetworking.registerGlobalReceiver(SkillPackets.RayCharge.TYPE,
            (packet, context) -> HeatRayHud.receive(context.client(), packet));
        ClientPlayNetworking.registerGlobalReceiver(SkillPackets.RayBeam.TYPE,
            (packet, context) -> HeatRayRendering.receive(context.client(), packet));
        ClientPlayNetworking.registerGlobalReceiver(SkillPackets.Snapshot.TYPE, (packet, context) -> {
            snapshot = packet;
            DustAccess.clientLocks = packet.dustLocks();
            Creation.clientCreationLocked = packet.locked()[Skill.CREATION.ordinal()];
            int flight = Skill.FLIGHT.ordinal();
            SkillFlight.clientLevel = packet.enabled()[flight] ? packet.levels()[flight] : 0;
            int excavation = Skill.EXCAVATION.ordinal();
            Skillcraft.clientExcavation = packet.enabled()[excavation] ? packet.levels()[excavation] : 0;
            Immunity.clientMask = packet.immunities();
            int impact = Skill.SAVAGE_IMPACT.ordinal();
            SavageImpact.setClientActive(packet.enabled()[impact] && packet.levels()[impact] > 0);
            int fluidWalk = Skill.FLUID_WALK.ordinal();
            Skillcraft.clientFluidWalk = packet.enabled()[fluidWalk] && packet.levels()[fluidWalk] > 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            snapshot = null;
            heatRayHeld = false;
            HeatRayHud.clear();
            HeatRayRendering.tick(null);
            DustAccess.clientLocks = 0;
            Creation.clientCreationLocked = false;
            SkillFlight.clientLevel = 0;
            Skillcraft.clientExcavation = 0;
            Immunity.clientMask = 0;
            SavageImpact.setClientActive(false);
            SavageImpact.setClientRules(null);
            Skillcraft.clientFluidWalk = false;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (bindings == null) bindings = new SkillBindings(client.gameDirectory.toPath());
            bindings.tick(client);
            HeatRayRendering.tick(client.level);
        });
    }

    static void updateHeatRay(net.minecraft.client.Minecraft client, boolean held) {
        int index = Skill.HEAT_RAY.ordinal();
        held &= snapshot != null && snapshot.enabled()[index] && snapshot.levels()[index] > 0
            && ClientPlayNetworking.canSend(SkillPackets.RayInput.TYPE);
        if (held || heatRayHeld && ClientPlayNetworking.canSend(SkillPackets.RayInput.TYPE)) {
            ClientPlayNetworking.send(new SkillPackets.RayInput(held));
        }
        heatRayHeld = held;
        if (!held) {
            HeatRayRendering.removeOwn(client);
            HeatRayHud.clear();
        }
    }

    static void runBinding(net.minecraft.client.Minecraft client, int binding) {
        if (binding == 0) {
            if (client.gui.screen() instanceof SkillScreen screen) {
                screen.onClose();
            } else if (ClientPlayNetworking.canSend(SkillPackets.Action.TYPE)) {
                send(0, 5);
                client.gui.setScreen(new SkillScreen());
            }
        } else if (client.gui.screen() == null) {
            if (binding >= SkillBindings.TOGGLE_START) {
                send(binding - SkillBindings.TOGGLE_START, 4);
                return;
            }
            send(0, switch (binding) {
                case 1 -> SkillPackets.Action.TELEPORT;
                default -> SkillPackets.Action.MINING_MODE;
            });
        }
    }

    static void send(int skill, int operation) {
        if (ClientPlayNetworking.canSend(SkillPackets.Action.TYPE)) {
            ClientPlayNetworking.send(new SkillPackets.Action(skill, operation));
        }
    }
}




