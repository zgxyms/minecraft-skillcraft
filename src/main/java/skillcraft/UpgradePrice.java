package skillcraft;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;

final class UpgradePrice {
    private static final BigDecimal LIMIT = BigDecimal.valueOf(Integer.MAX_VALUE + 1L);
    private final int mode;
    private final BigDecimal first;
    private final BigDecimal step;
    private final BigDecimal factor;
    private final ArrayList<BigDecimal> exponential = new ArrayList<>();

    UpgradePrice(int mode, BigDecimal first, BigDecimal step, BigDecimal factor) {
        this.mode = mode;
        this.first = first;
        this.step = step;
        this.factor = factor;
        exponential.add(first.setScale(3, RoundingMode.DOWN));
    }

    long cost(int level, int multiplier) {
        if (multiplier == 0) return 0;
        BigDecimal base = switch (mode) {
            case 1 -> first;
            case 3 -> exponential(level);
            default -> first.add(step.multiply(BigDecimal.valueOf(level - 1L)));
        };
        return base.multiply(BigDecimal.valueOf(multiplier)).min(LIMIT)
            .setScale(0, RoundingMode.CEILING).longValueExact();
    }

    private BigDecimal exponential(int level) {
        while (exponential.size() < level) {
            BigDecimal last = exponential.getLast();
            if (last.compareTo(LIMIT) >= 0) return LIMIT;
            exponential.add(last.multiply(factor).setScale(3, RoundingMode.DOWN));
        }
        return exponential.get(level - 1);
    }
}
