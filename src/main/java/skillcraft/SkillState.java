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
    int freeUpgradeAccess;
    boolean freeUpgradesEnabled;
    public boolean dropCopiesAutomatically;
    final ArrayDeque<Creation.DropBatch> worldCopies = new ArrayDeque<>();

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
        if (!selected) {
            immunities.remove(option);
        } else if (!immunities.contains(option) && immunities.size() < level(Skill.IMMUNITY)) {
            immunities.add(option);
        }
    }

    private final EnumMap<Skill, List<Integer>> payments = new EnumMap<>(Skill.class);
    private final EnumSet<Skill> disabled = EnumSet.of(Skill.INSTANT_KILL);

    private List<Integer> ledger(Skill skill) {
        return payments.computeIfAbsent(skill, key -> new ArrayList<>());
    }

    public int level(Skill skill) {
        return ledger(skill).size();
    }

    public boolean enabled(Skill skill) {
        return !disabled.contains(skill);
    }

    public int active(Skill skill) {
        return enabled(skill) ? level(skill) : 0;
    }

    public void toggle(Skill skill) {
        if (!disabled.remove(skill)) disabled.add(skill);
    }

    public int change(Skill skill, int operation, int balance, int multiplier) {
        return change(skill, operation, balance, multiplier, false);
    }

    public int change(Skill skill, int operation, int balance, int multiplier, boolean free) {
        if (free) multiplier = 0;
        List<Integer> costs = ledger(skill);
        int delta = 0;
        if (operation == 0 || operation == 1) {
            while (costs.size() < skill.max) {
                int cost = (costs.size() + 1) * multiplier;
                if (balance + delta < cost) break;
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
        if (target < 0 || target > skill.max) return 0;
        if (free) multiplier = 0;
        List<Integer> costs = ledger(skill);
        int current = costs.size();
        if (target > current) {
            long charge = upgradeCost(current, target, multiplier);
            if (charge > balance) return 0;
            for (int level = current + 1; level <= target; level++) costs.add(level * multiplier);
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
        data.putLong("life_buffer_ready_at", lifeBufferReadyAt);
        data.putInt("free_upgrade_access", freeUpgradeAccess);
        data.putBoolean("free_upgrades_enabled", freeUpgradesEnabled);
        data.putIntArray("immunity_choices", immunities.stream().mapToInt(Immunity::ordinal).toArray());
        for (Skill skill : Skill.values()) {
            data.putIntArray(skill.id(), ledger(skill).stream().mapToInt(Integer::intValue).toArray());
            data.putBoolean(skill.id() + "_enabled", enabled(skill));
        }
    }

    public void load(ValueInput root) {
        ValueInput data = root.childOrEmpty("skillcraft");
        lifeBufferReadyAt = Math.max(0, data.getLongOr("life_buffer_ready_at", 0));
        freeUpgradeAccess = Math.clamp(data.getIntOr("free_upgrade_access", 0), -1, 1);
        freeUpgradesEnabled = freeUpgradeAccess != -1 && data.getBooleanOr("free_upgrades_enabled", false);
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
            int[] costs = data.getIntArray(skill.id()).orElseGet(() -> new int[0]);
            for (int i = 0; i < Math.min(costs.length, skill.max); i++) {
                ledger(skill).add(Math.clamp(costs[i], 0, (i + 1) * 1024));
            }
            if (!data.getBooleanOr(skill.id() + "_enabled", skill != Skill.INSTANT_KILL)) disabled.add(skill);
        }
        int[] choices = data.getIntArray("immunity_choices").orElseGet(() -> new int[0]);
        for (int id : choices) {
            if (immunities.size() == level(Skill.IMMUNITY)) break;
            if (id < 0 || id >= Immunity.OPTIONS.length) continue;
            Immunity option = Immunity.OPTIONS[id];
            if (!immunities.contains(option)) immunities.add(option);
        }
    }

    public void copyFrom(SkillState old) {
        lifeBufferReadyAt = old.lifeBufferReadyAt;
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










