package skillcraft;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class SkillScreen extends Screen {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath("skillcraft", "textures/gui/mod_icon.png");
    private static final Skill[] SKILLS = {
        Skill.STRENGTH, Skill.PROJECTILE_POWER, Skill.DAMAGE, Skill.REVIVAL, Skill.INSTANT_KILL,
        Skill.HEALTH, Skill.LIFE_MULTIPLIER, Skill.LIFE_BUFFER, Skill.RESILIENCE, Skill.CREATION,
        Skill.DAMAGE_REDUCTION, Skill.FLIGHT, Skill.REPAIR, Skill.EXPERIENCE,
        Skill.SPEED, Skill.JUMP, Skill.HASTE, Skill.FORTUNE, Skill.LOOTING,
        Skill.EXCAVATION, Skill.TELEPORT, Skill.SMELT_SILK, Skill.EXPERIENCE_GAIN, Skill.COOLDOWN_REDUCTION,
        Skill.DROP_MULTIPLIER, Skill.HEAT_RAY, Skill.ENTITY_REACH, Skill.BLOCK_REACH
    };
    private final EnumMap<Skill, SkillCard> cards = new EnumMap<>(Skill.class);
    private Button dust;
    private Button forgotten;
    private InputWithModifiers input;
    private final SkillScreen parent;
    private final boolean binaryPage;
    private final int[] pages = new int[4];
    private List<List<Skill>> displayedGroups = List.of();
    private static final int MAIN = 0;
    private static final int DISABLED = 1;
    private static final int LOCKED = 2;
    private static final int BINARY = 3;
    private static final int CARD_STEP = 31;
    private static final int TITLE_Y = 29;
    private static final int GRID_Y = 66;
    private static final int BINARY_GRID_Y = 33;
    private static final int BINARY_ROWS = 7;
    private int ticks;
    private String toggleFeedback = "";
    private int toggleFeedbackTicks;
    private Skill scrollSkill;
    private double scrollRemainder;

    SkillScreen() {
        this(null, false);
    }

    private SkillScreen(SkillScreen parent, boolean binaryPage) {
        super(Component.literal(parent == null ? "技能专精" : binaryPage ? "技能启停" : "停用与锁定"));
        this.parent = parent;
        this.binaryPage = binaryPage;
    }

    private static List<List<Skill>> groupSkills(SkillPackets.Snapshot data) {
        var main = new ArrayList<Skill>();
        var disabled = new ArrayList<Skill>();
        var locked = new ArrayList<Skill>();
        var binary = new ArrayList<Skill>();
        if (data != null) {
            for (Skill skill : SKILLS) {
                if (skill.binary()) continue;
                int id = skill.ordinal();
                if (data.locked()[id]) locked.add(skill);
                else if (data.enabled()[id]) main.add(skill);
                else disabled.add(skill);
            }
        }
        if (data != null) for (Skill skill : Skill.values()) if (skill.binary()) binary.add(skill);
        return List.of(main, disabled, locked, binary);
    }

    @Override
    protected void init() {
        cards.clear();
        scrollSkill = null;
        scrollRemainder = 0;
        displayedGroups = groupSkills(SkillClient.snapshot);
        if (parent != null) {
            addRenderableWidget(Button.builder(Component.literal("返回"), clicked -> onClose())
                .bounds(6, 6, 45, 20).build());
            if (binaryPage) {
                addGrid(BINARY, Math.clamp(width / 70, 2, 6), 6, width - 12, BINARY_GRID_Y);
                updateButtons();
                return;
            }
            int split = width / 2;
            addGrid(DISABLED, 3, 6, split - 12, GRID_Y + 12);
            addGrid(LOCKED, 3, split + 6, width - split - 12, GRID_Y + 12);
            updateButtons();
            return;
        }

        addRenderableWidget(CharacterScreen.button(() -> minecraft.gui.setScreen(new CharacterScreen(this))));
        dust = addRenderableWidget(Button.builder(Component.literal("浮"), clicked -> SkillClient.send(0, 6))
            .bounds(34, 6, 24, 20).build());
        forgotten = addRenderableWidget(Button.builder(Component.literal("遗"), clicked -> SkillClient.send(0, 9))
            .bounds(62, 6, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal("技能启停"), clicked -> openImmunity())
            .bounds(width - 61, 6, 55, 20).build());
        addRenderableWidget(Button.builder(Component.literal("键位设置"), clicked ->
            minecraft.gui.setScreen(new SkillBindingsScreen(this, SkillClient.bindings)))
            .bounds(width - 120, 6, 55, 20).build());
        addRenderableWidget(Button.builder(Component.literal("停用与锁定"), clicked ->
            minecraft.gui.setScreen(new SkillScreen(this, false)))
            .bounds(width - 190, 6, 66, 20).build());
        addGrid(MAIN, 6, 6, width - 12, GRID_Y);
        updateButtons();
    }

    private void addGrid(int group, int columns, int x, int gridWidth, int top) {
        List<Skill> skills = displayedGroups.get(group);
        int rows = binaryPage ? BINARY_ROWS : Math.max(1, (height - top - 41) / CARD_STEP);
        int step = binaryPage ? Math.clamp((height - top - 41) / BINARY_ROWS, 12, CARD_STEP) : CARD_STEP;
        int cardHeight = Math.min(27, step - 3);
        int pageSize = columns * rows;
        int pageCount = Math.max(1, (skills.size() + pageSize - 1) / pageSize);
        int page = pages[group] = Math.clamp(pages[group], 0, pageCount - 1);
        int buttonWidth = Math.max(7, Math.min(130, (gridWidth + 4) / columns - 4));
        int left = x + (gridWidth - columns * (buttonWidth + 4) + 4) / 2;
        for (int i = 0; i < pageSize && page * pageSize + i < skills.size(); i++) {
            Skill skill = skills.get(page * pageSize + i);
            var button = new SkillCard(skill, left + (i % columns) * (buttonWidth + 4),
                top + (i / columns) * step, buttonWidth, cardHeight);
            cards.put(skill, addRenderableWidget(button));
        }
        if (pageCount > 1) {
            int center = x + gridWidth / 2;
            addRenderableWidget(Button.builder(Component.literal("‹"), clicked -> changePage(group, -1))
                .bounds(center - 48, height - 26, 30, 20).build()).active = page > 0;
            addRenderableWidget(Button.builder(Component.literal("›"), clicked -> changePage(group, 1))
                .bounds(center + 18, height - 26, 30, 20).build()).active = page + 1 < pageCount;
        }
    }

    void openImmunity() {
        minecraft.gui.setScreen(new SkillScreen(this, true));
    }

    private void changePage(int group, int direction) {
        pages[group] += direction;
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
        SkillClient.send(skill.ordinal(), operation);
    }

    private void updateButtons() {
        var data = SkillClient.snapshot;
        if (parent == null) {
            updateDustButton(dust, DustAccess.WORLDLY, "浮世之尘", data);
            updateDustButton(forgotten, DustAccess.OTHERWORLDLY, "遗世之尘", data);
        }
        for (var entry : cards.entrySet()) {
            Skill skill = entry.getKey();
            int id = skill.ordinal();
            SkillCard button = entry.getValue();
            button.active = data != null && !data.locked()[id];
            if (data == null) continue;
            int level = data.levels()[id];
            int max = data.maxima()[id];
            boolean locked = data.locked()[id];
            int configuredMax = data.configuredMaxima()[id];
            button.setLevel(level, configuredMax, data.enabled()[id], locked);
            String status = locked ? "管理员已锁定" : data.enabled()[id] ? "已启用" : "已停用";
            String cost = locked ? "禁止升降级" : level >= max ? "已达等级上限"
                : "升一级需要 " + data.nextPrices()[id] + " 点经验";
            String description = SkillDescriptions.skill(skill, data.enabled()[id] ? level : 0,
                Integer.bitCount(data.immunities()), data);
            String cap = !locked && max < configuredMax ? "\n管理员限制：最高可升到 " + max + " 级" : "";
            button.setTooltip(Tooltip.create(Component.literal(
                level + "/" + configuredMax + " · " + status + " · " + cost + cap + "\n" + description)));
        }
    }

    private void updateDustButton(Button button, DustAccess access, String title, SkillPackets.Snapshot data) {
        boolean allowed = data != null && access.allowed(minecraft.player, DustAccess.WHOLE);
        button.active = allowed && data.experience() >= data.dustPrice();
        String tooltip = data == null ? "正在同步…" : !allowed ? title + "已被管理员锁定"
            : "消耗 " + data.dustPrice() + " 点经验，获得 1 个" + title;
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(tooltip)));
    }

    void showToggleFeedback(String feedback) {
        toggleFeedback = feedback;
        toggleFeedbackTicks = 40;
    }

    @Override
    public void tick() {
        if (toggleFeedbackTicks > 0) toggleFeedbackTicks--;
        if (++ticks % 10 == 0) SkillClient.send(0, 5);
        if (!displayedGroups.equals(groupSkills(SkillClient.snapshot))) rebuildWidgets();
        else updateButtons();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0 || SkillClient.snapshot == null) {
            return super.mouseScrolled(x, y, horizontal, vertical);
        }
        for (var entry : cards.entrySet()) {
            SkillCard card = entry.getValue();
            if (!card.active || !card.isMouseOver(x, y)) continue;

            Skill skill = entry.getKey();
            if (scrollSkill != skill) {
                scrollSkill = skill;
                scrollRemainder = 0;
            }
            scrollRemainder += vertical;
            int steps = (int) scrollRemainder;
            scrollRemainder -= steps;
            int operation = steps > 0 ? 0 : 2;
            // Use the server's single-level action without the click handler's screen transition.
            for (int i = 0; i < Math.abs(steps); i++) SkillClient.send(skill.ordinal(), operation);
            return true;
        }
        scrollSkill = null;
        scrollRemainder = 0;
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        if (parent == null && click.button() == 0 && click.x() >= iconLeft() && click.x() < iconLeft() + 18
                && click.y() >= TITLE_Y && click.y() < TITLE_Y + 18) {
            SkillClient.send(0, 5);
            minecraft.gui.setScreen(new FreeUpgradeScreen(this));
            return true;
        }
        if (click.button() == 1 && SkillClient.snapshot != null) {
            for (var entry : cards.entrySet()) {
                if (entry.getValue().active && entry.getValue().isMouseOver(click.x(), click.y())) {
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
        if (parent == null) {
            int titleLeft = iconLeft();
            graphics.blit(RenderPipelines.GUI_TEXTURED, ICON, titleLeft, TITLE_Y, 0f, 0f, 18, 18, 128, 128, 128, 128);
            graphics.text(font, title, titleLeft + 22, TITLE_Y + 5, 0xFFFFFFFF);
        } else {
            graphics.centeredText(font, title, width / 2, binaryPage ? 6 : TITLE_Y + 5, 0xFFFFFFFF);
            if (!binaryPage) {
                int split = width / 2;
                drawPanel(graphics, DISABLED, "停用技能", 4, split - 2);
                drawPanel(graphics, LOCKED, "锁定技能", split + 2, width - 4);
            }
        }
        graphics.centeredText(font, data == null ? "正在同步技能…" : "经验点 " + data.experience() + "  ·  升级倍率 " + data.multiplier(),
            width / 2, binaryPage ? 18 : TITLE_Y + 21, 0xFFB9D6FF);
        graphics.centeredText(font, toggleFeedbackTicks > 0 ? toggleFeedback
            : "滚轮升降级 · 点击升级 · Ctrl 降级 · Shift 批量 · Alt 开关",
            width / 2, height - 37, 0xFFDDDDDD);
        super.extractRenderState(graphics, x, y, partialTick);
    }

    private void drawPanel(GuiGraphicsExtractor graphics, int group, String name, int left, int right) {
        int center = (left + right) / 2;
        graphics.fill(left, GRID_Y - 4, right, height - 40, 0x80303947);
        graphics.centeredText(font, name, center, GRID_Y, 0xFFFFFFFF);
        if (SkillClient.snapshot != null && displayedGroups.get(group).isEmpty()) {
            graphics.centeredText(font, "暂无" + name, center, GRID_Y + 20, 0xFFADBAC9);
        }
    }

    @Override
    public void onClose() {
        if (parent == null) super.onClose();
        else minecraft.gui.setScreen(parent);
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

        SkillCard(Skill skill, int x, int y, int width, int height) {
            super(x, y, width, height, Component.literal(skill.title), pressed -> use(skill), DEFAULT_NARRATION);
            this.skill = skill;
            levelText = "… / " + skill.max;
        }

        void setLevel(int level, int max, boolean enabled, boolean locked) {
            this.enabled = enabled && (!skill.binary() || level > 0);
            levelText = level + " / " + max + (skill.binary() ? (locked ? " · 锁定" : this.enabled ? " · 开启" : " · 关闭") : "");
            setMessage(Component.literal(skill.title + " " + levelText));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            extractDefaultSprite(graphics);
            int center = getX() + getWidth() / 2;
            int textTop = getY() + Math.max(0, (getHeight() - 18) / 2);
            drawLine(graphics, skill.title, center, textTop, enabled ? 0xFFFFFFFF : 0xFFAAAAAA);
            drawLine(graphics, levelText, center, textTop + 9, enabled ? 0xFFB9D6FF : 0xFFAAAAAA);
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















