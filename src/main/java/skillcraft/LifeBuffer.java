package skillcraft;

import net.minecraft.server.level.ServerPlayer;

public final class LifeBuffer {
    private LifeBuffer() {}

    public static float protect(ServerPlayer player, float resultingHealth) {
        if (resultingHealth > 0 || !player.isAlive()) return resultingHealth;
        var skill = Skillcraft.state(player);
        int level = skill.active(Skill.LIFE_BUFFER);
        if (level == 0) return resultingHealth;
        var config = Skillcraft.config();
        float max = player.getMaxHealth();
        if (player.getHealth() * 100.0 < max * config.bufferThresholdPercent()) return resultingHealth;
        long now = player.level().getServer().overworld().getGameTime();
        if (now < skill.lifeBufferReadyAt) return resultingHealth;
        skill.lifeBufferReadyAt = now + (long) config.bufferCooldownSeconds() * 20;
        return (float) Math.min(max, Math.ceil((double) max * level / 100));
    }
}

