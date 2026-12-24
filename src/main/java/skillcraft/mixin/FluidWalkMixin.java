package skillcraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.HeatRay;
import skillcraft.Skillcraft;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class FluidWalkMixin {
    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
        at = @At("RETURN"), cancellable = true)
    private void skillcraft$fluidSurface(BlockGetter world, BlockPos pos, CollisionContext context,
                                        CallbackInfoReturnable<VoxelShape> result) {
        if (context instanceof HeatRay.BeamCollisionContext
                || !(context instanceof EntityCollisionContext entityContext) || !(entityContext.getEntity() instanceof Player player)
                || player.isShiftKeyDown() || !Skillcraft.fluidWalk(player)) return;
        var fluid = ((BlockState) (Object) this).getFluidState();
        if (fluid.isEmpty() || !world.getFluidState(pos.above()).isEmpty()) return;
        double height = fluid.getHeight(world, pos);
        if (height <= 0 || player.getBoundingBox().minY + 1e-5 < pos.getY() + height) return;
        result.setReturnValue(Shapes.or(result.getReturnValue(), Shapes.box(0, 0, 0, 1, height, 1)));
    }
}
