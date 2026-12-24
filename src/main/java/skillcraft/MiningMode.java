package skillcraft;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

public final class MiningMode {
    private MiningMode() {}

    public static int active(ServerPlayer player) {
        var state = Skillcraft.state(player);
        return state.active(Skill.SMELT_SILK) > 0 ? state.miningMode : 0;
    }

    public static ItemStack tool(ServerPlayer player, ItemStack tool) {
        int mode = active(player);
        if (mode == 0) return tool;
        if (tool.isEmpty() && mode != 2) return tool;
        var copy = tool.isEmpty() ? new ItemStack(Items.STICK) : tool.copy();
        var enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        EnchantmentHelper.updateEnchantments(copy, values -> {
            if (mode == 2) values.set(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
            else values.removeIf(enchantment -> enchantment.is(Enchantments.SILK_TOUCH));
        });
        return copy;
    }

    public static void silkDrop(ServerPlayer player, ItemStack tool, ItemStack drop, Consumer<ItemStack> output) {
        var fortune = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        int equipped = EnchantmentHelper.getItemEnchantmentLevel(fortune, tool);
        int levels = Skillcraft.combineEnchantment(Skillcraft.state(player).active(Skill.FORTUNE), equipped);
        int multiplier = Math.max(1, player.getRandom().nextInt((int) Math.min(Integer.MAX_VALUE, levels + 2L)));
        // Preserve container contents as a single item when applying the drop bonus.
        if (drop.getMaxStackSize() == 1) multiplier = 1;
        emit(drop, (long) drop.getCount() * multiplier, output);
    }

    public static void smelt(ServerLevel level, ItemStack drop, Consumer<ItemStack> output) {
        if (drop.isEmpty()) return;
        var input = new SingleRecipeInput(drop.copyWithCount(1));
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        if (recipe.isEmpty()) {
            output.accept(drop);
            return;
        }
        var stack = recipe.get().value().assemble(input);
        emit(stack, (long) stack.getCount() * drop.getCount(), output);
    }

    private static void emit(ItemStack stack, long count, Consumer<ItemStack> output) {
        if (stack.isEmpty()) return;
        while (count > 0) {
            int size = (int) Math.min(count, stack.getMaxStackSize());
            output.accept(stack.copyWithCount(size));
            count -= size;
        }
    }
}
