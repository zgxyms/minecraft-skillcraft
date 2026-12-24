package skillcraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.DropMultiplier;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeDropMixin {
    @Redirect(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity skillcraft$creativeThrow(ServerPlayer player, ItemStack item, boolean keepThrower) {
        return DropMultiplier.throwItem(player, item, false, keepThrower);
    }
}
