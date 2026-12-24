package skillcraft;

import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

final class SkillScreen extends Screen {
    private static final Skill[] SKILLS = {
        Skill.STRENGTH, Skill.DAMAGE, Skill.PROJECTILE_POWER, Skill.INSTANT_KILL, Skill.LOOTING, Skill.FORTUNE,
        Skill.HEALTH, Skill.REGENERATION, Skill.RESISTANCE, Skill.FIRE, Skill.IMMUNITY, Skill.REVIVAL,
        Skill.SPEED, Skill.JUMP, Skill.DOLPHIN, Skill.EXCAVATION, Skill.HASTE, Skill.REPAIR,
        Skill.EXPERIENCE, Skill.CREATION
    };
    private final EnumMap<Skill, Button> cards = new EnumMap<>(Skill.class);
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
        var dust = addRenderableWidget(Button.builder(Component.literal("尘"), clicked -> SkillClient.send(0, 6))
            .bounds(34, 6, 24, 20).build());
        dust.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("消耗 1 点经验，获得 1 个浮世之尘")));
        addRenderableWidget(Button.builder(Component.literal("免疫设置"), clicked -> openImmunity())
            .bounds(width - 61, 6, 55, 20).build());
        int columns = Math.clamp((width - 8) / 43, 1, 6);
        int rows = Math.max(1, (height - 74) / 23);
        int pageSize = columns * rows;
        int pages = (SKILLS.length + pageSize - 1) / pageSize;
        page = Math.min(page, pages - 1);
        int buttonWidth = Math.min(130, (width - 12) / columns - 4);
        int left = (width - columns * (buttonWidth + 4) + 4) / 2;
        for (int i = 0; i < pageSize && page * pageSize + i < SKILLS.length; i++) {
            Skill skill = SKILLS[page * pageSize + i];
            Button button = Button.builder(Component.literal(skill.title), clicked -> use(skill))
                .bounds(left + (i % columns) * (buttonWidth + 4), 39 + (i / columns) * 23, buttonWidth, 20)
                .build();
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

    private void openImmunity() {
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
            Button button = entry.getValue();
            button.active = data != null;
            if (data == null) continue;
            button.setMessage(Component.literal(width >= 490 ? skill.title + " " + data.levels()[id] + "/" + skill.max : skill.title)
                .withColor(data.enabled()[id] ? 0xFFFFFF : 0x999999));
            int level = data.levels()[id];
            String status = data.enabled()[id] ? "已启用" : "已停用";
            String cost = level == skill.max ? "已满级" : "升一级需要 " + ((level + 1) * data.multiplier()) + " 点经验";
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(data.levels()[id] + "/" + skill.max + " · " + status + " · " + cost)));
        }
    }

    @Override
    public void tick() {
        if (++ticks % 10 == 0) SkillClient.send(0, 5);
        updateButtons();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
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
        graphics.centeredText(font, title, width / 2, 9, 0xFFFFFFFF);
        graphics.centeredText(font, data == null ? "正在同步技能…" : "经验点 " + data.experience() + "  ·  升级倍率 " + data.multiplier(),
            width / 2, 23, 0xFFB9D6FF);
        graphics.centeredText(font, "点击升级 · Ctrl 降级 · Shift 批量 · Alt 开关",
            width / 2, height - 37, 0xFFDDDDDD);
        super.extractRenderState(graphics, x, y, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}





