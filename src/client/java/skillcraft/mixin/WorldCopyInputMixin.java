package skillcraft.mixin;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import skillcraft.DustFlight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Creation;
import skillcraft.SkillPackets;
import skillcraft.SkillFlight;

@Mixin(Minecraft.class)
abstract class WorldCopyInputMixin {
    @Shadow public LocalPlayer player;
    @Shadow public HitResult hitResult;
    @Shadow private int rightClickDelay;
    @Shadow @org.spongepowered.asm.mixin.Final public net.minecraft.client.Options options;
    @org.spongepowered.asm.mixin.Unique private boolean skillcraft$dustHeld;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void skillcraft$resetDustPress(CallbackInfo ci) {
        if (!options.keyUse.isDown()) skillcraft$dustHeld = false;
    }

    @Inject(method = "startUseItem", at = @At("RETURN"))
    private void skillcraft$trackDustPress(CallbackInfo ci) {
        if (player != null && player.isUsingItem()
                && (player.getUseItem().is(Creation.dust) || player.getUseItem().is(Creation.forgottenDust))) {
            skillcraft$dustHeld = options.keyUse.isDown();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void skillcraft$copyDroppedItem(CallbackInfo ci) {
        if (skillcraft$dustHeld && options.keyUse.isDown()) {
            ci.cancel();
            return;
        }
        if (player == null || player.isSpectator() || player.isHandsBusy()) return;
        if (DustFlight.canErase(player) && DustFlight.erasingChord(player)
                && ClientPlayNetworking.canSend(SkillPackets.EraseTarget.TYPE)) {
            skillcraft$erase();
            ci.cancel();
            return;
        }
        if (SkillFlight.canBoost(player) && ClientPlayNetworking.canSend(SkillPackets.Action.TYPE)) {
            rightClickDelay = 4;
            ClientPlayNetworking.send(new SkillPackets.Action(0, SkillPackets.Action.FLIGHT_BOOST));
            ci.cancel();
            return;
        }
        if (!player.isShiftKeyDown() || !ClientPlayNetworking.canSend(SkillPackets.CopyItem.TYPE)) return;

        InteractionHand hand;
        if (!Creation.canCopy(player)) return;
        if (player.getMainHandItem().is(Creation.dust)) hand = InteractionHand.MAIN_HAND;
        else if (player.getOffhandItem().is(Creation.dust)) hand = InteractionHand.OFF_HAND;
        else return;

        var hit = skillcraft$groundItemHit();
        if (hit == null) return;

        rightClickDelay = 4;
        ClientPlayNetworking.send(new SkillPackets.CopyItem(hit.getEntity().getId(), hand == InteractionHand.OFF_HAND));
        player.swing(hand);
        ci.cancel();
    }
    @org.spongepowered.asm.mixin.Unique
    private void skillcraft$erase() {
        rightClickDelay = 4;
        var droppedItem = skillcraft$groundItemHit();
        SkillPackets.EraseTarget target;
        if (droppedItem != null) target = new SkillPackets.EraseTarget(false, droppedItem.getEntity().getId());
        else if (hitResult instanceof EntityHitResult entity) target = new SkillPackets.EraseTarget(false, entity.getEntity().getId());
        else if (hitResult instanceof BlockHitResult block && hitResult.getType() == HitResult.Type.BLOCK) {
            target = new SkillPackets.EraseTarget(true, block.getBlockPos().asLong());
        } else return;
        ClientPlayNetworking.send(target);
        player.swing(InteractionHand.MAIN_HAND);
    }

    @org.spongepowered.asm.mixin.Unique
    private EntityHitResult skillcraft$groundItemHit() {
        var eye = player.getEyePosition();
        double distance = player.entityInteractionRange();
        double limit = distance * distance;
        if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
            limit = Math.min(limit, eye.distanceToSqr(hitResult.getLocation()));
        }
        var delta = player.getViewVector(1).scale(distance);
        return ProjectileUtil.getEntityHitResult(player, eye, eye.add(delta),
            player.getBoundingBox().expandTowards(delta).inflate(0.5),
            entity -> entity instanceof ItemEntity && entity.isAlive(), limit);
    }
}

