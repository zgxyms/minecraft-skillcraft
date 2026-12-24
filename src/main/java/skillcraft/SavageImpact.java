package skillcraft;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SavageImpact {
    private static BlockRules clientRules;
    private static boolean clientActive;
    private static final ThreadLocal<Prediction> PREDICTION = new ThreadLocal<>();

    private record Prediction(Player player, Set<BlockPos> blocks) {}

    private SavageImpact() {}

    public static boolean breaking(ServerPlayer player) {
        return Skillcraft.state(player).impactBlock != null;
    }

    public static boolean breaking(ServerPlayer player, BlockPos pos) {
        return pos.equals(Skillcraft.state(player).impactBlock);
    }

    public static void move(ServerPlayer player, Vec3 movement) {
        var skills = Skillcraft.state(player);
        double length = movement.length();
        if (skills.active(Skill.SAVAGE_IMPACT) == 0 || !player.isAlive() || player.isSpectator() || player.noPhysics
                || !(length > 0) || !Double.isFinite(length) || breaking(player)) return;

        var world = player.level();
        if (player.isPassenger() || player.isSleeping()) return;
        Vec3 direction = movement.scale(1 / length);
        double speed = length * 20;
        long tick = world.getGameTime();
        if (world == skills.recentImpactWorld && tick - skills.recentImpactTick <= 1
                && direction.dot(skills.recentImpactMotion.normalize()) > 0.8) {
            speed = Math.max(speed, skills.recentImpactMotion.length() * 20);
        }
        skills.recentImpactMotion = movement;
        skills.recentImpactTick = tick;
        skills.recentImpactWorld = world;
        var rules = Skillcraft.config().blockRules();
        if (speed < rules.minimumImpactSpeed()) return;
        for (BlockPos pos : collisions(player, movement.add(direction.scale(0.001)))) {
            var state = world.getBlockState(pos);
            if (state.isAir()) continue;
            double required = rules.impactSpeed(state, state.getDestroySpeed(world, pos));
            if (required == 0 || speed < required || !player.mayInteract(world, pos)
                    || !world.getWorldBorder().isWithinBounds(pos)) break;
            skills.impactBlock = pos;
            try {
                if (!player.gameMode.destroyBlock(pos)) break;
            } finally {
                skills.impactBlock = null;
            }
        }
    }

    static void setClientRules(SkillPackets.ImpactRules packet) {
        clientRules = packet == null ? null : packet.rules();
    }

    static void setClientActive(boolean active) {
        clientActive = active;
    }

    public static Vec3 predict(Player player, Vec3 movement, Supplier<Vec3> collide) {
        var rules = clientRules;
        double speed = 20 * movement.length();
        if (!clientActive || rules == null || !player.isLocalPlayer() || !player.isAlive() || player.noPhysics
                || player.isSpectator() || player.isPassenger() || player.isSleeping() || !player.getAbilities().mayBuild
                || !Double.isFinite(speed) || speed == 0 || speed < rules.minimumImpactSpeed()) {
            return collide.get();
        }

        var world = player.level();
        Set<BlockPos> blocks = new HashSet<>();
        for (BlockPos pos : collisions(player, movement)) {
            var state = world.getBlockState(pos);
            double required = rules.impactSpeed(state, state.getDestroySpeed(world, pos));
            if (required == 0 || speed < required || state.getBlock() instanceof GameMasterBlock
                    || !world.getWorldBorder().isWithinBounds(pos)) break;
            blocks.add(pos);
        }
        if (blocks.isEmpty()) return collide.get();

        var previous = PREDICTION.get();
        PREDICTION.set(new Prediction(player, blocks));
        try {
            return collide.get();
        } finally {
            if (previous == null) PREDICTION.remove();
            else PREDICTION.set(previous);
        }
    }

    public static boolean predictsBreak(Player player, BlockPos pos) {
        var prediction = PREDICTION.get();
        return prediction != null && prediction.player == player && prediction.blocks.contains(pos);
    }

    private static List<BlockPos> collisions(Player player, Vec3 movement) {
        var world = player.level();
        var box = player.getBoundingBox().deflate(1e-5);
        Vec3 origin = box.getCenter();
        Vec3 end = origin.add(movement);
        var hits = new HashMap<BlockPos, Double>();
        int steps = (int) Math.ceil(movement.length());
        for (int i = 0; i < steps; i++) {
            double from = (double) i / steps;
            double to = (double) (i + 1) / steps;
            var segment = box.move(movement.scale(from)).expandTowards(movement.scale(to - from));
            for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.containing(segment.minX, segment.minY, segment.minZ),
                    BlockPos.containing(segment.maxX, segment.maxY, segment.maxZ))) {
                var pos = cursor.immutable();
                if (hits.containsKey(pos)) continue;
                var chunk = world.getChunkForCollisions(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
                if (chunk == null) return List.of();
                var state = chunk.getBlockState(pos);
                if (state.isAir()) continue;
                for (AABB shape : state.getCollisionShape(world, pos).toAabbs()) {
                    var expanded = shape.move(pos).inflate(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2);
                    if (expanded.contains(origin)) continue;
                    expanded.clip(origin, end).ifPresent(hit -> hits.merge(pos, origin.distanceToSqr(hit), Math::min));
                }
            }
        }

        return hits.entrySet().stream()
            .sorted(java.util.Map.Entry.<BlockPos, Double>comparingByValue().thenComparingLong(entry -> entry.getKey().asLong()))
            .map(java.util.Map.Entry::getKey)
            .toList();
    }
}
