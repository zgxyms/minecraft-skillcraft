package skillcraft;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class SkillClient implements ClientModInitializer {
    static SkillPackets.Snapshot snapshot;
    static KeyMapping menu;
    private KeyMapping fireHook;
    private KeyMapping cancelHook;
    private KeyMapping miningMode;

    @Override
    public void onInitializeClient() {
        menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skillcraft.menu",
            InputConstants.KEY_Y, KeyMapping.Category.register(Identifier.fromNamespaceAndPath("skillcraft", "skills"))));
        var category = menu.getCategory();
        fireHook = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skillcraft.hook_fire",
            InputConstants.KEY_G, category));
        cancelHook = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skillcraft.hook_cancel",
            InputConstants.KEY_H, category));
        miningMode = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skillcraft.mining_mode",
            InputConstants.KEY_J, category));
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
            while (fireHook.consumeClick()) send(0, SkillPackets.Action.HOOK_FIRE);
            while (cancelHook.consumeClick()) send(0, SkillPackets.Action.HOOK_CANCEL);
            while (miningMode.consumeClick()) send(0, SkillPackets.Action.MINING_MODE);
            while (menu.consumeClick()) {
                if (client.player != null && client.gui.screen() == null
                        && ClientPlayNetworking.canSend(SkillPackets.Action.TYPE)) {
                    send(0, 5);
                    client.gui.setScreen(new SkillScreen());
                }
            }
        });
    }

    static void send(int skill, int operation) {
        if (ClientPlayNetworking.canSend(SkillPackets.Action.TYPE)) {
            ClientPlayNetworking.send(new SkillPackets.Action(skill, operation));
        }
    }
}




