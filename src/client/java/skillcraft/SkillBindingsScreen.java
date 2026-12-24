package skillcraft;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class SkillBindingsScreen extends Screen {
    private final Screen parent;
    private final SkillBindings bindings;
    private final Map<Integer, Button> buttons = new LinkedHashMap<>();
    private final boolean toggles;
    private int page;
    private final Set<Integer> captured = new LinkedHashSet<>();
    private int recording = -1;
    private String message = "";

    SkillBindingsScreen(Screen parent, SkillBindings bindings) {
        this(parent, bindings, false);
    }

    private SkillBindingsScreen(Screen parent, SkillBindings bindings, boolean toggles) {
        super(Component.literal(toggles ? "启停键位" : "技能键位设置"));
        this.parent = parent;
        this.bindings = bindings;
        this.toggles = toggles;
    }

    @Override
    protected void init() {
        buttons.clear();
        if (toggles) {
            addToggleBindings();
        } else {
            addRenderableWidget(Button.builder(Component.literal("启停键位"), button ->
                minecraft.gui.setScreen(new SkillBindingsScreen(this, bindings, true)))
                .bounds(width - 62, 5, 56, 20).build());
            int buttonWidth = Math.min(width - 16, 300);
            for (int i = 0; i < SkillBindings.IDS.length; i++) {
                addBinding(i, (width - buttonWidth) / 2, 43 + i * 24, buttonWidth);
            }
        }
        addRenderableWidget(Button.builder(Component.literal("返回"), button -> onClose())
            .bounds(width / 2 - 35, height - 24, 70, 20).build());
        updateLabels();
    }

    private void addToggleBindings() {
        var skills = Skill.values();
        int columns = width >= 290 ? 2 : 1;
        int step = Math.min(190, (width - 12) / columns);
        int left = (width - columns * step) / 2;
        int rows = Math.max(1, (height - 70) / 22);
        int capacity = columns * rows;
        int pages = (skills.length + capacity - 1) / capacity;
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < capacity && page * capacity + i < skills.length; i++) {
            addBinding(SkillBindings.TOGGLE_START + page * capacity + i, left + (i % columns) * step,
                38 + (i / columns) * 22, step - 4);
        }
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("‹"), button -> changePage(-1))
                .bounds(width / 2 - 69, height - 24, 30, 20).build()).active = page > 0;
            addRenderableWidget(Button.builder(Component.literal("›"), button -> changePage(1))
                .bounds(width / 2 + 39, height - 24, 30, 20).build()).active = page + 1 < pages;
        }
    }

    private void changePage(int direction) {
        recording = -1;
        captured.clear();
        message = "";
        page += direction;
        rebuildWidgets();
    }

    private void addBinding(int index, int x, int y, int width) {
        var button = Button.builder(Component.empty(), clicked -> {
            recording = index;
            captured.clear();
            message = SkillBindings.optional(index)
                ? "按住组合键再松开。Delete 清除，Esc 取消。"
                : "按住要绑定的键，再松开其中一个。Esc 取消。";
            updateLabels();
        }).bounds(x, y, width, 20).build();
        buttons.put(index, addRenderableWidget(button));
    }

    private void updateLabels() {
        buttons.forEach((index, button) -> {
            String name = toggles ? Skill.values()[index - SkillBindings.TOGGLE_START].title : SkillBindings.LABELS[index];
            var label = Component.literal(name + "  ·  " + (index == recording ? "等待输入…" : bindings.label(index)));
            button.setMessage(label);
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
        });
    }

    @Override
    public boolean keyPressed(KeyEvent key) {
        if (recording < 0) return super.keyPressed(key);
        if (key.key() == GLFW.GLFW_KEY_ESCAPE) {
            recording = -1;
            message = "";
            updateLabels();
        } else if (SkillBindings.optional(recording) && captured.isEmpty() && key.key() == GLFW.GLFW_KEY_DELETE) {
            save(Set.of());
            recording = -1;
            updateLabels();
        } else if (key.key() >= GLFW.GLFW_KEY_SPACE && key.key() <= GLFW.GLFW_KEY_LAST) {
            captured.add(key.key());
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent key) {
        if (recording < 0 || !captured.contains(key.key())) return super.keyReleased(key);
        if (bindings.conflict(recording, captured)) {
            message = "这组键已绑定到另一项技能。";
        } else {
            save(captured);
        }
        captured.clear();
        recording = -1;
        updateLabels();
        return true;
    }

    private void save(Set<Integer> keys) {
        try {
            bindings.bind(recording, keys);
            message = keys.isEmpty() ? "已清除绑定。" : "键位已保存。";
        } catch (IOException failure) {
            message = "保存失败，请检查配置目录权限。";
            SkillClient.LOGGER.warn("Could not save Skillcraft key bindings", failure);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float partialTick) {
        super.extractRenderState(graphics, x, y, partialTick);
        graphics.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        graphics.centeredText(font, message, width / 2, 26, 0xFFDDDDDD);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
