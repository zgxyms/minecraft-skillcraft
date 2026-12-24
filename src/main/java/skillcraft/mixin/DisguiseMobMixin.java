package skillcraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Disguise;

@Mixin(Mob.class)
abstract class DisguiseMobMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void skillcraft$ignoreDisguisedTarget(LivingEntity target, CallbackInfo ci) {
        if (Disguise.suppresses((Mob) (Object) this, target)) ci.cancel();
    }

    @Inject(method = "getTarget", at = @At("RETURN"), cancellable = true)
    private void skillcraft$discardDisguisedTarget(CallbackInfoReturnable<LivingEntity> result) {
        if (Disguise.suppresses((Mob) (Object) this, result.getReturnValue())) result.setReturnValue(null);
    }
}
