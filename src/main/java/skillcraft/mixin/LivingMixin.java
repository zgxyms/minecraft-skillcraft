package skillcraft.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Skillcraft;

@Mixin(LivingEntity.class)
abstract class LivingMixin {
    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void skillcraft$immunity(net.minecraft.world.effect.MobEffectInstance effect,
                                     CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof ServerPlayer player && skillcraft.Immunity.blocks(player, effect.getEffect())) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
    private void skillcraft$revive(DamageSource source, CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof ServerPlayer player && Skillcraft.revive(player)) {
            result.setReturnValue(true);
        }
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void skillcraft$skipNativeHitAfterRevival(ServerLevel level, DamageSource source, float amount,
                                                      CallbackInfoReturnable<Boolean> result) {
        if (skillcraft.ProjectileInstantKill.suppresses((LivingEntity) (Object) this, source)) {
            result.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, index = 3)
    private float skillcraft$incomingDamage(float damage, ServerLevel level, DamageSource source, float original) {
        return Skillcraft.scaleDamage(Skillcraft.projectileDamage(damage, source), source);
    }
}

