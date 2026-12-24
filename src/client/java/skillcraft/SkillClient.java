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

    @Override
    public void onInitializeClient() {
        menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skillcraft.menu",
            InputConstants.KEY_Y, KeyMapping.Category.register(Identifier.fromNamespaceAndPath("skillcraft", "skills"))));
        ClientPlayNetworking.registerGlobalReceiver(SkillPackets.Snapshot.TYPE, (packet, context) -> {
            snapshot = packet;
            int excavation = Skill.EXCAVATION.ordinal();
            Skillcraft.clientExcavation = packet.enabled()[excavation] ? packet.levels()[excavation] : 0;
            Immunity.clientMask = packet.enabled()[Skill.IMMUNITY.ordinal()] ? packet.immunities() : 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            snapshot = null;
            Skillcraft.clientExcavation = 0;
            Immunity.clientMask = 0;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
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



