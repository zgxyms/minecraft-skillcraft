package skillcraft;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public record SkillConfig(int upgradeMultiplier, int copyDropLimit, int bufferCooldownSeconds, int bufferThresholdPercent) {
    public static final int DEFAULT_COPY_DROP_LIMIT = 6400;
    private static final String UPGRADE_KEY = "upgradeExperienceMultiplier";
    private static final String DROP_KEY = "copyDropLimit";

    public static SkillConfig load() {
        var path = FabricLoader.getInstance().getConfigDir().resolve("skillcraft.properties");
        try {
            Files.createDirectories(path.getParent());
            if (Files.notExists(path)) {
                Files.writeString(path, "# Restart the game/server after editing.\n"
                    + "# Upgrade experience multiplier (0-1024).\n" + UPGRADE_KEY + "=1\n");
            }
            var properties = new Properties();
            try (var input = Files.newBufferedReader(path)) {
                properties.load(input);
            }
            addDefault(path, properties, DROP_KEY, DEFAULT_COPY_DROP_LIMIT);
            addDefault(path, properties, "lifeBufferCooldownSeconds", 180);
            addDefault(path, properties, "lifeBufferThresholdPercent", 10);
            return new SkillConfig(read(properties, UPGRADE_KEY, 1, 1024),
                read(properties, DROP_KEY, DEFAULT_COPY_DROP_LIMIT, Integer.MAX_VALUE),
                read(properties, "lifeBufferCooldownSeconds", 180, Integer.MAX_VALUE),
                read(properties, "lifeBufferThresholdPercent", 10, 100));
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot load " + path, failure);
        }
    }

    private static void addDefault(java.nio.file.Path path, Properties properties, String key, int value)
            throws IOException {
        if (!properties.containsKey(key)) {
            Files.writeString(path, "\n" + key + "=" + value + "\n", StandardOpenOption.APPEND);
        }
    }

    private static int read(Properties properties, String key, int fallback, int max) {
        try {
            int value = Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)).trim());
            if (value >= 0 && value <= max) return value;
        } catch (NumberFormatException invalid) {
            // Report the same validation message for malformed and out-of-range values.
        }
        Skillcraft.LOGGER.warn("Using {}={}; expected an integer from 0 through {}", key, fallback, max);
        return fallback;
    }
}

