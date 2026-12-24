package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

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

    public static boolean canBoost(Player player) {
        return player.getMainHandItem().isEmpty() && player.isFallFlying()
            && wantsFlight(player) && ((Glider) player).skillcraft$isSkillGliding();
    }

    static void boost(ServerPlayer player) {
        if (!canBoost(player)) return;
        var world = player.level();
        if (player.dropAllLeashConnections(null)) {
            world.playSound(null, player, SoundEvents.LEAD_BREAK, SoundSource.NEUTRAL, 1, 1);
        }
        var rocket = new ItemStack(Items.FIREWORK_ROCKET);
        Projectile.spawnProjectile(new FireworkRocketEntity(world, rocket, player), world, rocket);
    }

    public static int multiplier(Player player) {
        return ((Glider) player).skillcraft$isSkillGliding() ? Math.max(1, level(player)) : 1;
    }
}
