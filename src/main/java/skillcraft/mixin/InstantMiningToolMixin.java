package skillcraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Excavation;

@Mixin(ItemStack.class)
abstract class InstantMiningToolMixin {
    @Inject(method = "canDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void skillcraft$allowInstantMining(BlockState state, Level level, BlockPos pos, Player player,
                                         CallbackInfoReturnable<Boolean> result) {
        if (Excavation.instant(player)) result.setReturnValue(true);
    }
}

