package skillcraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Immunity;

@Mixin(LivingEntity.class)
abstract class FluidTravelMixin {
    @Shadow protected boolean jumping;

    @Invoker("travelInAir")
    protected abstract void skillcraft$travelWithoutFluidDrag(Vec3 input);

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void skillcraft$fluidFreedom(Vec3 input, CallbackInfo ci) {
        if (!((Object) this instanceof Player player) || !Immunity.FLUID_FREEDOM.protects(player)) return;
        if (input.lengthSqr() < 1.0e-6 && !jumping && !player.isShiftKeyDown()) return;
        if (!player.isInWater() && !player.isInLava()) {
            var pos = player.blockPosition();
            var fluid = player.level().getFluidState(pos);
            if (fluid.isEmpty() || player.getY() >= pos.getY() + fluid.getHeight(player.level(), pos)) return;
        }
        skillcraft$travelWithoutFluidDrag(input);
        ci.cancel();
    }
}
