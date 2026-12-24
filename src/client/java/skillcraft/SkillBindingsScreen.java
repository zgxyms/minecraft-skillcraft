package skillcraft;

import java.io.IOException;
import java.util.LinkedHashSet;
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
    private final Button[] buttons = new Button[SkillBindings.IDS.length];
    private final Set<Integer> captured = new LinkedHashSet<>();
    private int recording = -1;
    private String message = "";

    SkillBindingsScreen(Screen parent, SkillBindings bindings) {
        super(Component.literal("技能键位设置"));
        this.parent = parent;
        this.bindings = bindings;
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(width - 16, 300);
        for (int i = 0; i < buttons.length; i++) {
            int index = i;
            buttons[i] = addRenderableWidget(Button.builder(Component.empty(), button -> {
                recording = index;
                captured.clear();
                message = index == SkillBindings.HEAT_RAY
                    ? "按住组合键再松开。Delete 清除，Esc 取消。"
                    : "按住要绑定的键，再松开其中一个。Esc 取消。";
                updateLabels();
            }).bounds((width - buttonWidth) / 2, height / 2 - 49 + i * 24, buttonWidth, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("返回"), button -> onClose())
            .bounds(width / 2 - 44, Math.min(height - 24, height / 2 + 60), 88, 20).build());
        updateLabels();
    }

    private void updateLabels() {
        for (int i = 0; i < buttons.length; i++) {
            buttons[i].setMessage(Component.literal(SkillBindings.LABELS[i] + "  ·  "
                + (i == recording ? "等待输入…" : bindings.label(i))));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent key) {
        if (recording < 0) return super.keyPressed(key);
        if (key.key() == GLFW.GLFW_KEY_ESCAPE) {
            recording = -1;
            message = "";
            updateLabels();
        } else if (recording == SkillBindings.HEAT_RAY && captured.isEmpty() && key.key() == GLFW.GLFW_KEY_DELETE) {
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
        graphics.centeredText(font, title, width / 2, Math.max(4, height / 2 - 79), 0xFFFFFFFF);
        graphics.centeredText(font, message, width / 2, Math.max(15, height / 2 - 63), 0xFFDDDDDD);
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
