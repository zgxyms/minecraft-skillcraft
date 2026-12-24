package skillcraft;

import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class ImmunityScreen extends Screen {
    private final SkillScreen parent;
    private final boolean bulk;
    private final EnumMap<Immunity, Button> buttons = new EnumMap<>(Immunity.class);
    private SkillPackets.Snapshot awaiting;
    private int awaitingTicks;
    private int page;
    private int initialLevel = -1;

    ImmunityScreen(SkillScreen parent, boolean bulk) {
        super(Component.literal("选择免疫效果"));
        this.parent = parent;
        this.bulk = bulk;
    }

    @Override
    protected void init() {
        buttons.clear();
        int columns = Math.clamp((width - 12) / 110, 1, 4);
        int rows = Math.max(1, (height - 69) / 22);
        int capacity = columns * rows;
        int pages = (Immunity.OPTIONS.length + capacity - 1) / capacity;
        page = Math.min(page, pages - 1);
        int step = Math.min(126, (width - 12) / columns);
        int left = (width - columns * step) / 2;
        for (int i = 0; i < capacity && page * capacity + i < Immunity.OPTIONS.length; i++) {
            Immunity option = Immunity.OPTIONS[page * capacity + i];
            Button button = Button.builder(Component.literal(option.title), clicked -> choose(option))
                .bounds(left + i % columns * step, 35 + i / columns * 22, step - 4, 20).build();
            buttons.put(option, addRenderableWidget(button));
        }
        addRenderableWidget(Button.builder(Component.literal("返回"), clicked -> onClose())
            .bounds(width / 2 - 31, height - 25, 62, 20).build());
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("‹"), clicked -> page(-1))
                .bounds(width / 2 - 67, height - 25, 30, 20).build()).active = page > 0;
            addRenderableWidget(Button.builder(Component.literal("›"), clicked -> page(1))
                .bounds(width / 2 + 37, height - 25, 30, 20).build()).active = page + 1 < pages;
        }
        update();
    }

    private void page(int offset) {
        page += offset;
        rebuildWidgets();
    }

    private void choose(Immunity option) {
        if (awaiting != null) return;
        awaiting = SkillClient.snapshot;
        awaitingTicks = 0;
        SkillClient.send(option.ordinal(), 7);
        update();
    }

    private void update() {
        var data = SkillClient.snapshot;
        if (data == null) return;
        int level = data.levels()[Skill.IMMUNITY.ordinal()];
        if (initialLevel < 0) initialLevel = level;
        boolean affordable = level < Skill.IMMUNITY.max && data.experience() >= (level + 1) * data.multiplier();
        for (var entry : buttons.entrySet()) {
            boolean selected = (data.immunities() & entry.getKey().bit()) != 0;
            entry.getValue().active = !selected && affordable && awaiting == null;
            entry.getValue().setMessage(Component.literal(entry.getKey().title + (selected ? " ✓" : "")));
        }
    }

    @Override
    public void tick() {
        if (awaiting != null && (awaiting != SkillClient.snapshot || ++awaitingTicks > 40)) {
            var data = SkillClient.snapshot;
            awaiting = null;
            if (data != null) {
                int level = data.levels()[Skill.IMMUNITY.ordinal()];
                boolean finished = level >= Skill.IMMUNITY.max || data.experience() < (level + 1) * data.multiplier();
                if (level > initialLevel && (!bulk || finished)) {
                    onClose();
                    return;
                }
            }
        }
        update();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float partialTick) {
        graphics.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        var data = SkillClient.snapshot;
        if (data != null) {
            int level = data.levels()[Skill.IMMUNITY.ordinal()];
            String details = level == Skill.IMMUNITY.max ? "已满级" :
                "第 " + (level + 1) + " 级 · " + ((level + 1) * data.multiplier()) + " 点经验";
            graphics.centeredText(font, details, width / 2, 21, 0xFFB9D6FF);
        }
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
