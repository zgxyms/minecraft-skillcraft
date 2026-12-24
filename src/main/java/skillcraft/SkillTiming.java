package skillcraft;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

final class SkillTiming {
    private static final BigDecimal MINIMUM_SECONDS = new BigDecimal("0.100");
    private final BigDecimal factor;
    private final Map<Long, ArrayList<BigDecimal>> intervals = new HashMap<>();

    SkillTiming(BigDecimal factor) {
        this.factor = factor;
    }

    double factor() {
        return factor.doubleValue();
    }

    long ticks(int seconds, int level) {
        return scaleTicks((long) seconds * 20, level);
    }

    long scaleTicks(long ticks, int level) {
        if (ticks == 0 || level == 0 || factor.compareTo(BigDecimal.ONE) == 0) return ticks;
        var series = intervals.computeIfAbsent(ticks, initial -> new ArrayList<>(java.util.List.of(BigDecimal.valueOf(initial).divide(BigDecimal.valueOf(20)))));
        while (series.size() <= level) {
            BigDecimal last = series.getLast();
            if (last.compareTo(MINIMUM_SECONDS) <= 0) return 2;
            BigDecimal next = last.multiply(factor).setScale(3, RoundingMode.DOWN);
            if (next.compareTo(last) == 0) return Math.max(2, last.multiply(BigDecimal.valueOf(20)).longValue());
            series.add(next);
        }
        return Math.max(2, series.get(level).multiply(BigDecimal.valueOf(20)).longValue());
    }

    static long ticks(SkillState state, int seconds) {
        return Skillcraft.config().timing().ticks(seconds, state.active(Skill.COOLDOWN_REDUCTION));
    }
}
