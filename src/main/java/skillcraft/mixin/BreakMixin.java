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

@Mixin(ServerPlayerGameMode.class)
abstract class BreakMixin {
    @Shadow @Final protected ServerPlayer player;

    @Redirect(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean skillcraft$bedrockDrop(ServerLevel level, BlockPos pos, boolean moving) {
        boolean bedrock = level.getBlockState(pos).is(Blocks.BEDROCK) && Excavation.level(player) == 6;
        boolean removed = level.removeBlock(pos, moving);
        if (bedrock && removed) Block.popResource(level, pos, new ItemStack(Items.BEDROCK));
        return removed;
    }

    @Redirect(method = "destroyBlock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/Block;playerDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private void skillcraft$virtualLoot(Block block, Level level, Player player, BlockPos pos, BlockState state,
                                        BlockEntity entity, ItemStack held) {
        block.playerDestroy(level, player, pos, state, entity, MiningMode.tool(this.player, Excavation.lootTool(player, state, held)));
    }
}
