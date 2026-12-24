package skillcraft;

import com.mojang.math.Transformation;
import java.util.Map;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import skillcraft.mixin.HookDisplayAccessor;
import skillcraft.mixin.RopeBlockAccessor;
import skillcraft.mixin.RopeTransformAccessor;
import net.minecraft.world.level.block.Blocks;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class Grapple {
    private static final Map<ServerPlayer, Hook> HOOKS = new HashMap<>();

    private Grapple() {}

    private static final class Hook {
        final ServerLevel world;
        final Vec3 direction;
        final Display.ItemDisplay model;
        final Display.BlockDisplay rope;
        Vec3 head;
        Vec3 pull = Vec3.ZERO;
        double remaining;
        BlockPos block;
        Entity target;

        Hook(ServerPlayer player, double range) {
            world = player.level();
            direction = player.getLookAngle();
            head = player.getEyePosition();
            remaining = range;
            model = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, world) {
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            };
            ((HookDisplayAccessor) model).skillcraft$hookItem(new ItemStack(Items.TRIPWIRE_HOOK));
            model.snapTo(head, player.getYRot(), player.getXRot());
            world.addFreshEntity(model);
            rope = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, world) {
                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            };
            ((RopeBlockAccessor) rope).skillcraft$apply(Blocks.STRIPPED_OAK_LOG.defaultBlockState());
            drawRope(this, handPosition(player));
            world.addFreshEntity(rope);
        }
    }

    static void cancel(ServerPlayer player) {
        Hook hook = remove(player);
        if (hook != null && hook.block != null && player.isAlive() && hook.world == player.level()) {
            player.setDeltaMovement(hook.pull);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
    }

    static Hook remove(ServerPlayer player) {
        Hook hook = HOOKS.remove(player);
        if (hook != null) {
            hook.model.discard();
            hook.rope.discard();
        }
        return hook;
    }

    static void fire(ServerPlayer player) {
        cancel(player);
        int level = Skillcraft.state(player).active(Skill.GRAPPLE);
        if (level > 0 && player.isAlive() && !player.isSpectator() && !player.isPassenger()) {
            HOOKS.put(player, new Hook(player, level * Skillcraft.config().hookRange()));
        }
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Hook hook = HOOKS.get(player);
            if (hook == null) continue;
            int level = Skillcraft.state(player).active(Skill.GRAPPLE);
            if (level <= 0 || !player.isAlive() || player.isSpectator() || player.isPassenger()
                    || player.level() != hook.world || !tickHook(player, hook, level)) {
                cancel(player);
            }
        }
    }

    private static boolean tickHook(ServerPlayer player, Hook hook, int level) {
        var world = hook.world;
        double speed = level * Skillcraft.config().hookSpeed() / 20;
        Vec3 origin = player.getEyePosition();
        if (hook.target != null) {
            var target = hook.target;
            if (!canPull(player, target) || target.level() != world) return false;
            hook.head = target.getBoundingBox().getCenter();
            Vec3 delta = player.position().subtract(target.position());
            if (delta.lengthSqr() < 1.44) return false;
            target.setDeltaMovement(delta.normalize().scale(Math.min(speed, delta.length() - 1)));
            target.hurtMarked = true;
        } else if (hook.block != null) {
            if (!world.hasChunkAt(hook.block) || world.getBlockState(hook.block).getCollisionShape(world, hook.block).isEmpty()) return false;
            Vec3 delta = hook.head.subtract(origin);
            Vec3 step = delta.normalize().scale(Math.min(speed, Math.max(0, delta.length() - 0.24)));
            Vec3 next = origin.add(step);
            if (step.lengthSqr() > 0 && clip(player, origin, next).getType() != HitResult.Type.MISS) return false;
            hook.pull = step;
            // Move along the clear hook line even where the player's full bounding box would collide.
            player.connection.teleport(new PositionMoveRotation(player.position().add(step), Vec3.ZERO, 0, 0), Relative.ROTATION);
            if (step.lengthSqr() > 0 && obstructedBody(player, step) && !player.isInWall()) {
                player.hurtServer(world, player.damageSources().inWall(), 1);
            }
        } else {
            if (hook.remaining <= 0) return false;
            double distance = Math.min(3, hook.remaining);
            Vec3 end = hook.head.add(hook.direction.scale(distance));
            if (!world.hasChunkAt(BlockPos.containing(end))) return false;
            var block = clip(player, hook.head, end);
            Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
            var entity = ProjectileUtil.getEntityHitResult(player, hook.head, stop,
                new AABB(hook.head, stop).inflate(0.45), candidate -> candidate != player && candidate.isPickable(),
                hook.head.distanceToSqr(stop));
            if (entity != null) {
                if (!canPull(player, entity.getEntity())) return false;
                hook.target = entity.getEntity();
                hook.head = entity.getLocation();
            } else {
                hook.head = stop;
                if (block.getType() != HitResult.Type.MISS) hook.block = block.getBlockPos();
            }
            if (hook.block != null || hook.target != null)
                world.sendParticles(ParticleTypes.CRIT, hook.head.x, hook.head.y, hook.head.z, 8, 0.12, 0.12, 0.12, 0.14);
            hook.remaining -= distance;
        }
        draw(hook, handPosition(player));
        return true;
    }

    private static boolean obstructedBody(ServerPlayer player, Vec3 movement) {
        int samples = Math.min(128, Math.max(1, (int) Math.ceil(movement.length() * 4)));
        var box = player.getBoundingBox();
        for (int i = 0; i <= samples; i++) {
            var at = box.move(movement.scale(-i / (double) samples));
            if (player.level().getBlockCollisions(player, at).iterator().hasNext()) return true;
        }
        return false;
    }

    private static boolean canPull(ServerPlayer player, Entity entity) {
        return entity.isAlive() && (!(entity instanceof ServerPlayer other) || (!other.isSpectator()
            && Skillcraft.state(player).active(Skill.GRAPPLE) > Skillcraft.state(other).level(Skill.GRAPPLE)));
    }

    private static net.minecraft.world.phys.BlockHitResult clip(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    private static Vec3 handPosition(ServerPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        double side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.28 : -0.28;
        return player.getEyePosition().add(-Math.cos(yaw) * side, -0.34, -Math.sin(yaw) * side);
    }

    private static void drawRope(Hook hook, Vec3 origin) {
        hook.rope.setPos(origin);
        Vec3 delta = hook.head.subtract(origin);
        Vec3 axis = delta.normalize();
        float width = 0.035f;
        Quaternionf rotation = delta.lengthSqr() < 1e-8 ? new Quaternionf()
            : new Quaternionf().rotationTo(0, 1, 0, (float) axis.x, (float) axis.y, (float) axis.z);
        var translation = rotation.transform(new Vector3f(-width / 2, 0, -width / 2));
        var scale = new Vector3f(width, (float) delta.length(), width);
        ((RopeTransformAccessor) hook.rope).skillcraft$apply(new Transformation(translation, rotation, scale, null));
    }

    private static void draw(Hook hook, Vec3 origin) {
        hook.model.setPos(hook.head);
        drawRope(hook, origin);
        if (hook.block == null && hook.target == null) {
            hook.world.sendParticles(ParticleTypes.ELECTRIC_SPARK, hook.head.x, hook.head.y, hook.head.z,
                4, 0.10, 0.10, 0.10, 0.025);
        }
    }
}
