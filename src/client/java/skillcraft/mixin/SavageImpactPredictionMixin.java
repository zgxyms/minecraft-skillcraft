package skillcraft.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.SavageImpact;

@Mixin(Entity.class)
abstract class SavageImpactPredictionMixin {
    @Shadow
    private Vec3 collide(Vec3 movement) {
        throw new AssertionError();
    }

    @Redirect(method = "move", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 skillcraft$predictImpact(Entity entity, Vec3 movement) {
        if (entity instanceof Player player && player.level().isClientSide()) {
            return SavageImpact.predict(player, movement, () -> collide(movement));
        }
        return collide(movement);
    }
}
