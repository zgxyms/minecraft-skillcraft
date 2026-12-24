package skillcraft;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

public enum Skill {
    STRENGTH(10000, null, "力量"),
    JUMP(30, MobEffects.JUMP_BOOST, "跳跃提升"),
    SPEED(30, MobEffects.SPEED, "速度"),
    REGENERATION(256, MobEffects.REGENERATION, "生命恢复"),
    HEALTH(10000, null, "生命健康"),
    LOOTING(256, null, "抢夺"),
    HASTE(10, MobEffects.HASTE, "匆忙"),
    INSTANT_KILL(1000, null, "秒杀"),
    EXPERIENCE(30, null, "经验倍率"),
    RESISTANCE(256, MobEffects.RESISTANCE, "抗性提升"),
    FIRE(256, MobEffects.FIRE_RESISTANCE, "抗火"),
    FORTUNE(256, null, "时运"),
    DAMAGE(30, null, "伤害倍率"),
    REVIVAL(1000, null, "复活"),
    EXCAVATION(6, null, "挖掘"),
    CREATION(30, null, "无中生有"),
    REPAIR(100, null, "修复"),
    IMMUNITY(23, null, "免疫"),
    PROJECTILE_POWER(256, null, "投射强击"),
    FLIGHT(20, null, "飞翔"),
    LIFE_BUFFER(100, null, "生命缓冲");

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







