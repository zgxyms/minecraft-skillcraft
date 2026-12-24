package skillcraft;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

public enum Immunity {
    SLOWNESS("缓慢", MobEffects.SLOWNESS),
    MINING_FATIGUE("挖掘疲劳", MobEffects.MINING_FATIGUE),
    INSTANT_DAMAGE("瞬间伤害", MobEffects.INSTANT_DAMAGE),
    NAUSEA("反胃", MobEffects.NAUSEA),
    BLINDNESS("失明", MobEffects.BLINDNESS),
    HUNGER("饥饿", MobEffects.HUNGER),
    WEAKNESS("虚弱", MobEffects.WEAKNESS),
    POISON("中毒", MobEffects.POISON),
    WITHER("凋零", MobEffects.WITHER),
    LEVITATION("飘浮", MobEffects.LEVITATION),
    UNLUCK("霉运", MobEffects.UNLUCK),
    DARKNESS("黑暗", MobEffects.DARKNESS),
    WIND_CHARGED("蓄风", MobEffects.WIND_CHARGED),
    WEAVING("盘丝", MobEffects.WEAVING),
    OOZING("渗浆", MobEffects.OOZING),
    INFESTED("虫蚀", MobEffects.INFESTED),
    WATER_MINING("水下挖掘惩罚", null),
    AIR_MINING("悬空挖掘惩罚", null),
    FALL("掉落伤害", null),
    BREATHING("水下呼吸", null),
    NIGHT_VISION("夜视", null),
    LAVA_VISION("岩浆夜视", null),
    FLUID_FREEDOM("流体无碍", null),
    FIRE("抗火", null),
    KNOCKBACK("击退", null),
    EXPLOSION_KNOCKBACK("爆炸击退", null),
    FREEZING("冻伤", null);

    public static final Immunity[] OPTIONS = values();
    public static int clientMask;
    public final String title;
    public final Holder<MobEffect> effect;

    Immunity(String title, Holder<MobEffect> effect) {
        this.title = title;
        this.effect = effect;
    }

    public Skill skill() {
        return switch (this) {
            case MINING_FATIGUE, WATER_MINING, AIR_MINING -> Skill.NORMAL_MINING;
            default -> Skill.valueOf("IMMUNITY_" + name());
        };
    }

    public int bit() {
        return 1 << ordinal();
    }

    public boolean protects(Player player) {
        return player instanceof ServerPlayer server ? Skillcraft.state(server).immune(this)
            : player.level().isClientSide() && (clientMask & bit()) != 0;
    }

    public static boolean blocks(ServerPlayer player, Holder<MobEffect> effect) {
        for (Immunity option : OPTIONS) {
            if (option.effect != null && option.effect.equals(effect) && option.protects(player)) return true;
        }
        return false;
    }

    public static void tick(ServerPlayer player) {
        SkillAttributes.applyImmunities(player);
        if (FIRE.protects(player)) player.clearFire();
        if (FREEZING.protects(player)) player.clearFreeze();
        for (Immunity option : OPTIONS) {
            if (option.effect != null && player.hasEffect(option.effect) && option.protects(player)) {
                player.removeEffect(option.effect);
            }
        }
        if (BREATHING.protects(player)) player.setAirSupply(player.getMaxAirSupply());
        var state = Skillcraft.state(player);
        MobEffectInstance vision = player.getEffect(MobEffects.NIGHT_VISION);
        if (!NIGHT_VISION.protects(player)) {
            if (vision != null && vision == state.immunityVision && vision.isAmbient()
                    && !vision.isVisible() && !vision.showIcon() && vision.getAmplifier() == 0
                    && !vision.isInfiniteDuration() && vision.getDuration() <= 240) {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }
            state.immunityVision = null;
            return;
        }
        if (vision == null || (vision == state.immunityVision && vision.getAmplifier() == 0
                && !vision.isInfiniteDuration() && vision.getDuration() <= 215)) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, true, false, false));
            state.immunityVision = player.getEffect(MobEffects.NIGHT_VISION);
        }
    }
}



