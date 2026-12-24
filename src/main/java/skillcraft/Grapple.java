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
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.MoverType;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class Grapple {
    private static final Map<ServerPlayer, Hook> HOOKS = new HashMap<>();

    private Grapple() {}

    private static final class Hook {
        final ServerLevel world;
        final Vec3 direction;
        final GrappleStats stats;
        final boolean ender;
        final Display.ItemDisplay model;
        final Display.BlockDisplay rope;
        Vec3 head;
        Vec3 pull = Vec3.ZERO;
        boolean retracting;
        boolean jumpHeld;
        double remaining;
        BlockPos block;

        Hook(ServerPlayer player, int level) {
            world = player.level();
            direction = player.getLookAngle();
            head = player.getEyePosition();
            stats = GrappleStats.forLevel(level);
            ender = level >= 4;
            remaining = stats.range();
            jumpHeld = player.getLastClientInput().jump();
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
            var material = switch (level) {
                case 1 -> Blocks.STRIPPED_OAK_LOG;
                case 2 -> Blocks.IRON_BLOCK;
                case 3 -> Blocks.DIAMOND_BLOCK;
                default -> Blocks.AIR;
            };
            ((RopeBlockAccessor) rope).skillcraft$apply(material.defaultBlockState());
            if (!ender) {
                drawRope(this, waist(player));
                world.addFreshEntity(rope);
            }
        }
    }

    static void cancel(ServerPlayer player) {
        Hook hook = HOOKS.get(player);
        if (hook != null) hook.retracting = true;
    }

    static void remove(ServerPlayer player) {
        Hook hook = HOOKS.remove(player);
        if (hook != null) {
            hook.model.discard();
            hook.rope.discard();
        }
    }

    static void fire(ServerPlayer player) {
        int level = Skillcraft.state(player).active(Skill.GRAPPLE);
        if (level > 0 && player.isAlive() && !player.isSpectator() && !player.isPassenger()) {
            remove(player);
            HOOKS.put(player, new Hook(player, level));
        }
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Hook hook = HOOKS.get(player);
            if (hook == null) continue;
            if (Skillcraft.state(player).active(Skill.GRAPPLE) <= 0 || !player.isAlive()
                    || player.isSpectator() || player.isPassenger() || player.level() != hook.world
                    || !tickHook(player, hook)) {
                remove(player);
            }
        }
    }

    private static boolean tickHook(ServerPlayer player, Hook hook) {
        Vec3 origin = waist(player);
        boolean jump = player.getLastClientInput().jump();
        boolean jumpPressed = jump && !hook.jumpHeld;
        hook.jumpHeld = jump;

        if (!hook.retracting && hook.block != null) {
            if (!hook.world.hasChunkAt(hook.block) || hook.world.getBlockState(hook.block).isAir()) {
                hook.retracting = true;
            } else if (jumpPressed) {
                Vec3 launch = new Vec3(hook.pull.x, Math.max(0.75, hook.pull.y), hook.pull.z);
                player.setDeltaMovement(reduceBlockedAxes(player, origin, launch));
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                hook.retracting = true;
            } else {
                pull(player, hook, origin);
            }
        }
        if (hook.retracting) {
            Vec3 toPlayer = waist(player).subtract(hook.head);
            if (toPlayer.length() < 5) return false;
            double speed = hook.stats.launchSpeed() / 10.0 + player.getDeltaMovement().length();
            hook.head = hook.head.add(limit(toPlayer, speed));
        } else if (hook.block == null) {
            fly(player, hook);
        }
        draw(hook, waist(player));
        return true;
    }

    private static void pull(ServerPlayer player, Hook hook, Vec3 origin) {
        Vec3 pull = reduceBlockedAxes(player, origin, hook.head.subtract(origin));
        Vec3 motion = limit(pull, hook.stats.pullSpeed() / 20.0);
        if (motion.lengthSqr() < 0.0025) motion = Vec3.ZERO;
        Vec3 before = player.position();
        player.resetFallDistance();
        player.setOnGround(false);
        // Apply the full player hitbox collision before correcting client movement.
        boolean noPhysics = player.noPhysics;
        try {
            player.noPhysics = false;
            player.move(MoverType.SELF, motion);
        } finally {
            player.noPhysics = noPhysics;
        }
        hook.pull = player.position().subtract(before);
        player.connection.teleport(new PositionMoveRotation(player.position(), Vec3.ZERO, 0, 0), Relative.ROTATION);
    }

    private static Vec3 reduceBlockedAxes(ServerPlayer player, Vec3 from, Vec3 vector) {
        return new Vec3(reduceAxis(player, from, new Vec3(vector.x, 0, 0), vector.x, 1),
            reduceAxis(player, from, new Vec3(0, vector.y, 0), vector.y, 1.5),
            reduceAxis(player, from, new Vec3(0, 0, vector.z), vector.z, 1));
    }

    private static double reduceAxis(ServerPlayer player, Vec3 from, Vec3 axis, double value, double threshold) {
        if (value == 0) return 0;
        // The hook cannot attach beyond the loaded area, and pulling should not load extra chunks.
        Vec3 to = from.add(limit(axis, 16));
        var hit = clip(player, from, to);
        if (hit.getType() == HitResult.Type.MISS) return value;
        double distance = from.distanceTo(hit.getLocation());
        return distance <= threshold ? 0 : Math.copySign(distance, value);
    }

    private static void fly(ServerPlayer player, Hook hook) {
        double distance = Math.min(hook.remaining, hook.stats.launchSpeed() / 20.0);
        double reachable = distance;
        for (double next = Math.min(8, distance); next > 0; next = Math.min(next + 8, distance)) {
            if (!hook.world.hasChunkAt(BlockPos.containing(hook.head.add(hook.direction.scale(next))))) {
                reachable = Math.max(0, next - 8);
                break;
            }
            if (next == distance) break;
        }
        if (reachable <= 0) {
            hook.retracting = true;
            return;
        }
        Vec3 end = hook.head.add(hook.direction.scale(reachable));
        var hit = clip(player, hook.head, end);
        hook.remaining -= reachable;
        if (hit.getType() == HitResult.Type.BLOCK) {
            hook.head = hit.getLocation();
            hook.block = hit.getBlockPos();
            hook.world.sendParticles(ParticleTypes.CRIT, hook.head.x, hook.head.y, hook.head.z, 8, 0.12, 0.12, 0.12, 0.14);
        } else {
            hook.head = end;
            hook.retracting = hook.remaining <= 0 || reachable < distance;
        }
    }

    private static Vec3 limit(Vec3 velocity, double max) {
        return velocity.lengthSqr() > max * max ? velocity.normalize().scale(max) : velocity;
    }

    private static net.minecraft.world.phys.BlockHitResult clip(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    private static Vec3 waist(ServerPlayer player) {
        return player.position().add(0, player.getEyeHeight() / 1.5, 0);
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
        if (hook.ender) {
            int count = Math.clamp((int) origin.distanceTo(hook.head), 1, 24);
            for (int i = 1; i <= count; i++) {
                Vec3 point = origin.lerp(hook.head, i / (double) count);
                hook.world.sendParticles(ParticleTypes.PORTAL, point.x, point.y, point.z, 1, .05, .05, .05, .01);
            }
        } else {
            drawRope(hook, origin);
        }
    }
}
