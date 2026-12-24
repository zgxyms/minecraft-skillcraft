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
    DAMAGE(1000, null, "伤害倍率"),
    REVIVAL(1000, null, "复活"),
    EXCAVATION(6, null, "挖掘"),
    CREATION(30, null, "无中生有"),
    REPAIR(100, null, "修复"),
    PROJECTILE_POWER(1000, null, "投射强击"),
    FLIGHT(20, null, "飞翔"),
    LIFE_BUFFER(100, null, "生命缓冲"),
    LIFE_MULTIPLIER(1000, null, "生命倍率"),
    TELEPORT(10, null, "瞬移"),
    SMELT_SILK(1, null, "熔炼/精准"),
    EXPERIENCE_GAIN(1000, null, "经验增加"),
    DAMAGE_REDUCTION(100, null, "伤害减免"),
    COOLDOWN_REDUCTION(50, null, "冷却变短"),
    DROP_MULTIPLIER(10, null, "掉落倍率"),
    HEAT_RAY(1000, null, "热射线"),
    IMMUNITY_SLOWNESS(1, null, "免疫缓慢"),
    IMMUNITY_INSTANT_DAMAGE(1, null, "免疫瞬间伤害"),
    IMMUNITY_NAUSEA(1, null, "免疫反胃"),
    IMMUNITY_BLINDNESS(1, null, "免疫失明"),
    IMMUNITY_HUNGER(1, null, "免疫饥饿"),
    IMMUNITY_WEAKNESS(1, null, "免疫虚弱"),
    IMMUNITY_POISON(1, null, "免疫中毒"),
    IMMUNITY_WITHER(1, null, "免疫凋零"),
    IMMUNITY_LEVITATION(1, null, "免疫飘浮"),
    IMMUNITY_UNLUCK(1, null, "免疫霉运"),
    IMMUNITY_DARKNESS(1, null, "免疫黑暗"),
    IMMUNITY_WIND_CHARGED(1, null, "免疫蓄风"),
    IMMUNITY_WEAVING(1, null, "免疫盘丝"),
    IMMUNITY_OOZING(1, null, "免疫渗浆"),
    IMMUNITY_INFESTED(1, null, "免疫虫蚀"),
    IMMUNITY_FALL(1, null, "免疫掉落伤害"),
    IMMUNITY_BREATHING(1, null, "水下呼吸"),
    IMMUNITY_NIGHT_VISION(1, null, "夜视"),
    IMMUNITY_LAVA_VISION(1, null, "岩浆夜视"),
    IMMUNITY_FLUID_FREEDOM(1, null, "流体无碍"),
    IMMUNITY_FIRE(1, null, "免疫火焰"),
    IMMUNITY_KNOCKBACK(1, null, "免疫击退"),
    IMMUNITY_EXPLOSION_KNOCKBACK(1, null, "免疫爆炸击退"),
    IMMUNITY_FREEZING(1, null, "免疫冻伤"),
    DISGUISE(1, null, "伪装"),
    FLUID_WALK(1, null, "流体行走"),
    ENTITY_REACH(100, null, "远近手α"),
    BLOCK_REACH(100, null, "远近手β"),
    DISARM(1, null, "强制缴械"),
    SAVAGE_IMPACT(1, null, "野蛮冲击");

    public boolean binary() {
        return max == 1;
    }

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
        return switch (this) {
            case IMMUNITY_BREATHING -> "water_breathing";
            case IMMUNITY_NIGHT_VISION -> "night_vision";
            case IMMUNITY_LAVA_VISION -> "lava_vision";
            case IMMUNITY_FLUID_FREEDOM -> "fluid_freedom";
            default -> legacyId();
        };
    }

    public String legacyId() {
        return name().toLowerCase(Locale.ROOT);
    }
}








