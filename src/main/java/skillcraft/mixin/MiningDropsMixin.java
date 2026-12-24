package skillcraft.mixin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.MiningMode;

@Mixin(Block.class)
abstract class MiningDropsMixin {
    @Inject(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;",
        at = @At("RETURN"), cancellable = true)
    private static void skillcraft$applyMode(BlockState state, ServerLevel level, BlockPos pos, BlockEntity blockEntity,
            Entity miner, ItemInstance tool, CallbackInfoReturnable<List<ItemStack>> result) {
        if (!(miner instanceof ServerPlayer player)) return;
        int mode = MiningMode.active(player);
        if (mode == 0) return;
        List<ItemStack> drops = new ArrayList<>();
        for (var stack : result.getReturnValue()) {
            if (mode == 1) MiningMode.smelt(level, stack, drops::add);
            else MiningMode.silkDrop(player, player.getMainHandItem(), stack, drops::add);
        }
        result.setReturnValue(drops);
    }
}
