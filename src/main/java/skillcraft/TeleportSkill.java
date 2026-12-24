package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class TeleportSkill {
    private TeleportSkill() {}

    public static int range(int level) {
        return level <= 5 ? level * 20 : 100 + (level - 5) * 100;
    }

    static void use(ServerPlayer player) {
        int level = Skillcraft.state(player).active(Skill.TELEPORT);
        if (level == 0 || !player.isAlive() || player.isSpectator() || player.isPassenger()) return;

        var world = player.level();
        Vec3 from = player.getEyePosition();
        Vec3 direction = player.getLookAngle();
        Vec3 end = from.add(direction.scale(range(level)));
        var hit = world.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean block = hit.getType() == HitResult.Type.BLOCK;
        Vec3 target = block ? hit.getLocation() : end;
        if (block) {
            var face = hit.getDirection();
            double offset = face == net.minecraft.core.Direction.DOWN ? player.getBbHeight() + .01
                : face == net.minecraft.core.Direction.UP ? .01 : player.getBbWidth() / 2 + .01;
            target = target.add(face.getStepX() * offset, face.getStepY() * offset, face.getStepZ() * offset);
        } else {
            target = target.subtract(0, player.getEyeHeight(), 0);
        }
        double maxBacktrack = Math.min(3, from.distanceTo(hit.getLocation()));
        int tries = (int) Math.floor(maxBacktrack * 4);
        for (int i = 0; i <= tries; i++) {
            Vec3 landing = target.subtract(direction.scale(i / 4.0));
            var bounds = player.getBoundingBox().move(landing.subtract(player.position()));
            if (bounds.minY < world.getMinY() || bounds.maxY > world.getMaxY() + 1
                    || !world.getWorldBorder().isWithinBounds(bounds)
                    || world.getBlockCollisions(player, bounds).iterator().hasNext()) continue;
            player.connection.teleport(landing.x, landing.y, landing.z, player.getYRot(), player.getXRot());
            player.resetFallDistance();
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20));
            return;
        }
    }
}
