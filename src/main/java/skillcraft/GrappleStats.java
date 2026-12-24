package skillcraft;

public record GrappleStats(int range, int launchSpeed, int pullSpeed) {
    public static GrappleStats forLevel(int level) {
        return switch (level) {
            case 0 -> new GrappleStats(0, 0, 0);
            case 1 -> new GrappleStats(16, 12, 6);
            case 2 -> new GrappleStats(32, 24, 12);
            case 3 -> new GrappleStats(64, 48, 24);
            default -> {
                int range = 96 + (level - 4) * 32;
                yield new GrappleStats(range, range * 20, 48 + (level - 4) * 24);
            }
        };
    }
}
