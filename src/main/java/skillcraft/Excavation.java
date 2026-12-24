package skillcraft;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

public final class Excavation {
    private static final TagKey<Block> SHEARS_HARVESTABLE = TagKey.create(Registries.BLOCK,
        Identifier.fromNamespaceAndPath("skillcraft", "shears_harvestable"));
    private static final Item[] PICKS = {
        Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE
    };
    private static final Item[] AXES = {
        Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE
    };
    private static final Item[] HOES = {
        Items.WOODEN_HOE, Items.STONE_HOE, Items.IRON_HOE, Items.DIAMOND_HOE, Items.NETHERITE_HOE
    };
    private static final Item[] SHOVELS = {
        Items.WOODEN_SHOVEL, Items.STONE_SHOVEL, Items.IRON_SHOVEL, Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL
    };

    private Excavation() {}

    public static int level(Player player) {
        if (player instanceof ServerPlayer server) return Skillcraft.state(server).active(Skill.EXCAVATION);
        return Skillcraft.clientExcavation;
    }

    public static boolean instant(Player player) {
        return level(player) == Skill.EXCAVATION.max;
    }

    public static ItemStack virtualTool(Player player, BlockState block) {
        int level = level(player);
        if (level == 0) return ItemStack.EMPTY;
        if (block.is(SHEARS_HARVESTABLE) || block.is(Blocks.COBWEB)
                || block.is(BlockTags.SHEARS_EXTREME_BREAKING_SPEED) || block.is(BlockTags.SHEARS_MAJOR_BREAKING_SPEED)
                || block.is(BlockTags.SHEARS_MINOR_BREAKING_SPEED)) return new ItemStack(Items.SHEARS);
        Item[] tools;
        if (block.is(BlockTags.MINEABLE_WITH_PICKAXE)) tools = PICKS;
        else if (block.is(BlockTags.MINEABLE_WITH_AXE)) tools = AXES;
        else if (block.is(BlockTags.MINEABLE_WITH_HOE)) tools = HOES;
        else if (block.is(BlockTags.MINEABLE_WITH_SHOVEL)) tools = SHOVELS;
        else return ItemStack.EMPTY;
        return new ItemStack(tools[Math.min(level, 5) - 1]);
    }

    private static boolean appliesTo(ItemStack held, BlockState block) {
        if (held.isCorrectToolForDrops(block)) return true;
        if (held.is(Items.SHEARS) && block.is(SHEARS_HARVESTABLE)) return true;
        if (block.is(Blocks.VINE) && held.is(ItemTags.AXES)) return true;
        var tool = held.get(DataComponents.TOOL);
        return tool != null && tool.getMiningSpeed(block) > tool.defaultMiningSpeed();
    }

    public static ItemStack lootTool(Player player, BlockState block, ItemStack held) {
        ItemStack tool = virtualTool(player, block);
        if (appliesTo(held, block)) return held;
        if (tool.isEmpty()) {
            int level = level(player);
            if (level == 0 || held.isEmpty()) return held;
            var silkTouch = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH);
            if (EnchantmentHelper.getItemEnchantmentLevel(silkTouch, held) == 0) return held;
            tool = new ItemStack(PICKS[Math.min(level, 5) - 1]);
        }
        var enchantments = held.get(DataComponents.ENCHANTMENTS);
        if (enchantments != null) tool.set(DataComponents.ENCHANTMENTS, enchantments);
        return tool;
    }
}


