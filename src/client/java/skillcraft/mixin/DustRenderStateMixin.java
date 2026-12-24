package skillcraft.mixin;

import skillcraft.DustRenderState;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.class)
abstract class DustRenderStateMixin implements DustRenderState {
    @Unique private boolean skillcraft$fullBrightness;

    @Override
    public void skillcraft$enableFullBrightness() {
        skillcraft$fullBrightness = true;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void skillcraft$resetBrightness(CallbackInfo ci) {
        skillcraft$fullBrightness = false;
    }

    @ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true, index = 3)
    private int skillcraft$packedLight(int packedLight) {
        return skillcraft$fullBrightness ? 0xF000F0 : packedLight;
    }
}

