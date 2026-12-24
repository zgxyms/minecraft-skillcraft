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
        if (Files.exists(path)) {
            var config = TomlSettings.read(path);
            var health = readOverrides(config.getTableOrEmpty("health"), 1);
            var impacts = readOverrides(config.getTableOrEmpty("impact.block"), 0);
            var bands = new ArrayList<Band>();
            var entries = config.getArrayOrEmpty("impact.hardness");
            for (int i = 0; i < entries.size(); i++) {
                var table = entries.getTable(i);
                double minimum = numeric(table.get("minimum"), 0);
                Object upperValue = table.get("upper");
                double upper = upperValue == null ? Double.POSITIVE_INFINITY : numeric(upperValue, minimum);
                bands.add(new Band(minimum, upper, Boolean.TRUE.equals(table.get("inclusive")), numeric(table.get("speed"), 0)));
            }
            return create(health, impacts, bands);
        }

        Path legacy = path.resolveSibling("block-rules.properties");
        var rules = Files.isRegularFile(legacy) ? loadLegacy(legacy) : create(Map.of(), Map.of(), List.of(
            new Band(0, 50, false, 32), new Band(50, Double.POSITIVE_INFINITY, false, 64)));
        rules.writeToml(path);
        return rules;
    }

    private static Map<Identifier, Double> readOverrides(org.tomlj.TomlTable table, double lower) {
        var result = new HashMap<Identifier, Double>();
        for (String key : table.keySet()) result.put(Identifier.parse(key), numeric(table.get(List.of(key)), lower));
        return result;
    }

    private static double numeric(Object value, double minimum) {
        if (value instanceof Number number && Double.isFinite(number.doubleValue()) && number.doubleValue() >= minimum) {
            return number.doubleValue();
        }
        throw new IllegalArgumentException("Invalid Skillcraft block rule value: " + value);
    }

    private void writeToml(Path path) throws IOException {
        var content = new StringBuilder("""
            # Skillcraft 方块配置，保存后重启。支持原版和模组的方块 ID。
            [health]
            # 热射线方块血量覆盖，最低 1 点。
            # "minecraft:bedrock" = 30000
            """);
        appendOverrides(content, health);
        content.append("\n[impact.block]\n# 方块撞击门槛，单位格/秒。0 代表不可撞碎。\n# \"minecraft:obsidian\" = 64\n");
        appendOverrides(content, impacts);
        content.append("\n# 硬度分档。重叠取最高速度，无匹配为 0。\n");
        content.append("# minimum 含下界，省略 upper 表示无上限。inclusive 为 true 时包含上界。\n");
        for (Band band : bands) {
            content.append("\n[[impact.hardness]]\nminimum = ").append(band.minimum).append("\n");
            if (Double.isFinite(band.upper)) {
                content.append("upper = ").append(band.upper).append("\ninclusive = ").append(band.inclusive).append("\n");
            }
            content.append("speed = ").append(band.speed).append("\n");
        }
        Files.writeString(path, content);
    }

    private static void appendOverrides(StringBuilder content, Map<Identifier, Double> values) {
        values.entrySet().stream().sorted(Map.Entry.comparingByKey())
            .forEach(entry -> content.append(TomlSettings.quote(entry.getKey().toString())).append(" = ")
                .append(entry.getValue()).append("\n"));
    }

    private static BlockRules loadLegacy(Path path) throws IOException {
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
