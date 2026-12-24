package skillcraft.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.Creation;

@Mixin(AbstractContainerScreen.class)
abstract class CraftingScreenMixin {
    @Redirect(method = "extractSlot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
    private void skillcraft$count(GuiGraphicsExtractor graphics, Font font, ItemStack stack,
                                  int x, int y, String count) {
        Long amount = stack.get(Creation.previewCount);
        graphics.itemDecorations(font, stack, x, y, amount == null ? count : Long.toString(amount));
    }
}
