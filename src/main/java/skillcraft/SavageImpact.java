package skillcraft;

import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SavageImpact {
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
        movement = movement.add(direction.scale(0.001));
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
                var chunk = world.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
                if (chunk == null) return;
                var state = chunk.getBlockState(pos);
                if (state.isAir()) continue;
                for (AABB shape : state.getCollisionShape(world, pos).toAabbs()) {
                    var expanded = shape.move(pos).inflate(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2);
                    if (expanded.contains(origin)) continue;
                    expanded.clip(origin, end).ifPresent(hit -> hits.merge(pos, origin.distanceToSqr(hit), Math::min));
                }
            }
        }

        for (var hit : hits.entrySet().stream().sorted(java.util.Map.Entry.comparingByValue()).toList()) {
            BlockPos pos = hit.getKey();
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
}
