package skillcraft;

record MultiplierGrowth(int mode, double increase, double levelFactor, double base) {
    double multiplier(int level) {
        if (level <= 0) return 1;
        return switch (mode) {
            case 2 -> 1 + levelFactor * level * (level + 1.0) / 2;
            case 3 -> Math.min(Double.MAX_VALUE, Math.pow(base, level));
            default -> 1 + increase * level;
        };
    }
}
