package skillcraft;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class SkillState {
    public net.minecraft.world.item.ItemStack pendingCopies = net.minecraft.world.item.ItemStack.EMPTY;
    public long copiesRemaining;
    long lifeBufferReadyAt;
    long lifeBufferImmuneUntil;
    int repairTicks;
    int miningMode;
    net.minecraft.core.BlockPos impactBlock;
    net.minecraft.world.phys.Vec3 recentImpactMotion = net.minecraft.world.phys.Vec3.ZERO;
    long recentImpactTick = Long.MIN_VALUE;
    net.minecraft.server.level.ServerLevel recentImpactWorld;
    int experienceGainTicks;
    long pendingRefund;
    int dustLocks;
    private final EnumMap<Skill, Integer> restrictions = new EnumMap<>(Skill.class);
    int freeUpgradeAccess;
    boolean freeUpgradesEnabled;
    public boolean dropCopiesAutomatically;
    final ArrayDeque<Creation.DropBatch> worldCopies = new ArrayDeque<>();

    record AppliedEffect(net.minecraft.world.effect.MobEffectInstance effect, int amplifier) {}
    final java.util.Map<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, AppliedEffect> skillEffects = new java.util.HashMap<>();
    net.minecraft.world.effect.MobEffectInstance immunityVision;

    public int immunityMask() {
        int mask = 0;
        for (Immunity option : Immunity.OPTIONS) if (immune(option)) mask |= option.bit();
        return mask;
    }

    public boolean immune(Immunity option) {
        return active(option.skill()) > 0;
    }

    private final EnumMap<Skill, List<Integer>> payments = new EnumMap<>(Skill.class);
    private final EnumSet<Skill> disabled = EnumSet.noneOf(Skill.class);
    final HeatRay.Session heatRay = new HeatRay.Session();
    final DropMultiplier.Queue multipliedDrops = new DropMultiplier.Queue();

    public SkillState() {
        for (Skill skill : Skill.values()) {
            if (!skill.enabledByDefault()) disabled.add(skill);
        }
    }

    private List<Integer> ledger(Skill skill) {
        return payments.computeIfAbsent(skill, key -> new ArrayList<>());
    }

    public int level(Skill skill) {
        return ledger(skill).size();
    }

    public boolean enabled(Skill skill) {
        return !locked(skill) && !disabled.contains(skill);
    }

    public int active(Skill skill) {
        if (!enabled(skill)) return 0;
        return skill == Skill.REPAIR ? Math.min(level(skill), skill.max) : level(skill);
    }

    boolean locked(Skill skill) {
        return restrictions.getOrDefault(skill, 0) == -1;
    }

    int maxLevel(Skill skill) {
        int restriction = restrictions.getOrDefault(skill, 0);
        int max = Skillcraft.config().maxLevel(skill);
        return restriction > 0 ? Math.min(max, restriction - 1) : max;
    }

    void restrict(Skill skill, int firstLockedLevel) {
        if (firstLockedLevel == 0) restrictions.remove(skill);
        else restrictions.put(skill, firstLockedLevel);
        if (firstLockedLevel > 0) {
            var costs = ledger(skill);
            int max = maxLevel(skill);
            while (costs.size() > max) pendingRefund += removeLevel(skill, costs);
        }
    }

    public void toggle(Skill skill) {
        if (locked(skill)) return;
        if (!disabled.remove(skill)) disabled.add(skill);
    }

    public int change(Skill skill, int operation, int balance, int multiplier) {
        return change(skill, operation, balance, multiplier, false);
    }

    public int change(Skill skill, int operation, int balance, int multiplier, boolean free) {
        return change(skill, operation, balance, level -> (long) level * multiplier, free);
    }

    int change(Skill skill, int operation, int balance, java.util.function.IntToLongFunction price, boolean free) {
        if (locked(skill)) return 0;
        List<Integer> costs = ledger(skill);
        int delta = 0;
        if (operation == 0 || operation == 1) {
            while (costs.size() < maxLevel(skill)) {
                long next = free ? 0 : price.applyAsLong(costs.size() + 1);
                if (balance + delta < next) break;
                int cost = (int) next;
                costs.add(cost);
                delta -= cost;
                if (operation == 0) break;
            }
        }
        if (operation == 2 || operation == 3) {
            while (!costs.isEmpty() && (free || (long) balance + delta + costs.getLast() <= Integer.MAX_VALUE)) {
                int paid = removeLevel(skill, costs);
                if (!free) delta += paid;
                if (operation == 2) break;
            }
        }
        return delta;
    }

    public static long upgradeCost(int from, int target, int multiplier) {
        long count = (long) target - from;
        return count * ((long) from + 1 + target) / 2 * multiplier;
    }

    public int changeTo(Skill skill, int target, int balance, int multiplier) {
        return changeTo(skill, target, balance, multiplier, false);
    }

    public int changeTo(Skill skill, int target, int balance, int multiplier, boolean free) {
        return changeTo(skill, target, balance, level -> (long) level * multiplier, free);
    }

    int changeTo(Skill skill, int target, int balance, java.util.function.IntToLongFunction price, boolean free) {
        if (locked(skill) || target < 0 || target > Math.max(level(skill), maxLevel(skill))) return 0;
        List<Integer> costs = ledger(skill);
        int current = costs.size();
        if (target > current) {
            long charge = 0;
            List<Integer> additions = new ArrayList<>();
            for (int level = current + 1; level <= target; level++) {
                long next = free ? 0 : price.applyAsLong(level);
                charge += next;
                if (charge > balance) return 0;
                additions.add((int) next);
            }
            costs.addAll(additions);
            return -(int) charge;
        }

        long refund = 0;
        if (!free) {
            for (int index = target; index < current; index++) refund += costs.get(index);
        }
        if (balance + refund > Integer.MAX_VALUE) return 0;
        while (costs.size() > target) removeLevel(skill, costs);
        return (int) refund;
    }

    private int removeLevel(Skill skill, List<Integer> costs) {
        return costs.removeLast();
    }

    public void consume(Skill skill) {
        if (active(skill) > 0) removeLevel(skill, ledger(skill));
    }

    public void save(ValueOutput root) {
        ValueOutput data = root.child("skillcraft");
        multipliedDrops.save(data);
        data.putDouble("heat_ray_used_ticks", heatRay.usedTicks);
        if (copiesRemaining > 0) {
            data.putLong("copies_remaining", copiesRemaining);
            data.putBoolean("drop_copies", dropCopiesAutomatically);
            data.store("copy_item", net.minecraft.world.item.ItemStack.CODEC, pendingCopies);
        }
        if (!worldCopies.isEmpty()) {
            var batches = data.childrenList("world_copy_drops");
            for (var batch : worldCopies) {
                var entry = batches.addChild();
                entry.store("item", net.minecraft.world.item.ItemStack.CODEC, batch.item());
                entry.putLong("remaining", batch.remaining());
            }
        }
        data.putInt("mining_mode", miningMode);
        data.putInt("experience_gain_ticks", experienceGainTicks);
        data.putLong("life_buffer_ready_at", lifeBufferReadyAt);
        data.putLong("life_buffer_immune_until", lifeBufferImmuneUntil);
        data.putInt("repair_ticks", repairTicks);
        data.putLong("pending_refund", pendingRefund);
        data.putInt("dust_locks", dustLocks);
        data.putInt("free_upgrade_access", freeUpgradeAccess);
        data.putBoolean("free_upgrades_enabled", freeUpgradesEnabled);
        for (Skill skill : Skill.values()) {
            data.putIntArray(skill.id(), ledger(skill).stream().mapToInt(Integer::intValue).toArray());
            data.putBoolean(skill.id() + "_enabled", !disabled.contains(skill));
            data.putInt(skill.id() + "_restriction", restrictions.getOrDefault(skill, 0));
        }
    }

    public void load(ValueInput root) {
        ValueInput data = root.childOrEmpty("skillcraft");
        multipliedDrops.load(data);
        heatRay.usedTicks = Math.max(0, data.getDoubleOr("heat_ray_used_ticks", 0));
        experienceGainTicks = Math.clamp(data.getIntOr("experience_gain_ticks", 0), 0, 1199);
        miningMode = Math.clamp(data.getIntOr("mining_mode", 0), 0, 2);
        lifeBufferReadyAt = Math.max(0, data.getLongOr("life_buffer_ready_at", 0));
        lifeBufferImmuneUntil = Math.max(0, data.getLongOr("life_buffer_immune_until", 0));
        repairTicks = Math.clamp(data.getIntOr("repair_ticks", 0), 0, 19);
        freeUpgradeAccess = Math.clamp(data.getIntOr("free_upgrade_access", 0), -1, 1);
        freeUpgradesEnabled = freeUpgradeAccess != -1 && data.getBooleanOr("free_upgrades_enabled", false);
        pendingRefund = Math.max(0, data.getLongOr("pending_refund", 0));
        dustLocks = data.getIntOr("dust_locks", 0);
        restrictions.clear();
        worldCopies.clear();
        for (ValueInput entry : data.childrenListOrEmpty("world_copy_drops")) {
            var item = entry.read("item", net.minecraft.world.item.ItemStack.CODEC)
                .orElse(net.minecraft.world.item.ItemStack.EMPTY);
            long remaining = Math.clamp(entry.getLongOr("remaining", 0), 0, Integer.MAX_VALUE);
            if (!item.isEmpty() && remaining > 0) worldCopies.addLast(new Creation.DropBatch(item, remaining));
        }
        pendingCopies = data.read("copy_item", net.minecraft.world.item.ItemStack.CODEC)
            .orElse(net.minecraft.world.item.ItemStack.EMPTY);
        copiesRemaining = pendingCopies.isEmpty() ? 0 : Math.clamp(data.getLongOr("copies_remaining", 0), 0, 1L << 31);
        dropCopiesAutomatically = copiesRemaining > 0 && data.getBooleanOr("drop_copies", false);
        payments.clear();
        disabled.clear();
        for (Skill skill : Skill.values()) {
            String savedId = skill.id();
            if (data.getIntArray(savedId).isEmpty()) savedId = skill == Skill.TELEPORT ? "grapple" : skill.legacyId();
            int[] costs = data.getIntArray(savedId).orElseGet(() -> new int[0]);
            int restriction = data.getIntOr(savedId + "_restriction", 0);
            if (restriction >= -1 && restriction != 0) restrictions.put(skill, restriction);
            // Keep the repair levels already purchased before the 100-level cap.
            int storedMax = skill == Skill.REPAIR ? 1000 : maxLevel(skill);
            for (int i = 0; i < Math.min(costs.length, storedMax); i++) {
                ledger(skill).add(Math.max(0, costs[i]));
            }
            if (!data.getBooleanOr(savedId + "_enabled", skill.enabledByDefault())) disabled.add(skill);
        }
        data.getIntArray("normal_mining").ifPresent(costs -> {
            long paid = java.util.Arrays.stream(costs).mapToLong(cost -> Math.max(0, cost)).sum();
            if (costs.length > 0) migrateNormalMining(paid, data.getBooleanOr("normal_mining_enabled", true),
                data.getIntOr("normal_mining_restriction", 0) != 0);
        });
        data.getIntArray("immunity").ifPresent(costs -> migrateImmunities(data, costs));
    }

    private void migrateNormalMining(long paid, boolean enabled, boolean locked) {
        Skill excavation = Skill.EXCAVATION;
        var levels = ledger(excavation);
        if (levels.isEmpty() && !locked && !locked(excavation) && maxLevel(excavation) > 0) {
            levels.add((int) Math.min(paid, Integer.MAX_VALUE));
            pendingRefund += Math.max(0, paid - Integer.MAX_VALUE);
            if (!enabled) disabled.add(excavation);
        } else pendingRefund += paid;
    }

    private void migrateImmunities(ValueInput data, int[] costs) {
        int[] choices = data.getIntArray("immunity_choices").orElseGet(() -> new int[0]);
        boolean enabled = data.getBooleanOr("immunity_enabled", true);
        boolean locked = data.getIntOr("immunity_restriction", 0) == -1;
        int locks = data.getIntOr("immunity_locks", 0);
        var oldChoices = EnumSet.noneOf(Immunity.class);
        int paid = 0;
        long miningFees = 0;
        boolean miningSelected = false;
        for (int id : choices) {
            if (paid >= costs.length) break;
            if (id < 0 || id >= Immunity.OPTIONS.length) continue;
            Immunity option = Immunity.OPTIONS[id];
            if (!oldChoices.add(option)) continue;
            Skill skill = option.skill();
            int cost = Math.max(0, costs[paid++]);
            if (skill == Skill.EXCAVATION) {
                miningSelected = true;
                miningFees += cost;
                continue;
            }
            var ledger = ledger(skill);
            if (ledger.isEmpty()) ledger.add(cost);
            else {
                long merged = (long) ledger.getFirst() + cost;
                ledger.set(0, (int) Math.min(merged, Integer.MAX_VALUE));
                pendingRefund += Math.max(0, merged - Integer.MAX_VALUE);
            }
            if (!enabled) disabled.add(skill);
        }
        if (miningSelected) migrateNormalMining(miningFees, enabled, locked);
        while (paid < costs.length) pendingRefund += Math.max(0, costs[paid++]);
        for (Immunity option : Immunity.OPTIONS) {
            if (option.skill() != Skill.EXCAVATION && (locked || (locks & option.bit()) != 0)) restrictions.put(option.skill(), -1);
        }
    }

    public void copyFrom(SkillState old) {
        multipliedDrops.copyFrom(old.multipliedDrops);
        heatRay.usedTicks = old.heatRay.usedTicks;
        miningMode = old.miningMode;
        experienceGainTicks = old.experienceGainTicks;
        lifeBufferReadyAt = old.lifeBufferReadyAt;
        lifeBufferImmuneUntil = old.lifeBufferImmuneUntil;
        repairTicks = old.repairTicks;
        pendingRefund = old.pendingRefund;
        dustLocks = old.dustLocks;
        restrictions.clear();
        restrictions.putAll(old.restrictions);
        freeUpgradeAccess = old.freeUpgradeAccess;
        freeUpgradesEnabled = old.freeUpgradesEnabled;
        worldCopies.clear();
        for (var batch : old.worldCopies) {
            worldCopies.addLast(new Creation.DropBatch(batch.item().copy(), batch.remaining()));
        }
        pendingCopies = old.pendingCopies.copy();
        copiesRemaining = old.copiesRemaining;
        dropCopiesAutomatically = old.dropCopiesAutomatically;
        payments.clear();
        old.payments.forEach((skill, costs) -> payments.put(skill, new ArrayList<>(costs)));
        disabled.clear();
        disabled.addAll(old.disabled);
    }

    public interface Owner {
        SkillState skillcraft$getState();
    }
}










