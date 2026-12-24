package skillcraft;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import static skillcraft.AttributeDetails.number;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attributes;

final class CharacterScreen extends Screen {
    private static final int HEAL_BUTTON_WIDTH = 38;
    private final SkillScreen parent;
    private Button healButton;
    private int ticks;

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
        int right = (width + panelWidth()) / 2 - 10;
        healButton = addRenderableWidget(Button.builder(Component.literal("回血"),
                clicked -> SkillClient.send(0, SkillPackets.Action.RESTORE_HEALTH))
            .bounds(right - HEAL_BUTTON_WIDTH, panelTop() + 19, HEAL_BUTTON_WIDTH, 14)
            .build());
        SkillClient.send(0, 5);
        updateHealButton();
    }

    @Override
    public void tick() {
        if (++ticks % 10 == 0) SkillClient.send(0, 5);
        updateHealButton();
    }

    private void updateHealButton() {
        var player = minecraft.player;
        var snapshot = SkillClient.snapshot;
        if (snapshot != null) healButton.setTooltip(Tooltip.create(Component.literal(
            "消耗 " + snapshot.healPrice() + " 点经验，恢复全部生命值")));
        healButton.active = player != null && player.isAlive() && !player.isSpectator()
            && player.getHealth() < player.getMaxHealth()
            && snapshot != null && snapshot.experience() >= snapshot.healPrice();
    }

    private int panelWidth() {
        return Math.min(312, width - 14);
    }

    private int panelTop() {
        return Math.max(30, (height - 166) / 2);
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

        int panelWidth = panelWidth();
        int left = (width - panelWidth) / 2;
        int top = panelTop();
        int bottom = Math.min(height - 5, top + 169);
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

        if (inside(mouseX, mouseY, contentLeft, right, top + 22, 17)
                && !inside(mouseX, mouseY, healButton.getX(), right, healButton.getY(), healButton.getHeight())) {
            details(graphics, player, "最大生命", Attributes.MAX_HEALTH, mouseX, mouseY);
        }
        attribute(graphics, player, "攻击伤害", Attributes.ATTACK_DAMAGE, contentLeft, right, top + 46, mouseX, mouseY);
        var snapshot = SkillClient.snapshot;
        int damageIndex = Skill.DAMAGE.ordinal();
        int damageLevel = snapshot != null && snapshot.enabled()[damageIndex] ? snapshot.levels()[damageIndex] : 0;
        double multiplier = snapshot == null ? 1 : Math.pow(snapshot.damageBase(), damageLevel);
        double attack = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        String predicted = snapshot == null ? "—" : number(Skillcraft.applyDamageMultiplier(
            (float) attack, snapshot.damageBase(), damageLevel));
        metric(graphics, "减免前预估伤害", predicted, contentLeft, right, top + 58);

        attribute(graphics, player, "攻击速度", Attributes.ATTACK_SPEED, contentLeft, right, top + 70, mouseX, mouseY);
        attribute(graphics, player, "护甲", Attributes.ARMOR, contentLeft, right, top + 82, mouseX, mouseY);
        attribute(graphics, player, "盔甲韧性", Attributes.ARMOR_TOUGHNESS, contentLeft, right, top + 94, mouseX, mouseY);
        attribute(graphics, player, "移动速度", Attributes.MOVEMENT_SPEED, contentLeft, right, top + 106, mouseX, mouseY);
        attribute(graphics, player, "幸运", Attributes.LUCK, contentLeft, right, top + 118, mouseX, mouseY);
        metric(graphics, "经验等级", Integer.toString(player.experienceLevel), contentLeft, right, top + 130);
        metric(graphics, "伤害倍率", snapshot == null ? "—" : "×" + (Double.isFinite(multiplier)
            ? number(multiplier) : number(snapshot.damageBase()) + "^" + damageLevel), contentLeft, right, top + 142);
        graphics.centeredText(font, title, width / 2, 11, 0xFFE3F5F3);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void attribute(GuiGraphicsExtractor graphics, Player player, String label, Holder<Attribute> key,
                           int left, int right, int y, int mouseX, int mouseY) {
        if (y + font.lineHeight > height - 7) return;
        boolean hovered = inside(mouseX, mouseY, left, right, y, 11);
        if (hovered) {
            graphics.fill(left - 3, y - 1, right + 3, y + 10, 0xFF324354);
            details(graphics, player, label, key, mouseX, mouseY);
        }
        var instance = player.getAttribute(key);
        metric(graphics, label, instance == null ? "—" : number(instance.getValue()), left, right, y);
    }

    private void details(GuiGraphicsExtractor graphics, Player player, String label, Holder<Attribute> key,
                         int mouseX, int mouseY) {
        var tooltip = AttributeDetails.tooltip(label, player.getAttribute(key), minecraft.hasShiftDown(),
            Math.max(9, (height - 20) / 10));
        graphics.setComponentTooltipForNextFrame(font, tooltip, mouseX, mouseY);
    }

    private static boolean inside(int x, int y, int left, int right, int top, int rowHeight) {
        return x >= left && x <= right && y >= top && y < top + rowHeight;
    }

    private void metric(GuiGraphicsExtractor graphics, String label, String value, int left, int right, int y) {
        if (y + font.lineHeight > height - 7) return;
        graphics.text(font, label, left, y, 0xFFC4CFDF);
        graphics.text(font, value, right - font.width(value), y, 0xFFF4F8FF);
    }
}

