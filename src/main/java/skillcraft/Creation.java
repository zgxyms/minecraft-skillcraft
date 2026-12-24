package skillcraft;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class Creation {
    private static final int MAX_OVERFLOW_ITEMS = 6400;
    public static Item dust;
    public static DataComponentType<Long> previewCount;

    private Creation() {}

    public static void register() {
        Identifier id = Identifier.fromNamespaceAndPath("skillcraft", "worldly_dust");
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        dust = Registry.register(BuiltInRegistries.ITEM, key, new WorldlyDust(new Item.Properties().setId(key)));
        previewCount = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath("skillcraft", "preview_count"),
            DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    }

    public static void restorePreview(ServerPlayer player) {
        SkillState state = Skillcraft.state(player);
        if (state.dropCopiesAutomatically) {
            int dropped = dropOverflow(player, state);
            if (dropped > 0 && player.containerMenu instanceof AbstractCraftingMenu menu) refresh(menu);
        }
        if (state.copiesRemaining > 0 && player.containerMenu instanceof AbstractCraftingMenu menu) {
            long shown = menu.getResultSlot().getItem().getOrDefault(previewCount, 0L);
            if (shown != state.copiesRemaining) refresh(menu);
        }
    }

    public static void purchase(ServerPlayer player) {
        int balance = Experience.balance(player);
        if (balance < 1 || player.isSpectator()) return;
        Experience.setBalance(player, balance - 1);
        ItemStack item = new ItemStack(dust);
        if (!player.getInventory().add(item)) player.drop(item, false);
    }

    public record Recipe(Slot catalyst, Slot target) {}

    public static Recipe recipe(AbstractCraftingMenu menu) {
        Slot catalyst = null;
        Slot target = null;
        for (Slot slot : menu.getInputGridSlots()) {
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            if (catalyst == null && stack.is(dust)) catalyst = slot;
            else if (target == null) target = slot;
            else return null;
        }
        return catalyst != null && target != null ? new Recipe(catalyst, target) : null;
    }

    public static long multiplier(ServerPlayer player) {
        return 1L << (Skillcraft.state(player).active(Skill.CREATION) + 1);
    }

    public static ItemStack preview(AbstractCraftingMenu menu, ServerPlayer player) {
        SkillState state = Skillcraft.state(player);
        if (state.copiesRemaining > 0) return mark(state.pendingCopies, state.copiesRemaining);
        Recipe recipe = recipe(menu);
        return recipe == null ? ItemStack.EMPTY : mark(recipe.target.getItem(), multiplier(player));
    }

    private static ItemStack mark(ItemStack stack, long count) {
        ItemStack preview = stack.copyWithCount(1);
        preview.set(previewCount, count);
        return preview;
    }

    public static void collect(AbstractCraftingMenu menu, ServerPlayer player, boolean bulk) {
        if (player.isSpectator() || (!bulk && !menu.getCarried().isEmpty())) return;
        SkillState state = Skillcraft.state(player);
        if (state.copiesRemaining == 0) {
            Recipe recipe = recipe(menu);
            if (recipe == null) return;
            state.pendingCopies = recipe.target.getItem().copyWithCount(1);
            state.pendingCopies.remove(previewCount);
            state.copiesRemaining = multiplier(player);
            recipe.catalyst.remove(1);
            recipe.target.remove(1);
        }
        if (bulk) {
            fillInventory(player, state);
            state.copiesRemaining = Math.min(state.copiesRemaining, MAX_OVERFLOW_ITEMS);
            state.dropCopiesAutomatically = state.copiesRemaining > 0;
            if (state.dropCopiesAutomatically) dropOverflow(player, state);
        } else {
            int count = (int) Math.min(state.copiesRemaining, state.pendingCopies.getMaxStackSize());
            menu.setCarried(state.pendingCopies.copyWithCount(count));
            state.copiesRemaining -= count;
        }
        finishIfEmpty(state);
        refresh(menu);
    }

    private static void fillInventory(ServerPlayer player, SkillState state) {
        var inventory = player.getInventory();
        int limit = state.pendingCopies.getMaxStackSize();
        for (int slot = 0; slot < 36 && state.copiesRemaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, state.pendingCopies)) continue;
            int moved = (int) Math.min(state.copiesRemaining, Math.max(0, limit - stack.getCount()));
            stack.grow(moved);
            state.copiesRemaining -= moved;
        }
        for (int slot = 0; slot < 36 && state.copiesRemaining > 0; slot++) {
            if (!inventory.getItem(slot).isEmpty()) continue;
            int moved = (int) Math.min(state.copiesRemaining, limit);
            inventory.setItem(slot, state.pendingCopies.copyWithCount(moved));
            state.copiesRemaining -= moved;
        }
        inventory.setChanged();
    }

    private static int dropOverflow(ServerPlayer player, SkillState state) {
        state.copiesRemaining = Math.min(state.copiesRemaining, MAX_OVERFLOW_ITEMS);
        int nearby = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12)).size();
        int budget = Math.clamp(128 - nearby, 0, 16);
        int spawned = 0;
        while (spawned < budget && state.copiesRemaining > 0) {
            int count = (int) Math.min(state.copiesRemaining, state.pendingCopies.getMaxStackSize());
            if (player.drop(state.pendingCopies.copyWithCount(count), false) == null) break;
            state.copiesRemaining -= count;
            spawned++;
        }
        finishIfEmpty(state);
        return spawned;
    }

    private static void finishIfEmpty(SkillState state) {
        if (state.copiesRemaining != 0) return;
        state.pendingCopies = ItemStack.EMPTY;
        state.dropCopiesAutomatically = false;
    }

    private static void refresh(AbstractCraftingMenu menu) {
        menu.slotsChanged(menu.getInputGridSlots().getFirst().container);
    }
}

