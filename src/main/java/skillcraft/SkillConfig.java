package skillcraft;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

record SkillConfig(int upgradeMultiplier, int copyDropLimit, int bufferCooldownSeconds,
                   int dustPrice, boolean dustRedeemExperienceMultiplier, double strengthPerLevel,
                   MultiplierGrowth damageGrowth, double projectilePerLevel, double healthPerLevel,
                   int revivalResistanceLevel, int revivalResistanceSeconds,
                   Map<Skill, Integer> maxLevels, Map<Skill, Integer> upgradeMultipliers,
                   Map<Skill, UpgradePrice> prices, int healPrice, MultiplierGrowth lifeGrowth, ExperienceGain experienceGain, double damageReductionFactor, SkillTiming timing, HeatRay.Settings heatRay, BlockRules blockRules, HeatRay.Growth entityReach, HeatRay.Growth blockReach) {
    private static final Skill[] CONFIGURABLE_MAX = {Skill.STRENGTH, Skill.DAMAGE, Skill.PROJECTILE_POWER,
        Skill.INSTANT_KILL, Skill.HEALTH, Skill.REVIVAL, Skill.FORTUNE, Skill.LOOTING, Skill.LIFE_MULTIPLIER, Skill.TELEPORT, Skill.EXPERIENCE_GAIN, Skill.DAMAGE_REDUCTION, Skill.COOLDOWN_REDUCTION, Skill.DROP_MULTIPLIER, Skill.HEAT_RAY, Skill.ENTITY_REACH, Skill.BLOCK_REACH};

    int maxLevel(Skill skill) {
        return maxLevels.getOrDefault(skill, skill.max);
    }

    int upgradeMultiplier(Skill skill) {
        return upgradeMultiplier * upgradeMultipliers.get(skill);
    }

    long price(Skill skill, int level) {
        return prices.get(skill).cost(level, upgradeMultiplier(skill));
    }

    static SkillConfig load() {
        var root = FabricLoader.getInstance().getConfigDir();
        var path = root.resolve("skillcraft/skillcraft.toml");
        try {
            Files.createDirectories(path.getParent());
            boolean hasToml = Files.isRegularFile(path);
            Properties properties;
            if (hasToml) {
                properties = new Properties();
                var config = TomlSettings.read(path);
                for (String key : config.dottedKeySet()) {
                    Object value = config.get(key);
                    if (value instanceof Double number && Double.isFinite(number)) {
                        properties.setProperty(key, java.math.BigDecimal.valueOf(number).toPlainString());
                    } else if (value instanceof Number || value instanceof Boolean) {
                        properties.setProperty(key, value.toString());
                    }
                }
            } else {
                var legacy = path.resolveSibling("skillcraft.properties");
                if (!Files.isRegularFile(legacy)) legacy = root.resolve("skillcraft.properties");
                properties = TomlSettings.legacy(legacy);
                if (Files.isRegularFile(legacy)) upgradeGeneratedCaps(legacy, properties);
            }
            for (Skill skill : Skill.values()) {
                if (skill.id().equals(skill.legacyId())) continue;
                String prefix = "skill." + skill.legacyId() + ".";
                for (String key : properties.stringPropertyNames()) {
                    if (key.startsWith(prefix)) {
                        properties.putIfAbsent("skill." + skill.id() + "." + key.substring(prefix.length()), properties.getProperty(key));
                    }
                }
            }
            var settings = new Settings(properties);
            int upgrade = settings.integer("upgradeExperienceMultiplier", 1, 1024, "全局升级经验倍率");
            int drops = settings.integer("copyDropLimit", 6400, Integer.MAX_VALUE, "单次复制掉落上限（件）");
            int cooldown = settings.integer("lifeBufferCooldownSeconds", 180, Integer.MAX_VALUE, "生命缓冲冷却（秒）");
            var timing = new SkillTiming(settings.amount("cooldownReductionFactor", "0.9", 0, 1, "冷却变短每级的时间倍率"));
            int price = settings.integer("dustExperienceCost", 100, Integer.MAX_VALUE, "两种尘共用的单个兑换经验");
            boolean redeemMultiplier = settings.flag("dustRedeemExperienceMultiplier",
                "右键回收浮世之尘和遗世之尘时是否应用经验倍率技能");
            double strength = settings.decimal("strengthPerLevel", 3, 0, 1_000_000, "力量每级增加的攻击力");
            double reduction = settings.decimal("damageReductionFactor", "0.9", 0, 1, "伤害减免每级的伤害倍率");
            var damage = multiplierGrowth(settings, "damageMultiplier", "伤害倍率");
            double projectile = settings.decimal("projectilePowerPerLevel", 3, 0, 1_000_000, "投射强击每级增加的伤害");
            double health = settings.decimal("healthPerLevel", 10, 0, 1_000_000, "生命健康每级增加的生命值");
            int resistance = settings.integer("revivalResistanceLevel", 1, 256, "复活后抗性提升的等级（0 为关闭）");
            int seconds = settings.integer("revivalResistanceSeconds", 180, Integer.MAX_VALUE / 20,
                "复活后抗性提升的时长（秒，0 为关闭）");
            int healPrice = settings.integer("healExperienceCost", 10, Integer.MAX_VALUE, "人物属性卡回血经验费用");
            var lifeGrowth = multiplierGrowth(settings, "lifeMultiplier", "生命倍率");
            var maxLevels = new EnumMap<Skill, Integer>(Skill.class);
            for (Skill skill : CONFIGURABLE_MAX) {
                maxLevels.put(skill, settings.integer("skill." + skill.id() + ".maxLevel", skill.max, 100_000,
                    skill.title + "的最大等级（调低上限不退款）"));
            }
            var multipliers = new EnumMap<Skill, Integer>(Skill.class);
            var prices = new EnumMap<Skill, UpgradePrice>(Skill.class);
            for (Skill skill : Skill.values()) {
                int multiplier = switch (skill) {
                    case DAMAGE, LIFE_MULTIPLIER, CREATION, EXPERIENCE, COOLDOWN_REDUCTION, HEAT_RAY -> 10;
                    case DROP_MULTIPLIER -> 100;
                    default -> 1;
                };
                String prefix = "skill." + skill.id() + ".";
                int mode = settings.integer(prefix + "costMode", skill == Skill.DROP_MULTIPLIER ? 3 : 2, 1, 3, skill.title + "计费方式（1 固定、2 递增、3 倍增）");
                var first = settings.amount(prefix + "baseCost", 10, 0, skill.title + "固定费用或一级基础费用");
                var step = settings.amount(prefix + "costIncrease", 1, 0, skill.title + "每级增加的基础费用");
                var factor = settings.amount(prefix + "costFactor", 2, 0, skill.title + "每级基础费用的倍增系数");
                prices.put(skill, new UpgradePrice(mode, first, step, factor));
                multipliers.put(skill, settings.integer("skill." + skill.id() + ".upgradeExperienceMultiplier",
                    multiplier, 1024, skill.title + "的独立升级经验倍率（与全局倍率相乘）"));
            }
            String gain = "skill.experience_gain.";
            var experienceGain = new ExperienceGain(
                settings.integer(gain + "rewardMode", 2, 1, 3, "经验发放方式（1 固定递增、2 按等级递增、3 逐级倍增）"),
                settings.amount(gain + "baseReward", 1, 0, "一级每分钟的基础经验"),
                settings.amount(gain + "rewardIncrease", 1, 0, "方式一每级固定增加的基础经验"),
                settings.amount(gain + "rewardLevelFactor", 1, 0, "方式二每级增加新等级乘以此系数的基础经验"),
                settings.amount(gain + "rewardGrowthFactor", "1.5", 0, "方式三每级乘以上一级基础经验的倍率"));
            String ray = "skill.heat_ray.";
            var heatRay = new HeatRay.Settings(
                growth(settings, ray + "damage", 5, 5, "每刻伤害"),
                settings.flag(ray + "capacityScalesWithLevel", "使用额度是否随等级增长"),
                growth(settings, ray + "capacity", 30, 1, "使用额度（秒）"),
                settings.decimal(ray + "blockHardnessMultiplier", 20, 0, 1_000_000, "普通方块硬度换算为热射线血量的倍率"),
                settings.decimal(ray + "unbreakableBlockHealth", 30000, 1, Integer.MAX_VALUE, "原版不可破坏方块的默认热射线血量"));
            var entityReach = growth(settings, "skill.entity_reach.distance", 1, 1, "实体交互距离加成");
            var blockReach = growth(settings, "skill.block_reach.distance", 1, 1, "方块交互距离加成");
            if (!hasToml) settings.writeToml(path);
            return new SkillConfig(upgrade, drops, cooldown, price, redeemMultiplier, strength, damage, projectile,
                health, resistance, seconds, Map.copyOf(maxLevels), Map.copyOf(multipliers),
                Map.copyOf(prices), healPrice, lifeGrowth, experienceGain, reduction, timing, heatRay, BlockRules.load(path.resolveSibling("block-rules.toml")),
                entityReach, blockReach);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot load " + path, failure);
        }
    }

    private static void upgradeGeneratedCaps(java.nio.file.Path legacy, Properties values) throws IOException {
        for (String key : java.util.List.of("skill.damage.maxLevel", "skill.life_multiplier.maxLevel")) {
            if (!"30".equals(values.getProperty(key))) continue;
            boolean generated = false;
            String previous = "";
            for (String line : Files.readAllLines(legacy)) {
                if (line.stripLeading().matches(java.util.regex.Pattern.quote(key) + "\\s*=\\s*30\\s*")) {
                    generated = previous.startsWith("# " + key + "：") && previous.endsWith("默认 30");
                }
                previous = line;
            }
            if (generated) values.remove(key);
        }
    }

    private static MultiplierGrowth multiplierGrowth(Settings settings, String prefix, String label) {
        return new MultiplierGrowth(
            settings.integer(prefix + "Mode", 1, 1, 3, label + "成长方式（1 固定加值、2 按等级累加、3 逐级倍增）"),
            settings.decimal(prefix + "Increase", 1, 0, 1_000_000, label + "方式一每级增加的倍率"),
            settings.decimal(prefix + "LevelFactor", 1, 0, 1_000_000, label + "方式二每级增加新等级乘以此系数"),
            settings.decimal(prefix + "Base", 2, 1, 1_000_000, label + "方式三每级乘以上一级倍率的倍数"));
    }

    private static HeatRay.Growth growth(Settings settings, String prefix, int base, int increase, String label) {
        return new HeatRay.Growth(
            settings.integer(prefix + "Mode", 1, 1, 3, label + "方式（1 固定递增、2 按等级递增、3 逐级倍增）"),
            settings.decimal(prefix + "Base", base, 0, 1_000_000, label + "的一级基础值"),
            settings.decimal(prefix + "Increase", increase, 0, 1_000_000, label + "的每级固定增量"),
            settings.decimal(prefix + "LevelFactor", 1, 0, 1_000_000, label + "的等级系数"),
            settings.decimal(prefix + "GrowthFactor", 2, 0, 1_000_000, label + "的逐级增长倍率"));
    }

    private record Entry(String fallback, String comment) {}

    private record Settings(Properties values, Map<String, Entry> entries) {
        Settings(Properties values) {
            this(values, new LinkedHashMap<>());
        }

        boolean flag(String key, String description) {
            entries.put(key, new Entry("false", description + "，true 开启，false 关闭"));
            String text = value(key, "false").trim();
            if (text.equalsIgnoreCase("true")) return true;
            if (!text.equalsIgnoreCase("false")) Skillcraft.LOGGER.warn("Invalid {}; using false", key);
            return false;
        }

        int integer(String key, int fallback, int max, String description) {
            return integer(key, fallback, 0, max, description);
        }

        int integer(String key, int fallback, int min, int max, String description) {
            entries.put(key, new Entry(Integer.toString(fallback), description + "，整数 " + min + "～" + max));
            try {
                int value = Integer.parseInt(value(key, Integer.toString(fallback)).trim());
                if (value >= min && value <= max) return value;
            } catch (NumberFormatException ignored) {}
            Skillcraft.LOGGER.warn("Invalid {}; using {}", key, fallback);
            return fallback;
        }

        double decimal(String key, int fallback, int min, int max, String description) {
            return decimal(key, Integer.toString(fallback), min, max, description);
        }

        double decimal(String key, String fallback, int min, int max, String description) {
            entries.put(key, new Entry(fallback, description + "，范围 " + min + "～" + max));
            try {
                double value = Double.parseDouble(value(key, fallback).trim());
                if (value >= min && value <= max) return value;
            } catch (NumberFormatException ignored) {}
            Skillcraft.LOGGER.warn("Invalid {}; using {}", key, fallback);
            return Double.parseDouble(fallback);
        }

        java.math.BigDecimal amount(String key, int fallback, int min, String description) {
            return amount(key, Integer.toString(fallback), min, description);
        }

        java.math.BigDecimal amount(String key, String fallback, int min, String description) {
            return amount(key, fallback, min, 1_000_000, description);
        }

        java.math.BigDecimal amount(String key, String fallback, int min, int max, String description) {
            entries.put(key, new Entry(fallback, description + "，范围 " + min + "～" + max));
            try {
                String raw = value(key, fallback).trim();
                if (raw.matches("\\+?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+)")) {
                    var amount = new java.math.BigDecimal(raw);
                    if (amount.compareTo(java.math.BigDecimal.valueOf(min)) >= 0
                            && amount.compareTo(java.math.BigDecimal.valueOf(max)) <= 0) return amount;
                }
            } catch (NumberFormatException ignored) {}
            Skillcraft.LOGGER.warn("Invalid {}; using {}", key, fallback);
            return new java.math.BigDecimal(fallback);
        }

        private String value(String key, String fallback) {
            String previous = key.startsWith("skill.teleport.")
                ? values.getProperty(key.replace("skill.teleport.", "skill.grapple."), fallback)
                : fallback;
            return values.getProperty(key, previous);
        }

        void writeToml(java.nio.file.Path path) throws IOException {
            var content = new StringBuilder("# Skillcraft 主配置，修改后重启游戏或服务端。\n\n");
            entries.forEach((key, entry) -> {
                content.append("# ").append(entry.comment()).append("，默认 ").append(entry.fallback()).append("\n");
                String raw = value(key, entry.fallback()).trim();
                if (raw.equalsIgnoreCase("true") || raw.equalsIgnoreCase("false")) {
                    raw = raw.toLowerCase(java.util.Locale.ROOT);
                } else {
                    try {
                        var number = new java.math.BigDecimal(raw);
                        raw = number.scale() >= -100 && number.scale() <= 100 ? number.toPlainString() : entry.fallback();
                    } catch (NumberFormatException failure) {
                        raw = entry.fallback();
                    }
                }
                content.append(key).append(" = ").append(raw).append("\n\n");
            });
            Files.writeString(path, content);
        }
    }
}
