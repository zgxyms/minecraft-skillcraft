package skillcraft;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import net.fabricmc.loader.api.FabricLoader;

public final class SkillConfig {
    private SkillConfig() {}

    public static int load() {
        var path = FabricLoader.getInstance().getConfigDir().resolve("skillcraft.properties");
        try {
            Files.createDirectories(path.getParent());
            if (Files.notExists(path)) {
                Files.writeString(path, "# Integer 0-1024. Restart the game/server after editing.\n"
                    + "upgradeExperienceMultiplier=1\n");
            }
            var properties = new java.util.Properties();
            try (var input = Files.newBufferedReader(path)) {
                properties.load(input);
            }
            int multiplier = Integer.parseInt(properties.getProperty("upgradeExperienceMultiplier", "1").trim());
            if (multiplier >= 0 && multiplier <= 1024) return multiplier;
        } catch (IllegalArgumentException invalid) {
            Skillcraft.LOGGER.warn("Invalid value in {}", path, invalid);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot load " + path, failure);
        }
        Skillcraft.LOGGER.warn("Using upgradeExperienceMultiplier=1; expected an integer from 0 through 1024");
        return 1;
    }
}
