package skillcraft.mixin;

import java.util.function.Consumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.MiningMode;

@Mixin(LivingEntity.class)
abstract class SmeltMobMixin {
    @Redirect(method = "dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;ZLnet/minecraft/resources/ResourceKey;)V",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;ZLnet/minecraft/resources/ResourceKey;Ljava/util/function/Consumer;)V"))
    private void skillcraft$smelt(LivingEntity mob, ServerLevel level, DamageSource source, boolean credited,
                                  ResourceKey<LootTable> table, Consumer<ItemStack> output) {
        if (source.getEntity() instanceof ServerPlayer player && MiningMode.active(player) == 1) {
            double[] experience = {0};
            mob.dropFromLootTable(level, source, credited, table,
                item -> experience[0] += MiningMode.smelt(level, item, output));
            MiningMode.spawnSmeltingExperience(level, mob.position(), experience[0]);
        } else {
            mob.dropFromLootTable(level, source, credited, table, output);
        }
    }
}
