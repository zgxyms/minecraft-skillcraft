package skillcraft;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attributes;

final class CharacterScreen extends Screen {
    private final SkillScreen parent;

    CharacterScreen(SkillScreen parent) {
        super(Component.literal("人物属性"));
        this.parent = parent;
    }

    static Button button(Runnable action) {
        return Button.builder(Component.literal("人"), clicked -> action.run())
            .bounds(6, 6, 24, 20).tooltip(Tooltip.create(Component.literal("人物属性"))).build();
    }

    @Override
    protected void init() {
        addRenderableWidget(button(this::onClose));
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        var player = minecraft.player;
        if (player == null) return;

        int panelWidth = Math.min(312, width - 14);
        int left = (width - panelWidth) / 2;
        int top = Math.max(30, (height - 154) / 2);
        int bottom = Math.min(height - 5, top + 150);
        int portraitWidth = panelWidth >= 240 ? 76 : 48;
        int contentLeft = left + portraitWidth + 17;
        int right = left + panelWidth - 10;
        graphics.fill(left, top, left + panelWidth, bottom, 0xF2151D29);
        graphics.fill(left, top, left + panelWidth, top + 1, 0xFF66CDBC);
        graphics.fill(left + 6, top + 7, contentLeft - 8, bottom - 7, 0xFF202D3C);

        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, left + 7, top + 8,
            contentLeft - 9, bottom - 8, portraitWidth / 3, 0.05f, mouseX, mouseY, player);

        graphics.text(font, player.getDisplayName(), contentLeft, top + 9, 0xFFFFFFFF);
        graphics.text(font, "生命  " + number(player.getHealth()) + " / " + number(player.getMaxHealth()),
            contentLeft, top + 23, 0xFFFFA1A6);
        int barWidth = right - contentLeft;
        int healthWidth = Math.round(barWidth * Math.clamp(player.getHealth() / player.getMaxHealth(), 0, 1));
        graphics.fill(contentLeft, top + 34, right, top + 38, 0xFF462B37);
        graphics.fill(contentLeft, top + 34, contentLeft + healthWidth, top + 38, 0xFFEB6876);

        metric(graphics, "攻击伤害", player.getAttributeValue(Attributes.ATTACK_DAMAGE), contentLeft, right, top + 46);
        metric(graphics, "攻击速度", player.getAttributeValue(Attributes.ATTACK_SPEED), contentLeft, right, top + 59);
        metric(graphics, "护甲", player.getArmorValue(), contentLeft, right, top + 72);
        metric(graphics, "盔甲韧性", player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), contentLeft, right, top + 85);
        metric(graphics, "移动速度", player.getAttributeValue(Attributes.MOVEMENT_SPEED), contentLeft, right, top + 98);
        metric(graphics, "幸运", player.getAttributeValue(Attributes.LUCK), contentLeft, right, top + 111);
        metric(graphics, "经验等级", player.experienceLevel, contentLeft, right, top + 124);
        graphics.centeredText(font, title, width / 2, 11, 0xFFE3F5F3);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void metric(GuiGraphicsExtractor graphics, String label, double value, int left, int right, int y) {
        if (y + font.lineHeight > height - 7) return;
        String text = number(value);
        graphics.text(font, label, left, y, 0xFFC4CFDF);
        graphics.text(font, text, right - font.width(text), y, 0xFFF4F8FF);
    }

    private static String number(double value) {
        if (value == Math.rint(value)) return Long.toString((long) value);
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
