package skillcraft;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

public enum Skill {
    STRENGTH(256, MobEffects.STRENGTH, "力量"),
    JUMP(10, MobEffects.JUMP_BOOST, "跳跃提升"),
    SPEED(10, MobEffects.SPEED, "速度"),
    BREATHING(256, MobEffects.WATER_BREATHING, "水下呼吸"),
    REGENERATION(256, MobEffects.REGENERATION, "生命恢复"),
    HEALTH(256, MobEffects.HEALTH_BOOST, "最大生命值"),
    DOLPHIN(1, MobEffects.DOLPHINS_GRACE, "海豚恩惠"),
    NIGHT_VISION(1, MobEffects.NIGHT_VISION, "夜视"),
    MINING(1, null, "挖掘正常化"),
    LOOTING(256, null, "抢夺"),
    HASTE(10, MobEffects.HASTE, "匆忙"),
    FALL(1, null, "掉落免疫"),
    INSTANT_KILL(1000, null, "秒杀"),
    EXPERIENCE(20, null, "经验倍率"),
    RESISTANCE(256, MobEffects.RESISTANCE, "抗性提升"),
    FIRE(256, MobEffects.FIRE_RESISTANCE, "抗火"),
    FORTUNE(256, null, "时运"),
    DAMAGE(30, null, "伤害倍率"),
    REVIVAL(1000, null, "复活"),
    EXCAVATION(6, null, "挖掘"),
    CREATION(30, null, "无中生有"),
    REPAIR(100, null, "修复");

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


