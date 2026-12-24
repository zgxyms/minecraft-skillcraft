package skillcraft;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

public enum Skill {
    STRENGTH(1000, null, "力量"),
    JUMP(30, MobEffects.JUMP_BOOST, "跳跃提升"),
    SPEED(30, MobEffects.SPEED, "速度"),
    HEALTH(1000, null, "生命健康"),
    LOOTING(1000, null, "抢夺"),
    HASTE(10, MobEffects.HASTE, "匆忙"),
    INSTANT_KILL(1000, null, "秒杀"),
    EXPERIENCE(30, null, "经验倍率"),
    RESILIENCE(5, MobEffects.RESISTANCE, "坚韧"),
    FORTUNE(1000, null, "时运"),
    DAMAGE(30, null, "伤害倍率"),
    REVIVAL(1000, null, "复活"),
    EXCAVATION(6, null, "挖掘"),
    CREATION(30, null, "无中生有"),
    REPAIR(100, null, "修复"),
    IMMUNITY(27, null, "免疫"),
    PROJECTILE_POWER(1000, null, "投射强击"),
    FLIGHT(20, null, "飞翔"),
    LIFE_BUFFER(100, null, "生命缓冲"),
    LIFE_MULTIPLIER(30, null, "生命倍率"),
    TELEPORT(10, null, "瞬移"),
    SMELT_SILK(1, null, "熔炼/精准"),
    EXPERIENCE_GAIN(1000, null, "经验增加"),
    DAMAGE_REDUCTION(100, null, "伤害减免"),
    COOLDOWN_REDUCTION(50, null, "冷却变短"),
    DROP_MULTIPLIER(10, null, "掉落倍率"),
    HEAT_RAY(1000, null, "热射线");

    boolean enabledByDefault() {
        return switch (this) {
            case INSTANT_KILL, EXPERIENCE, CREATION, DROP_MULTIPLIER -> false;
            default -> true;
        };
    }

    public final int max;
    public final Holder<MobEffect> effect;
    public final String title;

    Skill(int max, Holder<MobEffect> effect, String title) {
        this.max = max;
        this.effect = effect;
        this.title = title;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}








