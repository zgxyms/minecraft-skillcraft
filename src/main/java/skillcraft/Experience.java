package skillcraft;

import net.minecraft.server.level.ServerPlayer;

public final class Experience {
    private Experience() {}

    private static long atLevel(long level) {
        if (level > 1_000_000_000) return Long.MAX_VALUE;
        if (level <= 16) return level * (level + 6);
        if (level <= 31) return (5 * level * level - 81 * level + 720) / 2;
        return (9 * level * level - 325 * level + 4440) / 2;
    }

    public static int balance(ServerPlayer player) {
        long base = atLevel(player.experienceLevel);
        if (base >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        int progress = Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
        return (int) Math.min(Integer.MAX_VALUE, base + progress);
    }

    public static void setBalance(ServerPlayer player, int points) {
        int low = 0;
        int high = 65536;
        while (low + 1 < high) {
            int middle = (low + high) / 2;
            if (atLevel(middle) <= points) low = middle;
            else high = middle;
        }
        player.setExperienceLevels(low);
        player.setExperiencePoints((int) (points - atLevel(low)));
        player.totalExperience = points;
    }
}
