package skillcraft.mixin;

import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Creation;

@Mixin(CraftingMenu.class)
abstract class CraftingMixin {
    @Inject(method = "slotChangedCraftingGrid", at = @At("HEAD"), cancellable = true)
    private static void skillcraft$preview(AbstractContainerMenu menu, ServerLevel level, Player player,
            CraftingContainer grid, ResultContainer result, RecipeHolder<CraftingRecipe> recipe, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(menu instanceof AbstractCraftingMenu crafting)) return;
        ItemStack preview = Creation.preview(crafting, serverPlayer);
        if (preview.isEmpty() && Creation.erasureCatalyst(crafting, serverPlayer) == null) return;
        result.setItem(0, preview);
        menu.setRemoteSlot(0, preview);
        serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId, menu.incrementStateId(), 0, preview));
        ci.cancel();
    }
}
