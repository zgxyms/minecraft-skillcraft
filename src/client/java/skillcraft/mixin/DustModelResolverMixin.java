package skillcraft.mixin;

import skillcraft.DustRenderState;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Creation;

@Mixin(ItemModelResolver.class)
abstract class DustModelResolverMixin {
    @Inject(method = "appendItemLayers", at = @At("TAIL"))
    private void skillcraft$markDust(ItemStackRenderState state, ItemStack stack, ItemDisplayContext display,
                                    Level level, ItemOwner owner, int seed, CallbackInfo ci) {
        if (stack.is(Creation.dust)) ((DustRenderState) state).skillcraft$enableFullBrightness();
    }
}

