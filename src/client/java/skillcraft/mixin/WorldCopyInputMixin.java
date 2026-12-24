package skillcraft.mixin;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Creation;
import skillcraft.SkillPackets;

@Mixin(Minecraft.class)
abstract class WorldCopyInputMixin {
    @Shadow public LocalPlayer player;
    @Shadow public HitResult hitResult;
    @Shadow private int rightClickDelay;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void skillcraft$copyDroppedItem(CallbackInfo ci) {
        if (player == null || player.isSpectator() || player.isHandsBusy() || !player.isShiftKeyDown()
                || !ClientPlayNetworking.canSend(SkillPackets.CopyItem.TYPE)) return;

        InteractionHand hand;
        if (player.getMainHandItem().is(Creation.dust)) hand = InteractionHand.MAIN_HAND;
        else if (player.getOffhandItem().is(Creation.dust)) hand = InteractionHand.OFF_HAND;
        else return;

        var eye = player.getEyePosition();
        double distance = player.entityInteractionRange();
        double limit = distance * distance;
        if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
            limit = Math.min(limit, eye.distanceToSqr(hitResult.getLocation()));
        }
        var delta = player.getViewVector(1).scale(distance);
        var hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(delta),
            player.getBoundingBox().expandTowards(delta).inflate(0.5),
            entity -> entity instanceof ItemEntity && entity.isAlive(), limit);
        if (hit == null) return;

        rightClickDelay = 4;
        ClientPlayNetworking.send(new SkillPackets.CopyItem(hit.getEntity().getId(), hand == InteractionHand.OFF_HAND));
        player.swing(hand);
        ci.cancel();
    }
}
