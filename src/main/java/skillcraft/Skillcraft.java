package skillcraft;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Skillcraft implements ModInitializer {
    static final Logger LOGGER = LoggerFactory.getLogger("skillcraft");
    private static final Skill[] SKILLS = Skill.values();
    private static SkillConfig config;
    
    static SkillConfig config() {
        return config;
    }

    public static int copyDropLimit() {
        return config.copyDropLimit();
    }

    @Override
    public void onInitialize() {
        config = SkillConfig.load();
        Attributes.ATTACK_DAMAGE.value().setSyncable(true);
        Creation.register();
        SkillCommands.register();
        PayloadTypeRegistry.serverboundPlay().register(SkillPackets.FreeUpgradeConfirmation.TYPE, SkillPackets.FreeUpgradeConfirmation.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.FreeUpgradeConfirmation.TYPE,
            (confirmation, context) -> FreeUpgrades.confirm(context.player(), confirmation.phrase()));
        PayloadTypeRegistry.serverboundPlay().register(SkillPackets.Action.TYPE, SkillPackets.Action.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SkillPackets.Target.TYPE, SkillPackets.Target.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SkillPackets.CopyItem.TYPE, SkillPackets.CopyItem.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SkillPackets.EraseTarget.TYPE, SkillPackets.EraseTarget.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.EraseTarget.TYPE,
            (request, context) -> DustErasure.handle(context.player(), request));
        PayloadTypeRegistry.clientboundPlay().register(SkillPackets.Snapshot.TYPE, SkillPackets.Snapshot.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkillPackets.ImpactRules.TYPE, SkillPackets.ImpactRules.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkillPackets.ToggleFeedback.TYPE, SkillPackets.ToggleFeedback.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.Action.TYPE,
            (action, context) -> handle(context.player(), action));
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.Target.TYPE,
            (target, context) -> setTarget(context.player(), target));
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.CopyItem.TYPE,
            (request, context) -> WorldCopy.droppedItem(context.player(), request));
        PayloadTypeRegistry.serverboundPlay().register(SkillPackets.RayInput.TYPE, SkillPackets.RayInput.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkillPackets.RayBeam.TYPE, SkillPackets.RayBeam.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkillPackets.RayCharge.TYPE, SkillPackets.RayCharge.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.RayInput.TYPE,
            (packet, context) -> HeatRay.input(context.player(), packet.held()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> HeatRay.input(handler.getPlayer(), false));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var player = handler.getPlayer();
            sync(player);
            if (ServerPlayNetworking.canSend(player, SkillPackets.ImpactRules.TYPE)) {
                sender.sendPacket(new SkillPackets.ImpactRules(config.blockRules()));
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                HeatRay.tick(player);
                state(player).multipliedDrops.tick(player);
                if (player.isAlive()) {
                    if (payRefund(player)) sync(player);
                    SkillAttributes.apply(player);
                    updateEffects(player);
                    Immunity.tick(player);
                    Repair.tick(player);
                    tickExperienceGain(player);
                    Creation.restorePreview(player);
                }
            }
        });

        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (!(player instanceof ServerPlayer attacker) || !(level instanceof ServerLevel serverLevel)
                    || hand != InteractionHand.MAIN_HAND || attacker.isSpectator() || !target.isAlive()
                    || target == attacker || state(attacker).active(Skill.INSTANT_KILL) == 0
                    || !attacker.isWithinEntityInteractionRange(target, 0)) return InteractionResult.PASS;

            if (instantKill(attacker, target, serverLevel)) {
                state(attacker).consume(Skill.INSTANT_KILL);
                sync(attacker);
            }
            return InteractionResult.SUCCESS;
        });
    }

    public static boolean instantKill(ServerPlayer attacker, net.minecraft.world.entity.Entity target, ServerLevel level) {
        if (target instanceof LivingEntity living) {
            var source = attacker.damageSources().playerAttack(attacker);
            if (((skillcraft.mixin.TotemInvoker) living).skillcraft$checkTotemDeathProtection(source)) return true;
            living.setLastHurtByPlayer(attacker, 100);
            living.setHealth(0);
            living.die(source);
        } else {
            target.kill(level);
        }
        return !target.isAlive();
    }

    public static int clientExcavation;
    public static boolean clientFluidWalk;

    public static boolean fluidWalk(net.minecraft.world.entity.player.Player player) {
        return player instanceof ServerPlayer server ? state(server).active(Skill.FLUID_WALK) > 0
            : player.isLocalPlayer() && clientFluidWalk;
    }

    public static SkillState state(ServerPlayer player) {
        return ((SkillState.Owner) player).skillcraft$getState();
    }

    private static void handle(ServerPlayer player, SkillPackets.Action action) {
        if (action.operation() == SkillPackets.Action.RESTORE_HEALTH) {
            int balance = Experience.balance(player);
            if (player.isAlive() && !player.isSpectator()
                    && player.getHealth() < player.getMaxHealth()
                    && balance >= config.healPrice()) {
                Experience.setBalance(player, balance - config.healPrice());
                player.setHealth(player.getMaxHealth());
            }
            sync(player);
            return;
        }
        if (action.operation() == SkillPackets.Action.FLIGHT_BOOST) {
            SkillFlight.boost(player);
            return;
        }
        if (action.operation() == SkillPackets.Action.TELEPORT) {
            TeleportSkill.use(player);
            return;
        }
        if (action.operation() == SkillPackets.Action.MINING_MODE) {
            var state = state(player);
            if (player.isAlive() && !player.isSpectator() && state.active(Skill.SMELT_SILK) > 0) {
                state.miningMode = (state.miningMode + 1) % 3;
                player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                    "熔炼/精准：" + switch (state.miningMode) {
                        case 1 -> "熔炼";
                        case 2 -> "精准";
                        default -> "无效果";
                    }));
            }
            return;
        }
        if (action.operation() == 5) {
            sync(player);
            return;
        }
        if ((action.operation() == 6 || action.operation() == 9) && player.isAlive()) {
            Creation.purchase(player, action.operation() == 6 ? Creation.dust : Creation.forgottenDust);
            sync(player);
            return;
        }
        if (!player.isAlive() || action.skill() < 0 || action.skill() >= SKILLS.length) return;
        Skill skill = SKILLS[action.skill()];
        SkillState state = state(player);
        if (action.operation() == 4) {
            state.toggle(skill);
            String feedback = (state.locked(skill) ? "管理员已锁定：" : state.enabled(skill) ? "已启用：" : "已停用：") + skill.title;
            if (ServerPlayNetworking.canSend(player, SkillPackets.ToggleFeedback.TYPE)) {
                ServerPlayNetworking.send(player, new SkillPackets.ToggleFeedback(feedback));
            } else {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(feedback));
            }
        } else {
            int balance = Experience.balance(player);
            int delta = state.change(skill, action.operation(), balance, level -> config.price(skill, level), FreeUpgrades.active(player));
            if (delta != 0) Experience.setBalance(player, balance + delta);
        }
        refreshSkill(player, skill);
        sync(player);
    }

    private static void setTarget(ServerPlayer player, SkillPackets.Target packet) {
        if (!player.isAlive() || packet.skill() < 0 || packet.skill() >= SKILLS.length) return;
        Skill skill = SKILLS[packet.skill()];
        int balance = Experience.balance(player);
        int delta = state(player).changeTo(skill, packet.level(), balance, level -> config.price(skill, level), FreeUpgrades.active(player));
        if (delta != 0) Experience.setBalance(player, balance + delta);
        refreshSkill(player, skill);
        sync(player);
    }

    static boolean payRefund(ServerPlayer player) {
        var state = state(player);
        if (state.pendingRefund == 0) return false;
        int balance = Experience.balance(player);
        int paid = (int) Math.min(state.pendingRefund, Integer.MAX_VALUE - balance);
        if (paid == 0) return false;
        Experience.setBalance(player, balance + paid);
        state.pendingRefund -= paid;
        return true;
    }

    static void refreshSkill(ServerPlayer player, Skill skill) {
        if (skill.binary() || skill == Skill.EXCAVATION) Immunity.tick(player);
        if (skill.effect != null) updateEffects(player);
        if (skill == Skill.CREATION) Creation.refreshFor(player);
        if (skill == Skill.STRENGTH || skill == Skill.HEALTH || skill == Skill.LIFE_MULTIPLIER
                || skill == Skill.ENTITY_REACH || skill == Skill.BLOCK_REACH) SkillAttributes.apply(player);
    }

    public static void sync(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, SkillPackets.Snapshot.TYPE)) return;
        SkillState state = state(player);
        int[] levels = new int[SKILLS.length];
        boolean[] enabled = new boolean[SKILLS.length];
        boolean[] locked = new boolean[SKILLS.length];
        int[] maxima = new int[SKILLS.length];
        int[] configuredMaxima = new int[SKILLS.length];
        int[] multipliers = new int[SKILLS.length];
        long[] nextPrices = new long[SKILLS.length];
        boolean free = FreeUpgrades.active(player);
        for (Skill skill : SKILLS) {
            levels[skill.ordinal()] = state.level(skill);
            enabled[skill.ordinal()] = state.enabled(skill);
            locked[skill.ordinal()] = state.locked(skill);
            maxima[skill.ordinal()] = state.maxLevel(skill);
            configuredMaxima[skill.ordinal()] = config.maxLevel(skill);
            multipliers[skill.ordinal()] = free ? 0 : config.upgradeMultiplier(skill);
            if (!free && levels[skill.ordinal()] < maxima[skill.ordinal()])
                nextPrices[skill.ordinal()] = config.price(skill, levels[skill.ordinal()] + 1);
        }
        ServerPlayNetworking.send(player, new SkillPackets.Snapshot(Experience.balance(player),
            free ? 0 : config.upgradeMultiplier(), levels, enabled, maxima, configuredMaxima, multipliers, locked,
            state.immunityMask(), FreeUpgrades.eligible(player), free,
            state.dustLocks, config.dustPrice(), config.strengthPerLevel(), config.damageGrowth().multiplier(state.active(Skill.DAMAGE)),
            config.projectilePerLevel(), config.healthPerLevel(), config.revivalResistanceLevel(),
            config.revivalResistanceSeconds(), config.healPrice(), config.lifeGrowth().multiplier(state.active(Skill.LIFE_MULTIPLIER)), nextPrices,
            config.experienceGain().points(state.active(Skill.EXPERIENCE_GAIN)), config.damageReductionFactor(), config.timing().factor(),
            (int) SkillTiming.ticks(state, 60), (int) SkillTiming.ticks(state, 1),
            SkillTiming.ticks(state, config.bufferCooldownSeconds()), config.heatRay().hitDamage(state.active(Skill.HEAT_RAY)),
            config.heatRay().capacityTicks(state.active(Skill.HEAT_RAY))));
    }

    private static void updateEffects(ServerPlayer player) {
        for (Skill skill : SKILLS) {
            if (skill.effect != null) refreshEffect(player, skill, skill.effect);
        }
        refreshEffect(player, Skill.RESILIENCE, MobEffects.REGENERATION);
    }

    private static void refreshEffect(ServerPlayer player, Skill skill,
            net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        var state = state(player);
        int level = state.active(skill);
        var current = player.getEffect(effect);
        var applied = state.skillEffects.get(effect);
        if (current != null && applied != null && current == applied.effect()
                && current.getAmplifier() == applied.amplifier() && current.getAmplifier() >= level
                && current.isAmbient() && !current.isVisible() && !current.showIcon() && current.getDuration() <= 60) {
            player.removeEffect(effect);
            state.skillEffects.remove(effect);
            current = null;
        }
        if (level > 0 && (current == null || current.getAmplifier() < level - 1
                || (current.getAmplifier() == level - 1 && !current.isInfiniteDuration() && current.getDuration() <= 10))) {
            if (player.addEffect(new MobEffectInstance(effect, 60, level - 1, true, false, false))) {
                state.skillEffects.put(effect, new SkillState.AppliedEffect(player.getEffect(effect), level - 1));
            }
        }
    }

    public static boolean revive(ServerPlayer player) {
        SkillState state = state(player);
        if (state.active(Skill.REVIVAL) == 0) return false;
        state.consume(Skill.REVIVAL);
        player.setHealth(player.getMaxHealth());
        if (config.revivalResistanceLevel() > 0 && config.revivalResistanceSeconds() > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,
                config.revivalResistanceSeconds() * 20, config.revivalResistanceLevel() - 1));
        }
        player.level().broadcastEntityEvent(player, EntityEvent.PROTECTED_FROM_DEATH);
        sync(player);
        return true;
    }

    static void tickExperienceGain(ServerPlayer player) {
        var state = state(player);
        int level = state.active(Skill.EXPERIENCE_GAIN);
        if (level == 0 || player.isSpectator()) return;
        if (++state.experienceGainTicks < SkillTiming.ticks(state, 60)) return;
        state.experienceGainTicks = 0;
        int points = Math.min(config.experienceGain().points(level), Integer.MAX_VALUE - Experience.balance(player));
        if (points > 0) {
            player.giveExperiencePoints(points);
            sync(player);
        }
    }

    public static float projectileDamage(float damage, net.minecraft.world.damagesource.DamageSource source) {
        if (damage > 0 && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && source.getEntity() instanceof ServerPlayer owner) {
            return addProjectilePower(damage, state(owner));
        }
        return damage;
    }

    static float addProjectilePower(float damage, SkillState state) {
        return (float) Math.min(Float.MAX_VALUE, damage + config.projectilePerLevel() * state.active(Skill.PROJECTILE_POWER));
    }

    public static int combineEnchantment(int skillLevel, int itemLevel) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max((long) skillLevel * itemLevel, (long) skillLevel + itemLevel));
    }

    public static float reduceDamage(ServerPlayer player, float amount) {
        int level = state(player).active(Skill.DAMAGE_REDUCTION);
        if (level == 0 || !(amount > 0)) return amount;
        float reduced = (float) (amount * Math.pow(config.damageReductionFactor(), level));
        return reduced < 1 ? 0 : reduced;
    }

    public static float applyDamageMultiplier(float damage, double multiplier) {
        if (!(damage > 0)) return damage;
        return (float) Math.min(Float.MAX_VALUE, damage * multiplier);
    }

    public static float scaleDamage(float damage, net.minecraft.world.damagesource.DamageSource source) {
        if (damage > 0 && !(source instanceof HeatRay.Damage) && source.getEntity() instanceof ServerPlayer attacker) {
            return applyDamageMultiplier(damage, config.damageGrowth().multiplier(state(attacker).active(Skill.DAMAGE)));
        }
        return damage;
    }
}

















