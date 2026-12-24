package skillcraft;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

final class SkillBindings {
    static final int HEAT_RAY = 3;
    static final String[] IDS = {"menu", "teleport", "mining_mode", "heat_ray"};
    static final String[] LABELS = {"打开技能界面", "瞬移", "切换熔炼/精准", "释放热射线"};
    private static final int[] DEFAULTS = {GLFW.GLFW_KEY_Y, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_UNKNOWN};
    static final int TOGGLE_START = IDS.length;
    private static final Skill[] SKILLS = Skill.values();
    private static final int BINDING_COUNT = TOGGLE_START + SKILLS.length;

    private static String key(int binding) {
        return binding < TOGGLE_START ? IDS[binding] : "toggle." + SKILLS[binding - TOGGLE_START].id();
    }
    static boolean optional(int binding) {
        return binding >= TOGGLE_START || DEFAULTS[binding] == GLFW.GLFW_KEY_UNKNOWN;
    }

    private final List<Set<Integer>> chords = new java.util.ArrayList<>();
    private final boolean[] wasDown = new boolean[BINDING_COUNT];
    private final int[] pending = new int[BINDING_COUNT];
    private final Path file;

    SkillBindings(Path gameDirectory) {
        file = gameDirectory.resolve("config/skillcraft/skillcraft-keybinds.toml");
        Path legacy = file.resolveSibling("skillcraft-keybinds.properties");
        if (!Files.isRegularFile(legacy)) legacy = gameDirectory.resolve("config/skillcraft-keybinds.properties");
        Path source = Files.isRegularFile(file) ? file : legacy;
        var saved = new Properties();
        try {
            if (source.equals(file)) {
                var toml = TomlSettings.read(file);
                for (String key : toml.dottedKeySet()) {
                    if (!(toml.get(key) instanceof org.tomlj.TomlArray array)) continue;
                    var codes = new java.util.StringJoiner(",");
                    for (int i = 0; i < array.size(); i++) codes.add(Long.toString(array.getLong(i)));
                    saved.setProperty(key, codes.toString());
                }
            } else saved.putAll(TomlSettings.legacy(legacy));
        } catch (IOException | IllegalArgumentException failure) {
            SkillClient.LOGGER.warn("Could not read {}", file, failure);
        }
        var oldKeys = new Properties();
        Path options = gameDirectory.resolve("options.txt");
        if (!Files.exists(source) && Files.isRegularFile(options)) {
            try (var lines = Files.lines(options)) {
                lines.filter(line -> line.startsWith("key_key.skillcraft.")).forEach(line -> {
                    int colon = line.indexOf(':');
                    if (colon > 0) oldKeys.setProperty(line.substring("key_key.skillcraft.".length(), colon), line.substring(colon + 1));
                });
            } catch (IOException | java.io.UncheckedIOException failure) {
                SkillClient.LOGGER.warn("Could not read previous Skillcraft key bindings", failure);
            }
        }
        if (!saved.containsKey("teleport") && saved.containsKey("hook_fire"))
            saved.setProperty("teleport", saved.getProperty("hook_fire"));
        if (oldKeys.containsKey("hook_fire")) oldKeys.setProperty("teleport", oldKeys.getProperty("hook_fire"));
        if (!saved.containsKey("toggle.savage_impact") && saved.containsKey("savage_impact")) {
            saved.setProperty("toggle.savage_impact", saved.getProperty("savage_impact"));
        }
        for (int i = 0; i < BINDING_COUNT; i++) {
            int fallback = optional(i) ? GLFW.GLFW_KEY_UNKNOWN : DEFAULTS[i];
            String previous = oldKeys.getProperty(key(i));
            if (previous != null) {
                try {
                    var key = InputConstants.getKey(previous);
                    if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= GLFW.GLFW_KEY_SPACE) {
                        fallback = key.getValue();
                    }
                } catch (IllegalArgumentException ignored) {}
            }
            String previousId = i < TOGGLE_START ? key(i) : "toggle." + SKILLS[i - TOGGLE_START].legacyId();
            chords.add(read(saved.getProperty(key(i), saved.getProperty(previousId)), fallback));
        }
        if (!Files.exists(file)) {
            try {
                save(-1, Set.of());
            } catch (IOException failure) {
                SkillClient.LOGGER.warn("Could not create TOML key bindings", failure);
            }
        }
    }

    private static Set<Integer> read(String text, int fallback) {
        if (text != null) {
            if (text.isBlank() && fallback == GLFW.GLFW_KEY_UNKNOWN) return Set.of();
            try {
                var keys = new java.util.LinkedHashSet<Integer>();
                for (String token : text.split(",")) {
                    int code = Integer.parseInt(token.trim());
                    if (code < GLFW.GLFW_KEY_SPACE || code > GLFW.GLFW_KEY_LAST) return fallback == GLFW.GLFW_KEY_UNKNOWN ? Set.of() : Set.of(fallback);
                    keys.add(code);
                }
                if (!keys.isEmpty()) return java.util.Collections.unmodifiableSet(keys);
            } catch (NumberFormatException ignored) {}
        }
        return fallback == GLFW.GLFW_KEY_UNKNOWN ? Set.of() : Set.of(fallback);
    }

    String label(int index) {
        if (chords.get(index).isEmpty()) return "未绑定";
        return chords.get(index).stream()
            .map(code -> InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString())
            .collect(java.util.stream.Collectors.joining(" + "));
    }

    boolean conflict(int index, Set<Integer> keys) {
        for (int i = 0; i < BINDING_COUNT; i++) {
            if (!keys.isEmpty() && i != index && chords.get(i).equals(keys)) return true;
        }
        return false;
    }

    void bind(int index, Set<Integer> keys) throws IOException {
        save(index, keys);
        chords.set(index, java.util.Collections.unmodifiableSet(new java.util.LinkedHashSet<>(keys)));
    }

    private void save(int index, Set<Integer> keys) throws IOException {
        var content = new StringBuilder("# Skillcraft 键位。数组按录入顺序保存 GLFW 键码，空数组表示未绑定。\n");
        for (int i = 0; i < BINDING_COUNT; i++) {
            var chord = i == index ? keys : chords.get(i);
            content.append(key(i)).append(" = ").append(chord.stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(", ", "[", "]"))).append("\n");
        }
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "skillcraft-keys", ".tmp");
        try {
            Files.writeString(temporary, content);
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    void tick(Minecraft client) {
        boolean[] down = new boolean[BINDING_COUNT];
        long window = client.getWindow().handle();
        for (int i = 0; i < BINDING_COUNT; i++) {
            down[i] = client.isWindowActive() && !chords.get(i).isEmpty() && chords.get(i).stream().allMatch(
                key -> GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS);
        }
        Screen screen = client.gui.screen();
        int active = client.player == null || !client.isWindowActive() ? 0
            : screen == null ? BINDING_COUNT : screen instanceof SkillScreen ? 1 : 0;
        BitSet actions = evaluate(down, active);
        boolean rayHeld = active == BINDING_COUNT && down[HEAT_RAY] && !longerDown(down, active, HEAT_RAY);
        for (int i = actions.nextSetBit(0); i >= 0; i = actions.nextSetBit(i + 1)) {
            SkillClient.runBinding(client, i);
        }
        SkillClient.updateHeatRay(client, rayHeld && client.gui.screen() == null);
    }

    private boolean longerDown(boolean[] down, int active, int index) {
        var keys = chords.get(index);
        for (int i = 0; i < active; i++) {
            if (down[i] && chords.get(i).size() > keys.size() && chords.get(i).containsAll(keys)) return true;
        }
        return false;
    }

    static boolean heatRayHeld(Minecraft client) {
        return client.gui.screen() == null && client.isWindowActive() && SkillClient.heatRayHeld;
    }

    BitSet evaluate(boolean[] down, int active) {
        var actions = new BitSet(BINDING_COUNT);
        Arrays.fill(pending, active, pending.length, 0);
        for (int i = 0; i < active; i++) {
            if (chords.get(i).isEmpty()) continue;
            boolean hasLongerBinding = false;
            boolean longerDown = false;
            for (int j = 0; j < active; j++) {
                if (chords.get(j).size() > chords.get(i).size() && chords.get(j).containsAll(chords.get(i))) {
                    hasLongerBinding = true;
                    longerDown |= down[j];
                }
            }
            if (longerDown) {
                pending[i] = 0;
                continue;
            }
            if (i == HEAT_RAY) continue;
            if (down[i] && !wasDown[i]) pending[i] = hasLongerBinding ? 3 : 1;
            if (pending[i] > 0 && --pending[i] == 0) actions.set(i);
        }
        System.arraycopy(down, 0, wasDown, 0, down.length);
        return actions;
    }
}
