package skillcraft;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class FreeUpgradeScreen extends Screen {
    private final SkillScreen parent;
    private EditBox phrase;
    private Button confirm;
    private int ticks;

    FreeUpgradeScreen(SkillScreen parent) {
        super(Component.literal("个人免费升级"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        String previous = phrase == null ? "" : phrase.getValue();
        phrase = new EditBox(font, width / 2 - 86, height / 2 - 4, 172, 20, Component.literal("确认语句"));
        phrase.setMaxLength(32);
        phrase.setValue(previous);
        phrase.setHint(Component.literal("输入确认语句"));
        addRenderableWidget(phrase);
        confirm = addRenderableWidget(Button.builder(Component.literal("确定"), button -> submit())
            .bounds(width / 2 - 86, height / 2 + 25, 82, 20).build());
        addRenderableWidget(Button.builder(Component.literal("返回"), button -> onClose())
            .bounds(width / 2 + 4, height / 2 + 25, 82, 20).build());
        setInitialFocus(phrase);
        tick();
    }

    private void submit() {
        if (confirm.active && ClientPlayNetworking.canSend(SkillPackets.FreeUpgradeConfirmation.TYPE)) {
            ClientPlayNetworking.send(new SkillPackets.FreeUpgradeConfirmation(phrase.getValue()));
        }
    }

    @Override
    public void tick() {
        var snapshot = SkillClient.snapshot;
        confirm.active = snapshot != null && snapshot.freeEligible() && !snapshot.freeActive();
        phrase.setEditable(confirm.active);
        if (++ticks % 20 == 0) SkillClient.send(0, 5);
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
    public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float partialTick) {
        var snapshot = SkillClient.snapshot;
        String status = snapshot == null ? "正在同步资格…" : snapshot.freeActive() ? "个人免费升级已开启"
            : snapshot.freeEligible() ? "输入「我是个废物」以确认开启" : "当前没有开启资格";
        graphics.centeredText(font, title, width / 2, height / 2 - 36, 0xFFFFFFFF);
        graphics.centeredText(font, status, width / 2, height / 2 - 21, 0xFFB9D6FF);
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
