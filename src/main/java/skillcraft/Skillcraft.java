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
        FreeUpgrades.register();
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
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.Action.TYPE,
            (action, context) -> handle(context.player(), action));
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.Target.TYPE,
            (target, context) -> setTarget(context.player(), target));
        ServerPlayNetworking.registerGlobalReceiver(SkillPackets.CopyItem.TYPE,
            (request, context) -> WorldCopy.droppedItem(context.player(), request));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            boolean repairTick = server.getTickCount() % 20 == 0;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.isAlive()) {
                    SkillAttributes.apply(player);
                    updateEffects(player);
                    Immunity.tick(player);
                    if (repairTick) Repair.tick(player);
                    Creation.restorePreview(player);
                }
            }
        });

        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (!(player instanceof ServerPlayer attacker) || !(level instanceof ServerLevel serverLevel)
                    || hand != InteractionHand.MAIN_HAND || attacker.isSpectator() || !target.isAlive()
                    || target == attacker || state(attacker).active(Skill.INSTANT_KILL) == 0
                    || !attacker.isWithinEntityInteractionRange(target, 0)) return InteractionResult.PASS;

            if (target instanceof LivingEntity living) {
                if (living instanceof ServerPlayer victim && revive(victim)) {
                    state(attacker).consume(Skill.INSTANT_KILL);
                    sync(attacker);
                    return InteractionResult.SUCCESS;
                }
                living.setLastHurtByPlayer(attacker, 100);
                living.setHealth(0);
                living.die(attacker.damageSources().playerAttack(attacker));
            } else {
                target.kill(serverLevel);
            }
            if (!target.isAlive()) {
                state(attacker).consume(Skill.INSTANT_KILL);
                sync(attacker);
            }
            return InteractionResult.SUCCESS;
        });
    }

    public static int clientExcavation;

    public static SkillState state(ServerPlayer player) {
        return ((SkillState.Owner) player).skillcraft$getState();
    }

    private static void handle(ServerPlayer player, SkillPackets.Action action) {
        if (action.operation() == 5) {
            sync(player);
            return;
        }
        if ((action.operation() == 6 || action.operation() == 9) && player.isAlive()) {
            Creation.purchase(player, action.operation() == 6 ? Creation.dust : Creation.forgottenDust);
            sync(player);
            return;
        }
        if (action.operation() == 7 || action.operation() == 8) {
            if (player.isAlive() && action.skill() >= 0 && action.skill() < Immunity.OPTIONS.length) {
                state(player).selectImmunity(Immunity.OPTIONS[action.skill()], action.operation() == 7);
                Immunity.tick(player);
                sync(player);
            }
            return;
        }
        if (!player.isAlive() || action.skill() < 0 || action.skill() >= SKILLS.length) return;
        Skill skill = SKILLS[action.skill()];
        SkillState state = state(player);
        if (action.operation() == 4) {
            state.toggle(skill);
        } else {
            int balance = Experience.balance(player);
            int delta = state.change(skill, action.operation(), balance, config.upgradeMultiplier(), FreeUpgrades.active(player));
            if (delta != 0) Experience.setBalance(player, balance + delta);
        }
        refreshSkill(player, skill);
        sync(player);
    }

    private static void setTarget(ServerPlayer player, SkillPackets.Target packet) {
        if (!player.isAlive() || packet.skill() < 0 || packet.skill() >= SKILLS.length) return;
        Skill skill = SKILLS[packet.skill()];
        int balance = Experience.balance(player);
        int delta = state(player).changeTo(skill, packet.level(), balance, config.upgradeMultiplier(), FreeUpgrades.active(player));
        if (delta != 0) Experience.setBalance(player, balance + delta);
        refreshSkill(player, skill);
        sync(player);
    }

    private static void refreshSkill(ServerPlayer player, Skill skill) {
        if (skill == Skill.IMMUNITY) Immunity.tick(player);
        if (skill == Skill.STRENGTH || skill == Skill.HEALTH) SkillAttributes.apply(player);
    }

    public static void sync(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, SkillPackets.Snapshot.TYPE)) return;
        SkillState state = state(player);
        int[] levels = new int[SKILLS.length];
        boolean[] enabled = new boolean[SKILLS.length];
        for (Skill skill : SKILLS) {
            levels[skill.ordinal()] = state.level(skill);
            enabled[skill.ordinal()] = state.enabled(skill);
        }
        boolean free = FreeUpgrades.active(player);
        ServerPlayNetworking.send(player, new SkillPackets.Snapshot(Experience.balance(player),
            free ? 0 : config.upgradeMultiplier(), levels, enabled, state.immunityMask(), FreeUpgrades.eligible(player), free));
    }

    private static void updateEffects(ServerPlayer player) {
        SkillState state = state(player);
        for (Skill skill : SKILLS) {
            if (skill.effect == null) continue;
            int level = state.active(skill);
            if (level == 0) continue;
            var current = player.getEffect(skill.effect);
            int duration = 60;
            int refresh = 10;
            if (current == null || current.getAmplifier() < level - 1
                    || (current.getAmplifier() == level - 1 && !current.isInfiniteDuration()
                        && current.getDuration() <= refresh)) {
                player.addEffect(new MobEffectInstance(skill.effect, duration, level - 1, true, false, false));
            }
        }
    }

    public static boolean revive(ServerPlayer player) {
        SkillState state = state(player);
        if (state.active(Skill.REVIVAL) == 0) return false;
        state.consume(Skill.REVIVAL);
        player.setHealth(player.getMaxHealth());
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 3600, 0));
        player.level().broadcastEntityEvent(player, EntityEvent.PROTECTED_FROM_DEATH);
        sync(player);
        return true;
    }

    public static float projectileDamage(float damage, net.minecraft.world.damagesource.DamageSource source) {
        if (damage > 0 && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && source.getEntity() instanceof ServerPlayer owner) {
            return damage + 3f * state(owner).active(Skill.PROJECTILE_POWER);
        }
        return damage;
    }

    public static int combineEnchantment(int skillLevel, int itemLevel) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max((long) skillLevel * itemLevel, (long) skillLevel + itemLevel));
    }

    public static float scaleDamage(float damage, net.minecraft.world.damagesource.DamageSource source) {
        if (damage > 0 && source.getEntity() instanceof ServerPlayer attacker) {
            return (float) Math.min(Float.MAX_VALUE, damage * Math.pow(10, state(attacker).active(Skill.DAMAGE)));
        }
        return damage;
    }
}
















