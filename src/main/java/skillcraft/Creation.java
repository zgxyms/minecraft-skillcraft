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
    public static Item dust;
    public static Item forgottenDust;
    public static DataComponentType<Long> previewCount;

    private Creation() {}

    public static void register() {
        Identifier id = Identifier.fromNamespaceAndPath("skillcraft", "worldly_dust");
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        dust = Registry.register(BuiltInRegistries.ITEM, key, new WorldlyDust(new Item.Properties().setId(key)));
        var forgottenKey = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("skillcraft", "forgotten_dust"));
        forgottenDust = Registry.register(BuiltInRegistries.ITEM, forgottenKey, new ForgottenDust(new Item.Properties().setId(forgottenKey)));
        previewCount = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            Identifier.fromNamespaceAndPath("skillcraft", "preview_count"),
            DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    }

    public static void restorePreview(ServerPlayer player) {
        SkillState state = Skillcraft.state(player);
        if (state.dropCopiesAutomatically) {
            long previous = state.copiesRemaining;
            dropOverflow(player, state);
            if (previous != state.copiesRemaining && player.containerMenu instanceof AbstractCraftingMenu menu) refresh(menu);
        }
        tickWorldDrops(player, state);
        if (canCopy(player) && state.copiesRemaining > 0 && player.containerMenu instanceof AbstractCraftingMenu menu
                && erasureCatalyst(menu, player) == null) {
            long shown = menu.getResultSlot().getItem().getOrDefault(previewCount, 0L);
            if (shown != state.copiesRemaining) refresh(menu);
        }
    }

    static void refreshFor(ServerPlayer player) {
        if (player.containerMenu instanceof AbstractCraftingMenu menu) refresh(menu);
    }

    public static boolean canCopy(net.minecraft.world.entity.player.Player player) {
        if (!DustAccess.WORLDLY.allowed(player, DustAccess.ACTION)) return false;
        return player instanceof ServerPlayer server ? !Skillcraft.state(server).locked(Skill.CREATION)
            : !clientCreationLocked;
    }

    static boolean clientCreationLocked;

    public static void purchase(ServerPlayer player, Item type) {
        int balance = Experience.balance(player);
        int price = Skillcraft.config().dustPrice();
        DustAccess access = type == dust ? DustAccess.WORLDLY : DustAccess.OTHERWORLDLY;
        if (balance < price || player.isSpectator() || !access.allowed(player, DustAccess.WHOLE)) return;
        Experience.setBalance(player, balance - price);
        ItemStack item = new ItemStack(type);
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

    public static Slot erasureCatalyst(AbstractCraftingMenu menu, ServerPlayer player) {
        if (player.isSpectator() || !DustAccess.OTHERWORLDLY.allowed(player, DustAccess.ACTION)) return null;
        var slots = menu.getInputGridSlots();
        int width = menu.getGridWidth();
        for (int column = 0; column < width; column++) {
            for (int index = column; index < slots.size(); index += width) {
                var slot = slots.get(index);
                if (slot.getItem().is(forgottenDust)) return slot;
            }
        }
        return null;
    }

    public static boolean eraseGrid(AbstractCraftingMenu menu, ServerPlayer player) {
        var catalyst = erasureCatalyst(menu, player);
        if (catalyst == null) return false;
        if (menu.getCarried().isEmpty()) {
            ItemStack remainder = catalyst.getItem().copyWithCount(catalyst.getItem().getCount() - 1);
            for (var slot : menu.getInputGridSlots()) slot.set(ItemStack.EMPTY);
            menu.setCarried(remainder);
            refresh(menu);
        }
        return true;
    }

    public static ItemStack preview(AbstractCraftingMenu menu, ServerPlayer player) {
        var erasure = erasureCatalyst(menu, player);
        if (erasure != null) return erasure.getItem().copyWithCount(erasure.getItem().getCount() - 1);
        if (!canCopy(player)) return ItemStack.EMPTY;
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
        if (!canCopy(player) || player.isSpectator() || (!bulk && !menu.getCarried().isEmpty())) return;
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
            state.copiesRemaining = fillInventory(player, state.pendingCopies, state.copiesRemaining);
            state.copiesRemaining = Math.min(state.copiesRemaining, Skillcraft.copyDropLimit());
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

    public record DropBatch(ItemStack item, long remaining) {}

    public static boolean copyInWorld(ServerPlayer player, net.minecraft.world.InteractionHand hand, ItemStack original) {
        ItemStack catalyst = player.getItemInHand(hand);
        if (!canCopy(player) || original.isEmpty() || !catalyst.is(dust) || !player.isAlive()
                || player.isSpectator() || !player.isShiftKeyDown()) return false;
        ItemStack template = original.copyWithCount(1);
        template.remove(previewCount);
        player.setItemInHand(hand, catalyst.copyWithCount(catalyst.getCount() - 1));
        long remaining = Math.min(fillInventory(player, template, multiplier(player)), Skillcraft.copyDropLimit());
        if (remaining > 0) {
            SkillState state = Skillcraft.state(player);
            if (state.worldCopies.isEmpty()) remaining = dropStacks(player, template, remaining);
            if (remaining > 0) state.worldCopies.addLast(new DropBatch(template, remaining));
        }
        return true;
    }

    private static void tickWorldDrops(ServerPlayer player, SkillState state) {
        var batch = state.worldCopies.peekFirst();
        if (batch == null) return;
        long remaining = dropStacks(player, batch.item(), Math.min(batch.remaining(), Skillcraft.copyDropLimit()));
        if (remaining != batch.remaining()) {
            state.worldCopies.removeFirst();
            if (remaining > 0) state.worldCopies.addFirst(new DropBatch(batch.item(), remaining));
        }
    }

    private static long fillInventory(ServerPlayer player, ItemStack template, long remaining) {
        var inventory = player.getInventory();
        int limit = template.getMaxStackSize();
        for (int slot = 0; slot < 36 && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, template)) continue;
            int moved = (int) Math.min(remaining, Math.max(0, limit - stack.getCount()));
            stack.grow(moved);
            remaining -= moved;
        }
        for (int slot = 0; slot < 36 && remaining > 0; slot++) {
            if (!inventory.getItem(slot).isEmpty()) continue;
            int moved = (int) Math.min(remaining, limit);
            inventory.setItem(slot, template.copyWithCount(moved));
            remaining -= moved;
        }
        inventory.setChanged();
        return remaining;
    }

    private static void dropOverflow(ServerPlayer player, SkillState state) {
        state.copiesRemaining = dropStacks(player, state.pendingCopies,
            Math.min(state.copiesRemaining, Skillcraft.copyDropLimit()));
        finishIfEmpty(state);
    }

    private static long dropStacks(ServerPlayer player, ItemStack template, long remaining) {
        if (remaining <= 0) return 0;
        int nearby = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12)).size();
        int budget = Math.clamp(128 - nearby, 0, 16);
        for (int spawned = 0; spawned < budget && remaining > 0; spawned++) {
            int count = (int) Math.min(remaining, template.getMaxStackSize());
            if (player.drop(template.copyWithCount(count), false) == null) break;
            remaining -= count;
        }
        return remaining;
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






