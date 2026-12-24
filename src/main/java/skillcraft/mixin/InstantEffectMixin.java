package skillcraft.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Immunity;

@Mixin(targets = "net.minecraft.world.effect.HealOrHarmMobEffect")
abstract class InstantEffectMixin {
    @org.spongepowered.asm.mixin.Unique
    private boolean skillcraft$blocks(LivingEntity target) {
        return (Object) this == MobEffects.INSTANT_DAMAGE.value()
            && target instanceof ServerPlayer player && Immunity.INSTANT_DAMAGE.protects(player);
    }

    @Inject(method = "applyInstantaneousEffect", at = @At("HEAD"), cancellable = true)
    private void skillcraft$instant(ServerLevel level, Entity direct, Entity source, LivingEntity target,
                                    int amplifier, double potency, CallbackInfo ci) {
        if (skillcraft$blocks(target)) ci.cancel();
    }

    @Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
    private void skillcraft$tick(ServerLevel level, LivingEntity target, int amplifier,
                                 CallbackInfoReturnable<Boolean> result) {
        if (skillcraft$blocks(target)) result.setReturnValue(false);
    }
}

