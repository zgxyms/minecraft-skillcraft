package skillcraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.Excavation;
import skillcraft.MiningMode;
import skillcraft.SavageImpact;

@Mixin(ServerPlayerGameMode.class)
abstract class BreakMixin {
    @Shadow @Final protected ServerPlayer player;

    @Redirect(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean skillcraft$bedrockDrop(ServerLevel level, BlockPos pos, boolean moving) {
        BlockState state = level.getBlockState(pos);
        ItemStack forced = (skillcraft.HeatRay.dropsUnbreakable(player, pos)
                || SavageImpact.breaking(player, pos) && state.getDestroySpeed(level, pos) < 0) ? new ItemStack(state.getBlock().asItem())
            : state.is(Blocks.BEDROCK) && Excavation.level(player) == 6 ? new ItemStack(Items.BEDROCK) : ItemStack.EMPTY;
        boolean removed = level.removeBlock(pos, moving);
        if (removed && !forced.isEmpty()) Block.popResource(level, pos, forced);
        return removed;
    }

    @Redirect(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;hasCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean skillcraft$impactTool(ServerPlayer player, BlockState state) {
        return SavageImpact.breaking(player) || player.hasCorrectToolForDrops(state);
    }

    @Redirect(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;mineBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V"))
    private void skillcraft$impactToolWear(ItemStack stack, Level level, BlockState state, BlockPos pos, Player miner) {
        if (!SavageImpact.breaking(player, pos)) stack.mineBlock(level, state, pos, miner);
    }

    @Redirect(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private void skillcraft$virtualLoot(Block block, Level level, Player player, BlockPos pos, BlockState state,
                                        BlockEntity entity, ItemStack held) {
        if (SavageImpact.breaking(this.player, pos)) {
            if (state.getDestroySpeed(level, pos) >= 0 || block.asItem() == Items.AIR) {
                block.playerDestroy(level, player, pos, state, entity, MiningMode.silkTool(this.player));
            }
            return;
        }
        if (!skillcraft.HeatRay.dropsUnbreakable(this.player, pos) || block.asItem() == Items.AIR) {
            block.playerDestroy(level, player, pos, state, entity, MiningMode.tool(this.player, Excavation.lootTool(player, state, held)));
        }
    }
}
