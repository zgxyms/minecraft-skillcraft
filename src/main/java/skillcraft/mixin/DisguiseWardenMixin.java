package skillcraft.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Disguise;

@Mixin(Warden.class)
abstract class DisguiseWardenMixin {
    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void skillcraft$ignoreDisguisedPlayer(Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (entity instanceof LivingEntity target && Disguise.enabled(target)) result.setReturnValue(false);
    }
}
