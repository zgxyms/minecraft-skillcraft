package skillcraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.SavageImpact;

@Mixin(Entity.class)
abstract class SavageImpactMixin {
    @Inject(method = "move", at = @At("HEAD"))
    private void skillcraft$breakImpactBlocks(MoverType type, Vec3 movement, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) SavageImpact.move(player, movement);
    }
}
