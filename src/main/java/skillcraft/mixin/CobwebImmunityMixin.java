package skillcraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Immunity;

@Mixin(Entity.class)
abstract class CobwebImmunityMixin {
    @Unique private double skillcraft$cobwebFallMultiplier;

    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void skillcraft$weaveFreely(BlockState block, Vec3 scale, CallbackInfo ci) {
        if (block.is(Blocks.COBWEB) && (Object) this instanceof Player player
                && Immunity.WEAVING.protects(player)) {
            skillcraft$cobwebFallMultiplier = scale.y;
            player.resetFallDistance();
            ci.cancel();
        }
    }

    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 skillcraft$slowOnlyPassiveFalling(Vec3 movement, MoverType type, Vec3 originalMovement) {
        if (skillcraft$cobwebFallMultiplier == 0 || type == MoverType.PISTON) return movement;
        double multiplier = skillcraft$cobwebFallMultiplier;
        skillcraft$cobwebFallMultiplier = 0;
        if (movement.y >= 0 || !((Object) this instanceof Player player)
                || !Immunity.WEAVING.protects(player)) return movement;
        boolean descending = player instanceof ServerPlayer server
            ? server.getLastClientInput().shift() || server.isShiftKeyDown() : player.isShiftKeyDown();
        if (descending) return movement;

        Vec3 velocity = player.getDeltaMovement();
        if (velocity.y < 0) player.setDeltaMovement(velocity.x, 0, velocity.z);
        return new Vec3(movement.x, movement.y * multiplier, movement.z);
    }
}
