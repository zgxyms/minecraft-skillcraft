package skillcraft.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Immunity;

@Mixin(LavaFogEnvironment.class)
abstract class LavaVisionMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private void skillcraft$clearLavaFog(FogData fog, Camera camera, ClientLevel level,
                                        float viewDistance, DeltaTracker delta, CallbackInfo ci) {
        if (!(camera.entity() instanceof Player player) || !Immunity.LAVA_VISION.protects(player)) return;
        fog.environmentalStart = viewDistance * 0.75f;
        fog.environmentalEnd = viewDistance;
        fog.skyEnd = viewDistance;
        fog.cloudEnd = viewDistance;
    }
}
