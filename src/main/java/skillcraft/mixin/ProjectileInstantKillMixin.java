package skillcraft.mixin;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.ProjectileInstantKill;

@Mixin(Projectile.class)
abstract class ProjectileInstantKillMixin {
    @Shadow protected abstract void onHit(HitResult hit);

    @Redirect(method = "hitTargetOrDeflectSelf", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/projectile/Projectile;onHit(Lnet/minecraft/world/phys/HitResult;)V"))
    private void skillcraft$instantKillOnEntityHit(Projectile projectile, HitResult hit) {
        if (hit instanceof EntityHitResult entityHit
                && ProjectileInstantKill.apply(projectile, entityHit.getEntity()) && entityHit.getEntity().isAlive()) {
            ProjectileInstantKill.guardNativeImpact(projectile, entityHit.getEntity(), () -> onHit(hit));
        } else {
            onHit(hit);
        }
    }
}
