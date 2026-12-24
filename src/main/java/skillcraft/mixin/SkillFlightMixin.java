package skillcraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.SkillFlight;

@Mixin(LivingEntity.class)
abstract class SkillFlightMixin implements SkillFlight.Glider {
    @Unique private boolean skillcraft$skillGliding;

    @Override
    public boolean skillcraft$isSkillGliding() {
        return skillcraft$skillGliding;
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void skillcraft$updateGlide(CallbackInfo ci) {
        if (!((Object) this instanceof Player player)) return;
        if (SkillFlight.wantsFlight(player)) {
            skillcraft$skillGliding = true;
            if (!player.isFallFlying()) player.startFallFlying();
        } else if (skillcraft$skillGliding) {
            skillcraft$skillGliding = false;
            player.stopFallFlying();
        }
    }

    @Inject(method = "updateFallFlying", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;canGlide()Z"), cancellable = true)
    private void skillcraft$keepGlidingWithoutEquipment(CallbackInfo ci) {
        if (skillcraft$skillGliding) ci.cancel();
    }

    @ModifyArg(method = "travelFallFlying", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"), index = 1)
    private Vec3 skillcraft$scaleTravel(Vec3 movement) {
        if ((Object) this instanceof Player player && skillcraft$skillGliding) {
            return movement.scale(SkillFlight.multiplier(player));
        }
        return movement;
    }
}
