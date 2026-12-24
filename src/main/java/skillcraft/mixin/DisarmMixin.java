package skillcraft.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import skillcraft.Skill;
import skillcraft.Skillcraft;

@Mixin(Mob.class)
abstract class DisarmMixin {
    @Inject(method = "dropCustomDeathLoot", at = @At("HEAD"))
    private void skillcraft$dropWornEquipment(ServerLevel level, DamageSource source, boolean recentlyHit, CallbackInfo ci) {
        if (!(source.getEntity() instanceof ServerPlayer player) || Skillcraft.state(player).active(Skill.DISARM) == 0) return;
        var mob = (Mob) (Object) this;
        for (var slot : EquipmentSlot.VALUES) {
            ItemStack worn = mob.getItemBySlot(slot);
            if (!worn.isEmpty() && mob.spawnAtLocation(level, worn.copy()) != null) {
                mob.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
    }
}
