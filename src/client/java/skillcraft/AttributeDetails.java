package skillcraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

final class AttributeDetails {
    private AttributeDetails() {}

    static List<Component> tooltip(String label, AttributeInstance instance, boolean expanded, int maxLines) {
        var rows = new ArrayList<Component>();
        rows.add(Component.literal(label).withColor(0xFFE09A));
        if (instance == null) {
            rows.add(Component.literal("当前客户端没有该属性的数据").withColor(0xAAB7C5));
            return rows;
        }
        var modifiers = instance.getModifiers().stream()
            .sorted(Comparator.comparing(AttributeModifier::id)).toList();
        double base = instance.getBaseValue();
        double addition = 0;
        double baseMultiplier = 0;
        double totalMultiplier = 1;
        for (var modifier : modifiers) {
            switch (modifier.operation()) {
                case ADD_VALUE -> addition += modifier.amount();
                case ADD_MULTIPLIED_BASE -> baseMultiplier += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> totalMultiplier *= 1 + modifier.amount();
            }
        }
        row(rows, "基础值", number(base));
        row(rows, "固定加成", signed(addition));
        for (var modifier : modifiers) {
            if (modifier.id().getNamespace().equals("minecraft") && modifier.id().getPath().equals("effect.strength")) {
                row(rows, "其中力量效果", signed(modifier.amount()));
            } else if (modifier.id().equals(SkillAttributes.STRENGTH)) {
                row(rows, "其中力量技能", signed(modifier.amount()));
            } else if (modifier.id().equals(SkillAttributes.HEALTH)) {
                row(rows, "其中生命健康技能", signed(modifier.amount()));
            }
        }
        row(rows, "基础倍率", signed(baseMultiplier * 100) + "%");
        row(rows, "总倍率", "×" + number(totalMultiplier));
        row(rows, "计算值", number((base + addition) * (1 + baseMultiplier) * totalMultiplier));
        row(rows, "当前生效值", number(instance.getValue()));
        if (expanded) {
            for (var modifier : modifiers) {
                if (rows.size() >= maxLines - 1) {
                    rows.add(Component.literal("其余修正项已折叠").withColor(0xAAB7C5));
                    break;
                }
                String change = switch (modifier.operation()) {
                    case ADD_VALUE -> "固定 " + signed(modifier.amount());
                    case ADD_MULTIPLIED_BASE -> "基础 " + signed(modifier.amount() * 100) + "%";
                    case ADD_MULTIPLIED_TOTAL -> "总倍率 ×" + number(1 + modifier.amount());
                };
                rows.add(Component.literal(change + "  " + modifier.id())
                    .withColor(modifier.amount() < 0 ? 0xFF9B9B : 0xAFEADB));
            }
        } else if (!modifiers.isEmpty()) {
            rows.add(Component.literal("按住 Shift 查看各条修正项").withColor(0xAAB7C5));
        }
        return rows;
    }

    private static void row(List<Component> rows, String label, String value) {
        rows.add(Component.literal(label + "  " + value).withColor(0xC9D9EE));
    }

    static String number(double value) {
        if (value == Math.rint(value) && Math.abs(value) < Long.MAX_VALUE) return Long.toString((long) value);
        if (Math.abs(value) >= 1000000 || (value != 0 && Math.abs(value) < 0.0001)) {
            return String.format(Locale.ROOT, "%.3e", value);
        }
        return String.format(Locale.ROOT, "%.4f", value).replaceFirst("0+$", "").replaceFirst("\\.$", "");
    }

    private static String signed(double value) {
        return (value >= 0 ? "+" : "") + number(value);
    }
}



