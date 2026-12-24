package skillcraft;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.EntityCollisionContext;

public final class HeatRay {
    private static final double BEAM_RADIUS = 0.08;

    private HeatRay() {}

    public static final class BeamCollisionContext extends EntityCollisionContext {
        private BeamCollisionContext(ServerPlayer player) {
            super(player, false, false);
        }

        @Override
        public boolean canStandOnFluid(FluidState above, FluidState below) {
            return false;
        }
    }

    record Growth(int mode, double base, double increase, double levelFactor, double growthFactor) {
        double value(int level) {
            if (level <= 0) return 0;
            return switch (mode) {
                case 2 -> base + levelFactor * ((double) level * (level + 1) / 2 - 1);
                case 3 -> base == 0 ? 0 : base * Math.pow(growthFactor, level - 1);
                default -> base + increase * (level - 1);
            };
        }
    }

    record Settings(Growth damage, boolean capacityScales, Growth capacity, double hardnessMultiplier, double unbreakableHealth) {
        float hitDamage(int level) {
            return (float) Math.min(Float.MAX_VALUE, damage.value(level));
        }

        int capacityTicks(int level) {
            if (level <= 0) return 0;
            double seconds = capacityScales ? capacity.value(level) : capacity.base();
            return (int) Math.min(Integer.MAX_VALUE, Math.floor(seconds * 20));
        }
    }

    // Keep the vanilla player attack type and identify amounts already scaled by the ray.
    static final class Damage extends DamageSource {
        Damage(ServerPlayer player) {
            super(player.damageSources().playerAttack(player).typeHolder(), player);
        }
    }

    static final class Session {
        double usedTicks;
        private ServerLevel inputWorld;
        private long inputExpires;
        private boolean exhausted;
        private ServerLevel blockWorld;
        private BlockPos block;
        private BlockState blockState;
        private double progress;
        private int crackStage = -1;
        private BlockPos forcedDrop;
    }

    static void input(ServerPlayer player, boolean held) {
        Session session = Skillcraft.state(player).heatRay;
        if (held && player.isAlive() && !player.isSpectator()) {
            session.inputWorld = player.level();
            session.inputExpires = player.level().getGameTime() + 4;
        } else {
            session.inputWorld = null;
            session.exhausted = false;
            clearCrack(player, session);
        }
    }

    static void tick(ServerPlayer player) {
        var state = Skillcraft.state(player);
        Session session = state.heatRay;
        ServerLevel world = player.level();
        int level = state.active(Skill.HEAT_RAY);
        var settings = Skillcraft.config().heatRay();
        int capacity = settings.capacityTicks(level);
        boolean held = session.inputWorld == world && world.getGameTime() < session.inputExpires;
        if (!held || level <= 0 || !player.isAlive() || player.isSpectator()) {
            session.inputWorld = null;
            session.exhausted = false;
            recover(state, session, capacity);
            clearCrack(player, session);
            return;
        }
        if (session.exhausted || session.usedTicks >= capacity) {
            session.exhausted = true;
            recover(state, session, capacity);
            clearCrack(player, session);
            sendCharge(player, 0, capacity);
            return;
        }

        session.usedTicks++;
        float boosted = Skillcraft.addProjectilePower(settings.hitDamage(level), state);
        float damage = Skillcraft.applyDamageMultiplier(boosted, Skillcraft.config().damageGrowth().multiplier(state.active(Skill.DAMAGE)));
        fire(player, session, settings, damage);
        sendCharge(player, (int) Math.ceil(Math.max(0, capacity - session.usedTicks)), capacity);
        if (session.usedTicks >= capacity) {
            session.exhausted = true;
            clearCrack(player, session);
        }
    }

    private static void recover(SkillState state, Session session, int capacity) {
        if (session.usedTicks <= 0) return;
        if (capacity <= 0) {
            session.usedTicks = Math.max(0, session.usedTicks - 1);
            return;
        }
        long ticks = Skillcraft.config().timing().scaleTicks(capacity, state.active(Skill.COOLDOWN_REDUCTION));
        session.usedTicks = Math.max(0, session.usedTicks - (double) capacity / ticks);
    }

    private static void sendCharge(ServerPlayer player, int remaining, int capacity) {
        if (ServerPlayNetworking.canSend(player, SkillPackets.RayCharge.TYPE)) {
            ServerPlayNetworking.send(player, new SkillPackets.RayCharge(remaining, capacity));
        }
    }

    private static void fire(ServerPlayer player, Session session, Settings settings, float damage) {
        ServerLevel world = player.level();
        Vec3 from = player.getEyePosition();
        int chunks = Math.min(player.requestedViewDistance(), world.getServer().getPlayerList().getViewDistance());
        Vec3 limit = from.add(player.getLookAngle().scale(Math.max(2, chunks) * 16.0));
        var hit = clipLoaded(player, from, limit);
        Vec3 end = hit.getLocation();
        boolean hitBlock = hit.getType() == HitResult.Type.BLOCK;
        if (damage > 0) {
            var source = new Damage(player);
            for (var entity : world.getEntities(player, new AABB(from, end).inflate(BEAM_RADIUS),
                    target -> target.isAlive() && !target.isSpectator())) {
                var bounds = entity.getBoundingBox().inflate(BEAM_RADIUS);
                if (bounds.contains(from) || bounds.clip(from, end).isPresent()) {
                    entity.hurtServer(world, source, damage);
                }
            }
        }
        if (hitBlock && damage > 0) mine(player, session, hit.getBlockPos(), settings, damage);
        else clearCrack(player, session);
        showBeam(player, from, end, hitBlock);
    }

    private static BlockHitResult clipLoaded(ServerPlayer player, Vec3 from, Vec3 to) {
        ServerLevel world = player.level();
        var context = new BeamCollisionContext(player);
        return BlockGetter.traverseBlocks(from, to, context, (ray, pos) -> {
            int chunkX = SectionPos.blockToSectionCoord(pos.getX());
            int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
            var chunk = world.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) {
                Vec3 edge = new AABB(pos).clip(from, to).orElse(from);
                return BlockHitResult.miss(edge, Direction.getApproximateNearest(from.subtract(to)), pos.immutable());
            }
            BlockState state = chunk.getBlockState(pos);
            if (state.isAir() || state.getBlock() instanceof LiquidBlock) return null;
            var solidShape = state.getCollisionShape(world, pos, ray);
            return world.clipWithInteractionOverride(from, to, pos, solidShape, state);
        }, ray -> BlockHitResult.miss(to, Direction.getApproximateNearest(from.subtract(to)), BlockPos.containing(to)));
    }

    private static void mine(ServerPlayer player, Session session, BlockPos pos, Settings settings, float damage) {
        ServerLevel world = player.level();
        BlockState block = world.getBlockState(pos);
        if (block.isAir() || !player.mayInteract(world, pos)
                || player.blockActionRestricted(world, pos, player.gameMode.getGameModeForPlayer())) {
            clearCrack(player, session);
            return;
        }
        if (world != session.blockWorld || !pos.equals(session.block) || block != session.blockState) {
            clearCrack(player, session);
            session.blockWorld = world;
            session.block = pos.immutable();
            session.blockState = block;
        }
        float hardness = block.getDestroySpeed(world, pos);
        double fallback = hardness < 0 ? settings.unbreakableHealth() : Math.max(1, Math.ceil(hardness * settings.hardnessMultiplier()));
        double health = Skillcraft.config().blockRules().health(block, fallback);
        session.progress += damage;
        if (session.progress >= health) {
            clearCrack(player, session);
            session.forcedDrop = hardness < 0 ? pos : null;
            try {
                player.gameMode.destroyBlock(pos);
            } finally {
                session.forcedDrop = null;
            }
        } else {
            int stage = Math.min(9, (int) (10 * session.progress / health));
            if (stage != session.crackStage) {
                session.crackStage = stage;
                sendCrack(player, world, pos, stage);
            }
        }
    }

    public static boolean dropsUnbreakable(ServerPlayer player, BlockPos pos) {
        return pos.equals(Skillcraft.state(player).heatRay.forcedDrop);
    }

    private static void clearCrack(ServerPlayer player, Session session) {
        if (session.crackStage >= 0) sendCrack(player, session.blockWorld, session.block, -1);
        session.blockWorld = null;
        session.block = null;
        session.blockState = null;
        session.progress = 0;
        session.crackStage = -1;
    }

    private static void sendCrack(ServerPlayer player, ServerLevel world, BlockPos pos, int stage) {
        int breaker = -player.getId();
        world.destroyBlockProgress(breaker, pos, stage);
        // The vanilla broadcaster only sends crack updates near the block.
        if (player.level() == world && player.distanceToSqr(Vec3.atCenterOf(pos)) >= 32 * 32) {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket(breaker, pos, stage));
        }
    }

    private static void showBeam(ServerPlayer player, Vec3 from, Vec3 end, boolean hitBlock) {
        var effect = new SkillPackets.RayBeam(player.getId(), from, end, hitBlock);
        Vec3 direction = end.subtract(from);
        double lengthSquared = direction.lengthSqr();
        for (ServerPlayer viewer : player.level().players()) {
            double projection = lengthSquared == 0 ? 0
                : Math.clamp(viewer.getEyePosition().subtract(from).dot(direction) / lengthSquared, 0, 1);
            if (viewer.distanceToSqr(from.add(direction.scale(projection))) <= 96 * 96
                    && ServerPlayNetworking.canSend(viewer, SkillPackets.RayBeam.TYPE)) {
                ServerPlayNetworking.send(viewer, effect);
            }
        }
    }
}
