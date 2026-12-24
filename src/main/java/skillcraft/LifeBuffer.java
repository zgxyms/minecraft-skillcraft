package skillcraft;

import net.minecraft.server.level.ServerPlayer;

public final class LifeBuffer {
    private LifeBuffer() {}

    public static boolean immune(ServerPlayer player) {
        return now(player) < Skillcraft.state(player).lifeBufferImmuneUntil;
    }

    private static long now(ServerPlayer player) {
        return player.level().getServer().overworld().getGameTime();
    }

    public static float protect(ServerPlayer player, float resultingHealth) {
        if (resultingHealth > 0 || !player.isAlive()) return resultingHealth;
        var skill = Skillcraft.state(player);
        int level = skill.active(Skill.LIFE_BUFFER);
        if (level == 0) return resultingHealth;
        float max = player.getMaxHealth();
        long now = now(player);
        if (now < skill.lifeBufferReadyAt) return resultingHealth;
        skill.lifeBufferReadyAt = now + SkillTiming.ticks(skill, Skillcraft.config().bufferCooldownSeconds());
        skill.lifeBufferImmuneUntil = now + level * 20L;
        return (float) Math.min(max, Math.ceil((double) max * level / 100));
    }
}

