package skillcraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

record BlockRules(Map<Identifier, Double> health, Map<Identifier, Double> impacts, List<Band> bands, double minimumImpactSpeed) {
    record Band(double minimum, double upper, boolean inclusive, double speed) {
        boolean includes(double hardness) {
            return hardness >= minimum && (hardness < upper || inclusive && hardness == upper);
        }
    }

    double health(BlockState block, double fallback) {
        return health.getOrDefault(BuiltInRegistries.BLOCK.getKey(block.getBlock()), fallback);
    }

    double impactSpeed(BlockState block, double hardness) {
        var custom = impacts.get(BuiltInRegistries.BLOCK.getKey(block.getBlock()));
        if (custom != null) return custom;
        if (hardness < 0) return 0;
        double highest = 0;
        for (Band band : bands) if (band.includes(hardness)) highest = Math.max(highest, band.speed);
        return highest;
    }

    static BlockRules load(Path path) throws IOException {
        if (!Files.exists(path)) Files.writeString(path, """
            # Skillcraft 方块配置，保存后重启。方块 ID 支持原版和模组。
            # 热射线方块血量覆盖，最低 1 点。未配置时使用主配置计算。
            # health.minecraft:bedrock=30000
            # 单个方块的撞击速度门槛优先，单位为格/秒。0 表示不能撞碎。
            # impact.block.minecraft:obsidian=64
            # 下面是野蛮冲击的硬度分档，可增删。重叠取最高门槛，未匹配为 0。
            # 整数档位 0-49 覆盖 [0,50)，50-.. 表示从 50 起无上限。
            # 小数边界可用 0-<49.5（不含 49.5）或 49.5-50.5（含两端）。
            # 负硬度的原版不可破坏方块只接受单个方块设置。
            impact.hardness.0-49=32
            impact.hardness.50-..=64
            """);
        var health = new HashMap<Identifier, Double>();
        var impacts = new HashMap<Identifier, Double>();
        var bands = new ArrayList<Band>();
        int number = 0;
        for (String raw : Files.readAllLines(path)) {
            number++;
            String line = raw.split("#", 2)[0].trim();
            if (line.isEmpty()) continue;
            try {
                String[] parts = line.split("=", 2);
                String key = parts[0].trim();
                double value = nonnegative(parts[1].trim());
                if (key.startsWith("health.") && value >= 1) {
                    health.put(Identifier.parse(key.substring("health.".length())), value);
                } else if (key.startsWith("impact.block.")) {
                    impacts.put(Identifier.parse(key.substring("impact.block.".length())), value);
                } else if (key.startsWith("impact.hardness.")) {
                    String[] range = key.substring("impact.hardness.".length()).split("-", 2);
                    double min = nonnegative(range[0]);
                    String end = range[1];
                    if (end.equals("..")) {
                        bands.add(new Band(min, Double.POSITIVE_INFINITY, false, value));
                    } else {
                        boolean exclusive = end.startsWith("<");
                        double max = nonnegative(exclusive ? end.substring(1) : end);
                        if (max < min) throw new IllegalArgumentException();
                        boolean integerBand = !exclusive && range[0].matches("[0-9]+") && end.matches("[0-9]+");
                        bands.add(new Band(min, max + (integerBand ? 1 : 0), !exclusive && !integerBand, value));
                    }
                } else throw new IllegalArgumentException();
            } catch (RuntimeException failure) {
                Skillcraft.LOGGER.warn("Ignoring invalid block rule at {}:{}", path, number);
            }
        }
        return create(health, impacts, bands);
    }

    static BlockRules create(Map<Identifier, Double> health, Map<Identifier, Double> impacts, List<Band> bands) {
        double minimum = Double.POSITIVE_INFINITY;
        for (double speed : impacts.values()) if (speed > 0) minimum = Math.min(minimum, speed);
        for (Band band : bands) if (band.speed > 0) minimum = Math.min(minimum, band.speed);
        return new BlockRules(Map.copyOf(health), Map.copyOf(impacts), List.copyOf(bands), minimum);
    }

    private static double nonnegative(String value) {
        double result = Double.parseDouble(value);
        if (!Double.isFinite(result) || result < 0) throw new IllegalArgumentException();
        return result;
    }
}
