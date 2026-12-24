package skillcraft;

final class SkillDescriptions {
    private SkillDescriptions() {}

    static String skill(Skill skill, int active, int selected, SkillPackets.Snapshot data) {
        return switch (skill) {
            case STRENGTH -> "每级固定增加 " + data.strengthPerLevel() + " 点近战攻击伤害。当前加成：+" + (data.strengthPerLevel() * active) + "。";
            case HEALTH -> "每级固定增加 " + data.healthPerLevel() + " 点生命上限。当前加成：+" + (data.healthPerLevel() * active) + "。";
            case PROJECTILE_POWER -> "每级给玩家发射的伤害型发射物增加 " + data.projectilePerLevel() + " 点减免前伤害。当前加成：+" + (data.projectilePerLevel() * active) + "。";
            case DAMAGE_REDUCTION -> "护甲和抗性结算后，将伤害乘以 "
                + AttributeDetails.number(data.damageReductionFactor()) + " 的生效等级次方。当前倍率约为 "
                + AttributeDetails.number(Math.pow(data.damageReductionFactor(), active))
                + "。技能生效时，低于 1 点的伤害免疫。";
            case DAMAGE -> "在护甲、抗性和吸收结算前，将伤害乘以当前倍率。当前：×" + AttributeDetails.number(data.damageMultiplier()) + "。";
            case EXPERIENCE_GAIN -> "每在线生效 " + seconds(data.experienceGainInterval()) + " 秒获得 " + data.experienceGainPoints() + " 点基础经验，享受经验倍率。";
            case EXPERIENCE -> "获得的经验点乘以 2 的生效等级次方。当前：×" + (1L << active) + "。";
            case JUMP -> effect("对应等级的跳跃提升，提高跳跃高度。", active);
            case SPEED -> effect("对应等级的速度，提高移动速度。", active);
            case HASTE -> effect("对应等级的匆忙，提高挖掘和攻击速度。", active);
            case RESILIENCE -> effect("同时获得对应等级的生命恢复和抗性提升。", active);
            case LOOTING -> "击杀时计入抢夺等级，空手也生效。附魔结算取技能与装备等级的乘积和加和中较大的一个。当前技能加成：" + active + " 级。";
            case FORTUNE -> "挖掘时计入时运等级，空手也可参与结算。附魔结算取乘积与加和中的较大值，仍须满足原版掉落条件。当前技能加成：" + active + " 级。";
            case INSTANT_KILL -> "主手攻击或自己的发射物命中时尝试秒杀目标，包括创造模式玩家。成功触发消耗 1 级；跳过生命缓冲，目标仍可用复活保命。当前剩余：" + active + " 次。";
            case REVIVAL -> "致命伤害时消耗 1 级，恢复满血"
                + (data.revivalResistanceLevel() > 0 && data.revivalResistanceSeconds() > 0
                    ? "并获得 " + data.revivalResistanceSeconds() + " 秒 " + data.revivalResistanceLevel() + " 级抗性提升" : "")
                + "。当前剩余：" + active + " 次。";
            case LIFE_BUFFER -> "普通致命伤害优先判定生命缓冲。触发时恢复最大生命值的 "
                + active + "% 并免疫伤害 " + active + " 秒。当前冷却 " + seconds(data.lifeBufferCooldown()) + " 秒。";
            case COOLDOWN_REDUCTION -> "每级将技能冷却和触发间隔乘以 "
                + AttributeDetails.number(data.cooldownFactor()) + "。当前经验间隔 " + seconds(data.experienceGainInterval())
                + " 秒、修复间隔 " + seconds(data.repairInterval()) + " 秒、生命缓冲冷却 "
                + seconds(data.lifeBufferCooldown()) + " 秒。";
            case FLIGHT -> "在空中按住 Shift 滑翔，松开即结束。可用烟花或主手空手右键助推。当前速度倍率："
                + (active == 0 ? "未生效" : "×" + active) + "。";
            case EXCAVATION -> "空手或持物可获得对应工具能力。1–5 级为木、石、铁、钻石、下界合金；6 级瞬间挖掘并可取得基岩。当前生效：" + active + " 级。";
            case REPAIR -> "每 " + seconds(data.repairInterval()) + " 秒修复双手中耐久物品，恢复其最大耐久的生效等级百分比，向上取整。当前最多修复：" + Math.min(100, active) + "%。";
            case LIFE_MULTIPLIER -> "将最大生命值乘以当前倍率。当前：×" + AttributeDetails.number(data.lifeMultiplier()) + "。";
            case TELEPORT -> "按快捷键朝准星指向的位置瞬移，无冷却，成功后获得 1 秒缓降。当前最大距离："
                + TeleportSkill.range(active) + " 格。";
            case NORMAL_MINING -> "取消水下和悬空的挖掘惩罚，完全免疫挖掘疲劳。";
            case DISGUISE -> "生物视你为同类。受到你的攻击时，按原版规则反击。";
            case FLUID_WALK -> "在流体表面行走，按 Shift 可沉入流体。";
            case ENTITY_REACH -> "增加实体触摸、交互和攻击距离。";
            case BLOCK_REACH -> "增加方块交互距离。";
            case DISARM -> "你击杀的生物必定掉落正在装备的物品，保留原有数据。";
            case SAVAGE_IMPACT -> "移动速度达到方块对应的门槛时，将其撞碎并按精准采集掉落。";
            case SMELT_SILK -> "用快捷键在无效果、自动熔炼和精准采集之间切换。";
            case DROP_MULTIPLIER -> "主动丢弃物品时，掉落数量乘以 2 的生效等级次方，按物品堆叠上限拆分。当前：×2^" + active + "。";
            case HEAT_RAY -> "按住绑定键发射热射线。每刻尝试伤害沿途实体，穿过流体，并持续挖掘命中的方块。"
                + "当前每刻基础伤害 " + AttributeDetails.number(data.heatRayDamage())
                + " 点，先加投射强击，再乘伤害倍率，实体和方块均生效。连续发射额度 " + seconds(data.heatRayCapacity()) + " 秒。默认每级增加 5 点每刻基础伤害。"
                + "停止发射后恢复额度，恢复速度受冷却变短影响。松开按键、移开准星或耗尽额度时，方块挖掘进度清零。";
            case CREATION -> "用浮世之尘合成或 Shift＋右键复制。以单件物品为基数并保留数据。当前产出：×" + (1L << (active + 1)) + "。";
            default -> immunity(Immunity.valueOf(skill.name().substring("IMMUNITY_".length())));
        };
    }

    private static String seconds(long ticks) {
        return AttributeDetails.number(ticks / 20.0);
    }

    private static String effect(String description, int active) {
        return description + "当前效果等级：" + (active == 0 ? "未生效" : active) + "。";
    }

    static String immunity(Immunity option) {
        return switch (option) {
            case SLOWNESS -> "免疫缓慢状态，避免移动速度降低。";
            case MINING_FATIGUE -> "免疫挖掘疲劳，避免挖掘与攻击速度降低。";
            case INSTANT_DAMAGE -> "挡住瞬间伤害状态造成的扣血。";
            case NAUSEA -> "免疫反胃状态，避免画面扭曲。";
            case BLINDNESS -> "免疫失明状态，避免视野缩短及其移动限制。";
            case HUNGER -> "免疫饥饿状态，避免该状态额外消耗饱食度。";
            case WEAKNESS -> "免疫虚弱状态，避免攻击伤害降低。";
            case POISON -> "免疫中毒状态，避免中毒持续扣血。";
            case WITHER -> "免疫凋零状态，避免凋零持续扣血。";
            case LEVITATION -> "免疫飘浮状态，避免被效果强制升空。";
            case UNLUCK -> "免疫霉运状态，避免幸运属性降低。";
            case DARKNESS -> "免疫黑暗状态，避免周期性视野变暗。";
            case WIND_CHARGED -> "免疫蓄风状态，死亡时不会因该状态产生风爆。";
            case WEAVING -> "免疫盘丝状态。在蛛网中可正常横移和跳跃；自然下落仍减速，按住 Shift 可正常下落。";
            case OOZING -> "免疫渗浆状态，死亡时不会因该状态生成史莱姆。";
            case INFESTED -> "免疫虫蚀状态，受伤时不会因该状态生成蠹虫。";
            case WATER_MINING -> "取消水下挖掘的额外减速。";
            case AIR_MINING -> "取消悬空时的挖掘减速。";
            case FALL -> "免除掉落伤害。";
            case BREATHING -> "氧气槽始终保持满值。";
            case NIGHT_VISION -> "持续获得夜视。";
            case LAVA_VISION -> "浸入岩浆时拉远岩浆雾距，更容易看清周围方块和实体。";
            case FLUID_FREEDOM -> "主动横移时减轻流体阻力，保留上浮和下沉控制。";
            case FIRE -> "免疫火焰类伤害并自动熄灭身上的火。";
            case KNOCKBACK -> "免除普通击退，攻击伤害照常结算。";
            case EXPLOSION_KNOCKBACK -> "免除爆炸推飞，爆炸伤害照常结算。";
            case FREEZING -> "免疫冻结伤害，并清除累积的冻结状态。";
        };
    }
}


