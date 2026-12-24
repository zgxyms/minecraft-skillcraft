package skillcraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Excavation;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BedrockMixin {
    @Inject(method = "getDestroyProgress", at = @At("RETURN"), cancellable = true)
    private void skillcraft$bedrock(Player player, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> result) {
        BlockState state = (BlockState) (Object) this;
        if (state.is(Blocks.BEDROCK) && Excavation.level(player) == 6) {
            result.setReturnValue(player.getDestroySpeed(state) / 150f);
        }
    }
}

