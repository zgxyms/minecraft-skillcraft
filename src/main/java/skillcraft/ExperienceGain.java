package skillcraft;

import java.math.BigDecimal;
import java.math.RoundingMode;

record ExperienceGain(int mode, BigDecimal first, BigDecimal fixedIncrease,
                      BigDecimal levelFactor, UpgradePrice exponential) {
    ExperienceGain(int mode, BigDecimal first, BigDecimal fixedIncrease, BigDecimal levelFactor,
                   BigDecimal growthFactor) {
        this(mode, first, fixedIncrease, levelFactor, new UpgradePrice(3, first, BigDecimal.ZERO, growthFactor));
    }

    int points(int level) {
        if (level <= 0) return 0;
        if (mode == 3) return (int) Math.min(Integer.MAX_VALUE, exponential.cost(level, 1));

        BigDecimal amount = mode == 1
            ? fixedIncrease.multiply(BigDecimal.valueOf(level - 1L))
            : levelFactor.multiply(BigDecimal.valueOf((long) level * (level + 1L) / 2 - 1));
        return first.add(amount).min(BigDecimal.valueOf(Integer.MAX_VALUE))
            .setScale(0, RoundingMode.CEILING).intValueExact();
    }
}
