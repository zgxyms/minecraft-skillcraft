package skillcraft.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import skillcraft.DustFlight;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Excavation;
import skillcraft.Immunity;
import skillcraft.Skillcraft;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import net.minecraft.world.item.ItemStack;


@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void skillcraft$fall(ServerLevel level, DamageSource source, float damage,
                                 CallbackInfoReturnable<Boolean> result) {
        if ((Object) this instanceof ServerPlayer player
                && ((source.is(DamageTypeTags.IS_FALL) && Immunity.FALL.protects(player))
                    || (source.is(DamageTypeTags.IS_FIRE) && Immunity.FIRE.protects(player))
                    || (source.is(DamageTypeTags.IS_FREEZING) && Immunity.FREEZING.protects(player))
                    || skillcraft.LifeBuffer.immune(player)
                    || (DustFlight.invulnerable(player) && !source.is(DamageTypes.GENERIC_KILL)))) {
            result.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "actuallyHurt", at = @At(value = "STORE", ordinal = 1), index = 3)
    private float skillcraft$reduceBeforeAbsorption(float amount) {
        return (Object) this instanceof ServerPlayer player ? Skillcraft.reduceDamage(player, amount) : amount;
    }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "actuallyHurt", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"), index = 0)
    private float skillcraft$bufferHealth(float health) {
        return (Object) this instanceof ServerPlayer player ? skillcraft.LifeBuffer.protect(player, health) : health;
    }

    @Redirect(method = "getDestroySpeed", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F"))
    private float skillcraft$virtualSpeed(ItemStack held, BlockState block) {
        ItemStack tool = Excavation.virtualTool((Player) (Object) this, block);
        return Math.max(held.getDestroySpeed(block), tool.getDestroySpeed(block));
    }

    @Inject(method = "hasCorrectToolForDrops", at = @At("RETURN"), cancellable = true)
    private void skillcraft$virtualHarvest(BlockState block, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && Excavation.virtualTool((Player) (Object) this, block).isCorrectToolForDrops(block)) {
            result.setReturnValue(true);
        }
    }

    @Redirect(method = "getDestroySpeed", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;isEyeInFluid(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean skillcraft$water(Player player, net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> tag) {
        return !Immunity.WATER_MINING.protects(player) && player.isEyeInFluid(tag);
    }

    @Redirect(method = "getDestroySpeed", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;onGround()Z"))
    private boolean skillcraft$air(Player player) {
        return Immunity.AIR_MINING.protects(player) || player.onGround();
    }
}









