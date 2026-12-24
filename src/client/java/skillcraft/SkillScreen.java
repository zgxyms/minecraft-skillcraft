package skillcraft;

import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

final class SkillScreen extends Screen {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath("skillcraft", "textures/gui/mod_icon.png");
    private static final Skill[] SKILLS = {
        Skill.STRENGTH, Skill.DAMAGE, Skill.PROJECTILE_POWER, Skill.INSTANT_KILL, Skill.IMMUNITY,
        Skill.HEALTH, Skill.REGENERATION, Skill.RESISTANCE, Skill.LIFE_BUFFER, Skill.REVIVAL,
        Skill.SPEED, Skill.JUMP, Skill.FLIGHT, Skill.REPAIR, Skill.EXPERIENCE,
        Skill.EXCAVATION, Skill.HASTE, Skill.FORTUNE, Skill.LOOTING, Skill.CREATION
    };
    private final EnumMap<Skill, SkillCard> cards = new EnumMap<>(Skill.class);
    private InputWithModifiers input;
    private int page;
    private int ticks;

    SkillScreen() {
        super(Component.literal("技能专精"));
    }

    @Override
    protected void init() {
        cards.clear();
        addRenderableWidget(CharacterScreen.button(() -> minecraft.gui.setScreen(new CharacterScreen(this))));
        var dust = addRenderableWidget(Button.builder(Component.literal("浮"), clicked -> SkillClient.send(0, 6))
            .bounds(34, 6, 24, 20).build());
        dust.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("消耗 1 点经验，获得 1 个浮世之尘")));
        var forgotten = addRenderableWidget(Button.builder(Component.literal("遗"), clicked -> SkillClient.send(0, 9))
            .bounds(34, 27, 24, 20).build());
        forgotten.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("消耗 1 点经验，获得 1 个遗世之尘")));
        addRenderableWidget(Button.builder(Component.literal("免疫设置"), clicked -> openImmunity())
            .bounds(width - 61, 6, 55, 20).build());
        int columns = 5;
        int rows = Math.max(1, (height - 86) / 31);
        int pageSize = columns * rows;
        int pages = (SKILLS.length + pageSize - 1) / pageSize;
        page = Math.min(page, pages - 1);
        int buttonWidth = Math.min(130, (width - 12) / columns - 4);
        int left = (width - columns * (buttonWidth + 4) + 4) / 2;
        for (int i = 0; i < pageSize && page * pageSize + i < SKILLS.length; i++) {
            Skill skill = SKILLS[page * pageSize + i];
            SkillCard button = new SkillCard(skill, left + (i % columns) * (buttonWidth + 4),
                51 + (i / columns) * 31, buttonWidth);
            cards.put(skill, addRenderableWidget(button));
        }
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("‹"), clicked -> changePage(-1))
                .bounds(width / 2 - 68, height - 26, 30, 20).build()).active = page > 0;
            addRenderableWidget(Button.builder(Component.literal("›"), clicked -> changePage(1))
                .bounds(width / 2 + 38, height - 26, 30, 20).build()).active = page + 1 < pages;
        }
        updateButtons();
    }

    void openImmunity() {
        minecraft.gui.setScreen(new ImmunityScreen(this));
    }

    private void changePage(int direction) {
        page += direction;
        rebuildWidgets();
    }

    private void use(Skill skill) {
        if (SkillClient.snapshot == null) return;
        int operation = 0;
        if (input != null) {
            if (input.hasAltDown()) operation = 4;
            else if (input.hasControlDown()) operation = input.hasShiftDown() ? 3 : 2;
            else if (input.hasShiftDown()) operation = 1;
        }
        if (skill == Skill.IMMUNITY && operation <= 1) {
            SkillClient.send(skill.ordinal(), operation);
            openImmunity();
            return;
        }
        SkillClient.send(skill.ordinal(), operation);
    }

    private void updateButtons() {
        var data = SkillClient.snapshot;
        for (var entry : cards.entrySet()) {
            Skill skill = entry.getKey();
            int id = skill.ordinal();
            SkillCard button = entry.getValue();
            button.active = data != null;
            if (data == null) continue;
            int level = data.levels()[id];
            button.setLevel(level, data.enabled()[id]);
            String status = data.enabled()[id] ? "已启用" : "已停用";
            String cost = level == skill.max ? "已满级" : "升一级需要 " + ((level + 1) * data.multiplier()) + " 点经验";
            String description = SkillDescriptions.skill(skill, data.enabled()[id] ? level : 0, Integer.bitCount(data.immunities()));
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                level + "/" + skill.max + " · " + status + " · " + cost + "\n" + description)));
        }
    }

    @Override
    public void tick() {
        if (++ticks % 10 == 0) SkillClient.send(0, 5);
        updateButtons();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        if (click.button() == 0 && click.x() >= iconLeft() && click.x() < iconLeft() + 18
                && click.y() >= 3 && click.y() < 21) {
            SkillClient.send(0, 5);
            minecraft.gui.setScreen(new FreeUpgradeScreen(this));
            return true;
        }
        if (click.button() == 1 && SkillClient.snapshot != null) {
            for (var entry : cards.entrySet()) {
                if (entry.getValue().isMouseOver(click.x(), click.y())) {
                    minecraft.gui.setScreen(new TargetLevelScreen(this, entry.getKey()));
                    return true;
                }
            }
        }
        input = click;
        try {
            return super.mouseClicked(click, doubleClick);
        } finally {
            input = null;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent key) {
        if (key.input() == KeyMappingHelper.getBoundKeyOf(SkillClient.menu).getValue()) {
            onClose();
            return true;
        }
        input = key;
        try {
            return super.keyPressed(key);
        } finally {
            input = null;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float partialTick) {
        var data = SkillClient.snapshot;
        int titleLeft = iconLeft();
        graphics.blit(RenderPipelines.GUI_TEXTURED, ICON, titleLeft, 3, 0f, 0f, 18, 18, 128, 128, 128, 128);
        graphics.text(font, title, titleLeft + 22, 8, 0xFFFFFFFF);
        graphics.centeredText(font, data == null ? "正在同步技能…" : "经验点 " + data.experience() + "  ·  升级倍率 " + data.multiplier(),
            width / 2, 23, 0xFFB9D6FF);
        graphics.centeredText(font, "点击升级 · Ctrl 降级 · Shift 批量 · Alt 开关",
            width / 2, height - 37, 0xFFDDDDDD);
        super.extractRenderState(graphics, x, y, partialTick);
    }

    private int iconLeft() {
        return (width - font.width(title) - 22) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
    private final class SkillCard extends Button {
        private final Skill skill;
        private String levelText;
        private boolean enabled;

        SkillCard(Skill skill, int x, int y, int width) {
            super(x, y, width, 27, Component.literal(skill.title), pressed -> use(skill), DEFAULT_NARRATION);
            this.skill = skill;
            levelText = "… / " + skill.max;
        }

        void setLevel(int level, boolean enabled) {
            this.enabled = enabled;
            levelText = level + " / " + skill.max;
            setMessage(Component.literal(skill.title + " " + levelText));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            extractDefaultSprite(graphics);
            int center = getX() + getWidth() / 2;
            drawLine(graphics, skill.title, center, getY() + 5, enabled ? 0xFFFFFFFF : 0xFFAAAAAA);
            drawLine(graphics, levelText, center, getY() + 15, enabled ? 0xFFB9D6FF : 0xFFAAAAAA);
        }

        private void drawLine(GuiGraphicsExtractor graphics, String text, int center, int y, int color) {
            float scale = Math.min(1f, (getWidth() - 6f) / font.width(text));
            graphics.pose().pushMatrix();
            graphics.pose().translate(center, y);
            graphics.pose().scale(scale, scale);
            graphics.centeredText(font, text, 0, 0, color);
            graphics.pose().popMatrix();
        }
    }
}















