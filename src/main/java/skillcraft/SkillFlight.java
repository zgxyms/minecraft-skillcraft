package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class SkillFlight {
    public static int clientLevel;

    private SkillFlight() {}

    public interface Glider {
        boolean skillcraft$isSkillGliding();
    }

    public static int level(Player player) {
        if (player instanceof ServerPlayer server) return Skillcraft.state(server).active(Skill.FLIGHT);
        return player.isLocalPlayer() ? clientLevel : 0;
    }

    public static boolean wantsFlight(Player player) {
        boolean crouch = player instanceof ServerPlayer server
            ? server.getLastClientInput().shift() : player.isShiftKeyDown();
        return crouch && level(player) > 0 && player.isAlive() && !player.onGround()
            && !player.isPassenger() && !player.isSpectator() && !player.isSleeping()
            && !player.getAbilities().flying && !player.isInWater() && !player.isInLava()
            && !player.onClimbable() && !player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION);
    }

    public static int multiplier(Player player) {
        return ((Glider) player).skillcraft$isSkillGliding() ? Math.max(1, level(player)) : 1;
    }
}
