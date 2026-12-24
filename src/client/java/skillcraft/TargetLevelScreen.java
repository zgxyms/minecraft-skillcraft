package skillcraft;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class TargetLevelScreen extends Screen {
    private final SkillScreen parent;
    private final Skill skill;
    private EditBox field;
    private int pendingLevel = -1;
    private int previousLevel;
    private SkillPackets.Snapshot submittedAgainst;
    private int waitTicks;

    TargetLevelScreen(SkillScreen parent, Skill skill) {
        super(Component.literal(skill.title + " · 修改等级"));
        this.parent = parent;
        this.skill = skill;
    }

    @Override
    protected void init() {
        var data = SkillClient.snapshot;
        String previousText = field == null
            ? (data == null ? "" : Integer.toString(data.levels()[skill.ordinal()]))
            : field.getValue();
        field = new EditBox(font, width / 2 - 75, height / 2 - 10, 150, 20, Component.literal("目标等级"));
        field.setMaxLength(6);
        field.setHint(Component.literal("输入目标等级"));
        field.setValue(previousText);
        addRenderableWidget(field);
        addRenderableWidget(Button.builder(Component.literal("确定"), button -> submit())
            .bounds(width / 2 - 75, height / 2 + 20, 72, 20).build());
        addRenderableWidget(Button.builder(Component.literal("取消"), button -> onClose())
            .bounds(width / 2 + 3, height / 2 + 20, 72, 20).build());
        setInitialFocus(field);
        field.moveCursorToEnd(false);
        field.setHighlightPos(0);
    }

    private void submit() {
        var data = SkillClient.snapshot;
        if (data == null || pendingLevel >= 0 || !ClientPlayNetworking.canSend(SkillPackets.Target.TYPE)) return;
        String text = field.getValue().trim();
        if (text.isEmpty() || !text.chars().allMatch(c -> c >= '0' && c <= '9')) return;
        int requested = Integer.parseInt(text);
        int currentLevel = data.levels()[skill.ordinal()];
        if (data.locked()[skill.ordinal()] || requested > Math.max(data.maxima()[skill.ordinal()], currentLevel)) return;
        if (requested == currentLevel) {
            onClose();
            return;
        }
        previousLevel = currentLevel;
        pendingLevel = requested;
        submittedAgainst = data;
        waitTicks = 0;
        ClientPlayNetworking.send(new SkillPackets.Target(skill.ordinal(), requested));
    }

    @Override
    public boolean keyPressed(KeyEvent key) {
        if (key.key() == InputConstants.KEY_RETURN || key.key() == InputConstants.KEY_NUMPADENTER) {
            submit();
            return true;
        }
        return super.keyPressed(key);
    }

    @Override
    public void tick() {
        if (pendingLevel < 0) return;
        var data = SkillClient.snapshot;
        if (data != null && data != submittedAgainst) {
            int requested = pendingLevel;
            pendingLevel = -1;
            if (data.levels()[skill.ordinal()] == requested) {
                if (skill == Skill.IMMUNITY && requested > previousLevel) parent.openImmunity();
                else onClose();
            }
        } else if (++waitTicks >= 40) {
            pendingLevel = -1;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float partialTick) {
        graphics.centeredText(font, title, width / 2, height / 2 - 41, 0xFFFFFFFF);
        var data = SkillClient.snapshot;
        int level = data == null ? 0 : data.levels()[skill.ordinal()];
        graphics.centeredText(font, "当前 " + level + " / " + (data == null ? skill.max : data.maxima()[skill.ordinal()]), width / 2, height / 2 - 27, 0xFFB9D6FF);
        super.extractRenderState(graphics, x, y, partialTick);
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

