package skillcraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Creation;

@Mixin(AbstractContainerMenu.class)
abstract class ContainerMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void skillcraft$collect(int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
        if (slot != 0 || !((Object) this instanceof AbstractCraftingMenu menu)) return;
        if (player instanceof ServerPlayer serverPlayer && Creation.erasureCatalyst(menu, serverPlayer) != null) {
            if ((input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) && (button == 0 || button == 1)) {
                Creation.eraseGrid(menu, serverPlayer);
            }
            menu.broadcastFullState();
            ci.cancel();
            return;
        }
        if (!menu.getResultSlot().getItem().has(Creation.previewCount)) return;
        if (player instanceof ServerPlayer serverPlayer) {
            if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) {
                Creation.collect(menu, serverPlayer, input == ContainerInput.QUICK_MOVE);
            }
            menu.broadcastFullState();
        }
        ci.cancel();
    }
}

