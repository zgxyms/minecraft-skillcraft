package skillcraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.tomlj.Toml;
import org.tomlj.TomlParseResult;

final class TomlSettings {
    private TomlSettings() {}

    static TomlParseResult read(Path file) throws IOException {
        var result = Toml.parse(file);
        if (result.hasErrors()) throw new IOException(file + ": " + result.errors().getFirst());
        return result;
    }

    static Properties legacy(Path file) throws IOException {
        var values = new Properties();
        if (Files.isRegularFile(file)) {
            try (var reader = Files.newBufferedReader(file)) {
                values.load(reader);
            }
        }
        return values;
    }

    static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
