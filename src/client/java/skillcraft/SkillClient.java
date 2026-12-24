package skillcraft;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class SkillClient implements ClientModInitializer {
    static SkillPackets.Snapshot snapshot;
    static SkillBindings bindings;
    static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("skillcraft");

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SkillPackets.Snapshot.TYPE, (packet, context) -> {
            snapshot = packet;
            DustAccess.clientLocks = packet.dustLocks();
            Creation.clientCreationLocked = packet.locked()[Skill.CREATION.ordinal()];
            int flight = Skill.FLIGHT.ordinal();
            SkillFlight.clientLevel = packet.enabled()[flight] ? packet.levels()[flight] : 0;
            int excavation = Skill.EXCAVATION.ordinal();
            Skillcraft.clientExcavation = packet.enabled()[excavation] ? packet.levels()[excavation] : 0;
            Immunity.clientMask = packet.enabled()[Skill.IMMUNITY.ordinal()] ? packet.immunities() : 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            snapshot = null;
            DustAccess.clientLocks = 0;
            Creation.clientCreationLocked = false;
            SkillFlight.clientLevel = 0;
            Skillcraft.clientExcavation = 0;
            Immunity.clientMask = 0;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (bindings == null) bindings = new SkillBindings(client.gameDirectory.toPath());
            bindings.tick(client);
        });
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
            send(0, switch (binding) {
                case 1 -> SkillPackets.Action.HOOK_FIRE;
                case 2 -> SkillPackets.Action.HOOK_CANCEL;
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




