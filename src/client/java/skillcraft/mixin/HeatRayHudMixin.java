package skillcraft.mixin;

import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import skillcraft.HeatRayHud;

@Mixin(Hud.class)
abstract class HeatRayHudMixin {
    @Redirect(method = "extractCrosshair",
        slice = @Slice(from = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Options;attackIndicator()Lnet/minecraft/client/OptionInstance;")),
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 0))
    private Object skillcraft$hideOverlappingAttackIndicator(OptionInstance<AttackIndicatorStatus> option) {
        return HeatRayHud.isVisible() ? AttackIndicatorStatus.OFF : option.get();
    }
}
