package skillcraft;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

public final class ProjectileInstantKill {
    private record Impact(Projectile projectile, Entity target) {}

    private static final ThreadLocal<Impact> SUPPRESSED_DAMAGE = new ThreadLocal<>();

    private ProjectileInstantKill() {}

    public static boolean apply(Projectile projectile, Entity target) {
        if (!(projectile.level() instanceof ServerLevel level)
                || !(projectile.getOwner() instanceof ServerPlayer attacker)
                || attacker.isSpectator() || target == attacker || !target.isAlive()) return false;

        var offhand = attacker.getOffhandItem();
        boolean useDust = offhand.is(Creation.forgottenDust)
            && DustAccess.OTHERWORLDLY.allowed(attacker, DustAccess.ACTION);
        var skills = Skillcraft.state(attacker);
        if (!useDust && skills.active(Skill.INSTANT_KILL) == 0) return false;
        if (!Skillcraft.instantKill(attacker, target, level)) return false;

        if (useDust) {
            attacker.setItemInHand(InteractionHand.OFF_HAND, offhand.copyWithCount(offhand.getCount() - 1));
            attacker.containerMenu.broadcastChanges();
        } else {
            skills.consume(Skill.INSTANT_KILL);
            Skillcraft.sync(attacker);
        }
        return true;
    }

    public static void guardNativeImpact(Projectile projectile, Entity target, Runnable impact) {
        var previous = SUPPRESSED_DAMAGE.get();
        SUPPRESSED_DAMAGE.set(new Impact(projectile, target));
        try {
            impact.run();
        } finally {
            if (previous == null) SUPPRESSED_DAMAGE.remove();
            else SUPPRESSED_DAMAGE.set(previous);
        }
    }

    public static boolean suppresses(Entity target, DamageSource source) {
        var impact = SUPPRESSED_DAMAGE.get();
        return impact != null && target == impact.target() && source.getDirectEntity() == impact.projectile();
    }
}
