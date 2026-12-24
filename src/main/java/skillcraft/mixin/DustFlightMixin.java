package skillcraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Abilities;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.DustFlight;

@Mixin(Player.class)
abstract class DustFlightMixin {
    @Unique private boolean skillcraft$gaveFlight;
    @Unique private boolean skillcraft$forcedPhaseFlight;

    @Inject(method = "tick", at = @At(value = "FIELD",
        target = "Lnet/minecraft/world/entity/player/Player;noPhysics:Z", shift = At.Shift.AFTER))
    private void skillcraft$handFlight(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (!(player instanceof ServerPlayer) && !player.isLocalPlayer()) return;
        boolean phase = DustFlight.phase(player);
        if (phase) {
            player.noPhysics = true;
            player.setOnGround(false);
        }
        var abilities = player.getAbilities();
        boolean oldMayfly = abilities.mayfly;
        boolean oldFlying = abilities.flying;
        if (DustFlight.flight(player) && !abilities.mayfly) {
            abilities.mayfly = true;
            skillcraft$gaveFlight = true;
        } else if (!DustFlight.flight(player) && skillcraft$gaveFlight) {
            skillcraft$gaveFlight = false;
            if (!player.isCreative() && !player.isSpectator()) {
                abilities.mayfly = false;
                abilities.flying = false;
            }
        }
        if (phase) {
            if (!abilities.flying) {
                abilities.flying = true;
                skillcraft$forcedPhaseFlight = true;
            }
        } else if (skillcraft$forcedPhaseFlight) {
            skillcraft$forcedPhaseFlight = false;
            if (!player.isSpectator()) abilities.flying = false;
        }
        if (player instanceof ServerPlayer server && (oldMayfly != abilities.mayfly || oldFlying != abilities.flying)) {
            server.onUpdateAbilities();
        }
    }

    @Redirect(method = "addAdditionalSaveData", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Abilities;pack()Lnet/minecraft/world/entity/player/Abilities$Packed;"))
    private Abilities.Packed skillcraft$saveNativeAbilities(Abilities abilities) {
        var packed = abilities.pack();
        Player player = (Player) (Object) this;
        boolean temporaryPermission = skillcraft$gaveFlight && !player.isCreative() && !player.isSpectator();
        if (!temporaryPermission && !skillcraft$forcedPhaseFlight) return packed;
        return new Abilities.Packed(packed.invulnerable(),
            packed.flying() && !temporaryPermission && !skillcraft$forcedPhaseFlight,
            packed.mayFly() && !temporaryPermission, packed.instabuild(), packed.mayBuild(),
            packed.flyingSpeed(), packed.walkingSpeed());
    }

    @Inject(method = "travel", at = @At("HEAD"))
    private void skillcraft$holdAltitude(Vec3 input, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (DustFlight.phase(player) && DustFlight.erasingChord(player)) {
            var velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, 0, velocity.z);
        }
    }
}



