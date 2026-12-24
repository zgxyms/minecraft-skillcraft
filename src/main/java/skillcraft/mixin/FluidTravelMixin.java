package skillcraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Immunity;

@Mixin(LivingEntity.class)
abstract class FluidTravelMixin {
    @Shadow protected boolean jumping;

    @Redirect(method = "travelInWater", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 skillcraft$waterFriction(Vec3 velocity, double x, double y, double z,
                                          Vec3 input, double gravity, boolean falling, double previousY) {
        return skillcraft$keepHorizontalMotion(velocity, x, y, z, input);
    }

    @Redirect(method = "travelInLava", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 skillcraft$shallowLavaFriction(Vec3 velocity, double x, double y, double z,
                                                Vec3 input, double gravity, boolean falling, double previousY) {
        return skillcraft$keepHorizontalMotion(velocity, x, y, z, input);
    }

    @Redirect(method = "travelInLava", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 skillcraft$deepLavaFriction(Vec3 velocity, double scale,
                                             Vec3 input, double gravity, boolean falling, double previousY) {
        return skillcraft$keepHorizontalMotion(velocity, scale, scale, scale, input);
    }

    @Inject(method = "travelInLava", at = @At("HEAD"))
    private void skillcraft$descendInLava(Vec3 input, double gravity, boolean falling,
                                         double previousY, CallbackInfo ci) {
        if ((Object) this instanceof Player player && !jumping && player.isShiftKeyDown()
                && Immunity.FLUID_FREEDOM.protects(player)) {
            player.setDeltaMovement(player.getDeltaMovement().add(0, -0.04, 0));
        }
    }

    @Unique
    private Vec3 skillcraft$keepHorizontalMotion(Vec3 velocity, double x, double y, double z, Vec3 input) {
        if (input.horizontalDistanceSqr() > 1.0e-6 && (Object) this instanceof Player player
                && Immunity.FLUID_FREEDOM.protects(player)) {
            // Keep ordinary air friction so sustained input cannot cause unbounded acceleration.
            x = Math.max(x, 0.91);
            z = Math.max(z, 0.91);
        }
        return velocity.multiply(x, y, z);
    }
}
