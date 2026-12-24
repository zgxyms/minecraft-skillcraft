package skillcraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Experience;
import skillcraft.Skill;
import skillcraft.SkillState;
import skillcraft.SkillAttributes;
import skillcraft.Skillcraft;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin implements SkillState.Owner {
    @Unique private final SkillState skillcraft$state = new SkillState();

    @Override
    public SkillState skillcraft$getState() {
        return skillcraft$state;
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void skillcraft$load(ValueInput data, CallbackInfo ci) {
        skillcraft$state.load(data);
        ServerPlayer player = (ServerPlayer) (Object) this;
        SkillAttributes.apply(player);
        player.setHealth(data.getFloatOr("Health", player.getHealth()));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void skillcraft$save(ValueOutput data, CallbackInfo ci) {
        skillcraft$state.save(data);
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void skillcraft$copy(ServerPlayer old, boolean alive, CallbackInfo ci) {
        skillcraft$state.copyFrom(Skillcraft.state(old));
        SkillAttributes.apply((ServerPlayer) (Object) this);
        Skillcraft.sync((ServerPlayer) (Object) this);
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "drop(Z)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private net.minecraft.world.entity.item.ItemEntity skillcraft$hotbarThrow(ServerPlayer player,
            net.minecraft.world.item.ItemStack stack, boolean randomDirection, boolean keepThrower) {
        return skillcraft.DropMultiplier.throwItem(player, stack, randomDirection, keepThrower);
    }

    @Inject(method = "giveExperiencePoints", at = @At("HEAD"), cancellable = true)
    private void skillcraft$multiplyExperience(int points, CallbackInfo ci) {
        int level = skillcraft$state.active(Skill.EXPERIENCE);
        if (points <= 0 || level == 0) return;
        ServerPlayer player = (ServerPlayer) (Object) this;
        int balance = Experience.balance(player);
        long gain = (long) points << level;
        int newBalance = (int) Math.min(Integer.MAX_VALUE, balance + gain);
        player.increaseScore(newBalance - balance);
        Experience.setBalance(player, newBalance);
        ci.cancel();
    }
}

