package skillcraft;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class SkillState {
    public net.minecraft.world.item.ItemStack pendingCopies = net.minecraft.world.item.ItemStack.EMPTY;
    public long copiesRemaining;
    public boolean dropCopiesAutomatically;

    net.minecraft.world.effect.MobEffectInstance immunityVision;
    private final List<Immunity> immunities = new ArrayList<>();

    public int immunityMask() {
        int mask = 0;
        for (Immunity option : immunities) {
            if (option != null) mask |= option.bit();
        }
        return mask;
    }

    public boolean immune(Immunity option) {
        return enabled(Skill.IMMUNITY) && immunities.contains(option);
    }

    public void selectImmunity(Immunity option, boolean selected) {
        int current = immunities.indexOf(option);
        if (!selected) {
            if (current >= 0) immunities.set(current, null);
        } else if (current < 0) {
            int free = immunities.indexOf(null);
            if (free >= 0) immunities.set(free, option);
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
        List<Integer> costs = ledger(skill);
        int delta = 0;
        if (operation == 0 || operation == 1) {
            while (costs.size() < skill.max) {
                int cost = (costs.size() + 1) * multiplier;
                if (balance + delta < cost) break;
                costs.add(cost);
                if (skill == Skill.IMMUNITY) immunities.add(null);
                delta -= cost;
                if (operation == 0) break;
            }
        }
        if (operation == 2 || operation == 3) {
            while (!costs.isEmpty() && (long) balance + delta + costs.getLast() <= Integer.MAX_VALUE) {
                delta += costs.removeLast();
                if (skill == Skill.IMMUNITY) immunities.removeLast();
                if (operation == 2) break;
            }
        }
        return delta;
    }

    public void consume(Skill skill) {
        if (active(skill) > 0) {
            ledger(skill).removeLast();
            if (skill == Skill.IMMUNITY) immunities.removeLast();
        }
    }

    public void save(ValueOutput root) {
        ValueOutput data = root.child("skillcraft");
        if (copiesRemaining > 0) {
            data.putLong("copies_remaining", copiesRemaining);
            data.putBoolean("drop_copies", dropCopiesAutomatically);
            data.store("copy_item", net.minecraft.world.item.ItemStack.CODEC, pendingCopies);
        }
        data.putIntArray("immunity_choices", immunities.stream().mapToInt(option -> option == null ? -1 : option.ordinal()).toArray());
        for (Skill skill : Skill.values()) {
            data.putIntArray(skill.id(), ledger(skill).stream().mapToInt(Integer::intValue).toArray());
            data.putBoolean(skill.id() + "_enabled", enabled(skill));
        }
    }

    public void load(ValueInput root) {
        ValueInput data = root.childOrEmpty("skillcraft");
        immunities.clear();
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
        for (int slot = 0; slot < level(Skill.IMMUNITY); slot++) {
            int id = slot < choices.length ? choices[slot] : -1;
            Immunity option = id >= 0 && id < Immunity.OPTIONS.length ? Immunity.OPTIONS[id] : null;
            immunities.add(option != null && !immunities.contains(option) ? option : null);
        }
    }

    public void copyFrom(SkillState old) {
        immunities.clear();
        immunities.addAll(old.immunities);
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





