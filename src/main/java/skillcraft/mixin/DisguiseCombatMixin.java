package skillcraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Disguise;

@Mixin(LivingEntity.class)
abstract class DisguiseCombatMixin {
    @Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void skillcraft$respectDisguise(LivingEntity target, CallbackInfoReturnable<Boolean> result) {
        if (Disguise.suppresses((LivingEntity) (Object) this, target)) result.setReturnValue(false);
    }
}
