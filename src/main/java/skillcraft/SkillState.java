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
    int experienceGainTicks;
    long pendingRefund;
    int dustLocks;
    int immunityLocks;
    private final EnumMap<Skill, Integer> restrictions = new EnumMap<>(Skill.class);
    int freeUpgradeAccess;
    boolean freeUpgradesEnabled;
    public boolean dropCopiesAutomatically;
    final ArrayDeque<Creation.DropBatch> worldCopies = new ArrayDeque<>();

    record AppliedEffect(net.minecraft.world.effect.MobEffectInstance effect, int amplifier) {}
    final java.util.Map<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>, AppliedEffect> skillEffects = new java.util.HashMap<>();
    net.minecraft.world.effect.MobEffectInstance immunityVision;
    private final List<Immunity> immunities = new ArrayList<>();

    public int immunityMask() {
        int mask = 0;
        for (Immunity option : immunities) mask |= option.bit();
        return mask;
    }

    public boolean immune(Immunity option) {
        return enabled(Skill.IMMUNITY) && immunities.contains(option);
    }

    public void selectImmunity(Immunity option, boolean selected) {
        if (locked(Skill.IMMUNITY) || (immunityLocks & option.bit()) != 0) return;
        if (!selected) {
            immunities.remove(option);
        } else if (!immunities.contains(option) && immunities.size() < level(Skill.IMMUNITY)) {
            immunities.add(option);
        }
    }

    private final EnumMap<Skill, List<Integer>> payments = new EnumMap<>(Skill.class);
    private final EnumSet<Skill> disabled = EnumSet.noneOf(Skill.class);
    final HeatRay.Session heatRay = new HeatRay.Session();
    final DropMultiplier.Queue multipliedDrops = new DropMultiplier.Queue();

    public SkillState() {
        restrictions.put(Skill.DROP_MULTIPLIER, -1);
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
        if (skill == Skill.IMMUNITY && firstLockedLevel == 0) immunityLocks = 0;
        if (firstLockedLevel > 0) {
            var costs = ledger(skill);
            int max = maxLevel(skill);
            while (costs.size() > max) pendingRefund += removeLevel(skill, costs);
        }
    }

    void lockImmunity(Immunity option, boolean lock) {
        if (lock) {
            immunityLocks |= option.bit();
            immunities.remove(option);
        } else {
            immunityLocks &= ~option.bit();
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
        if (skill == Skill.IMMUNITY && !immunities.isEmpty()) immunities.removeLast();
        return costs.removeLast();
    }

    public void consume(Skill skill) {
        if (active(skill) > 0) removeLevel(skill, ledger(skill));
    }

    public void save(ValueOutput root) {
        ValueOutput data = root.child("skillcraft");
        multipliedDrops.save(data);
        data.putInt("heat_ray_used_ticks", heatRay.usedTicks);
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
        data.putInt("immunity_locks", immunityLocks);
        data.putInt("free_upgrade_access", freeUpgradeAccess);
        data.putBoolean("free_upgrades_enabled", freeUpgradesEnabled);
        data.putIntArray("immunity_choices", immunities.stream().mapToInt(Immunity::ordinal).toArray());
        for (Skill skill : Skill.values()) {
            data.putIntArray(skill.id(), ledger(skill).stream().mapToInt(Integer::intValue).toArray());
            data.putBoolean(skill.id() + "_enabled", !disabled.contains(skill));
            data.putInt(skill.id() + "_restriction", restrictions.getOrDefault(skill, 0));
        }
    }

    public void load(ValueInput root) {
        ValueInput data = root.childOrEmpty("skillcraft");
        multipliedDrops.load(data);
        heatRay.usedTicks = Math.max(0, data.getIntOr("heat_ray_used_ticks", 0));
        experienceGainTicks = Math.clamp(data.getIntOr("experience_gain_ticks", 0), 0, 1199);
        miningMode = Math.clamp(data.getIntOr("mining_mode", 0), 0, 2);
        lifeBufferReadyAt = Math.max(0, data.getLongOr("life_buffer_ready_at", 0));
        lifeBufferImmuneUntil = Math.max(0, data.getLongOr("life_buffer_immune_until", 0));
        repairTicks = Math.clamp(data.getIntOr("repair_ticks", 0), 0, 19);
        freeUpgradeAccess = Math.clamp(data.getIntOr("free_upgrade_access", 0), -1, 1);
        freeUpgradesEnabled = freeUpgradeAccess != -1 && data.getBooleanOr("free_upgrades_enabled", false);
        pendingRefund = Math.max(0, data.getLongOr("pending_refund", 0));
        dustLocks = data.getIntOr("dust_locks", 0);
        immunityLocks = data.getIntOr("immunity_locks", 0);
        restrictions.clear();
        immunities.clear();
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
            if (skill == Skill.TELEPORT && data.getIntArray(savedId).isEmpty()) savedId = "grapple";
            int[] costs = data.getIntArray(savedId).orElseGet(() -> new int[0]);
            int restriction = data.getIntOr(savedId + "_restriction", skill == Skill.DROP_MULTIPLIER ? -1 : 0);
            if (restriction >= -1 && restriction != 0) restrictions.put(skill, restriction);
            // Keep the repair levels already purchased before the 100-level cap.
            int storedMax = skill == Skill.REPAIR ? 1000 : maxLevel(skill);
            for (int i = 0; i < Math.min(costs.length, storedMax); i++) {
                ledger(skill).add(Math.max(0, costs[i]));
            }
            if (!data.getBooleanOr(savedId + "_enabled", skill.enabledByDefault())) disabled.add(skill);
        }
        int[] choices = data.getIntArray("immunity_choices").orElseGet(() -> new int[0]);
        for (int id : choices) {
            if (immunities.size() == level(Skill.IMMUNITY)) break;
            if (id < 0 || id >= Immunity.OPTIONS.length) continue;
            Immunity option = Immunity.OPTIONS[id];
            if ((immunityLocks & option.bit()) == 0 && !immunities.contains(option)) immunities.add(option);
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
        immunityLocks = old.immunityLocks;
        restrictions.clear();
        restrictions.putAll(old.restrictions);
        freeUpgradeAccess = old.freeUpgradeAccess;
        freeUpgradesEnabled = old.freeUpgradesEnabled;
        immunities.clear();
        immunities.addAll(old.immunities);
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










