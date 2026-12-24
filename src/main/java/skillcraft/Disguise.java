package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

public final class Disguise {
    private Disguise() {}

    public static boolean enabled(LivingEntity target) {
        return target instanceof ServerPlayer player && Skillcraft.state(player).active(Skill.DISGUISE) > 0;
    }

    public static boolean suppresses(LivingEntity mob, LivingEntity target) {
        return mob instanceof Mob && enabled(target) && mob.getLastHurtByMob() != target;
    }
}
