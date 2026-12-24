package skillcraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Excavation;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class InstantMiningMixin {
    @Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
    private void skillcraft$instantMining(Player player, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> result) {
        if (Excavation.instant(player)) result.setReturnValue(1f);
    }
}


