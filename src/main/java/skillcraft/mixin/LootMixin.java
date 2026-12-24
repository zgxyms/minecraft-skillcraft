package skillcraft.mixin;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import skillcraft.Skill;
import skillcraft.Skillcraft;

@Mixin(EnchantmentHelper.class)
abstract class LootMixin {
    @Inject(method = "getEnchantmentLevel", at = @At("RETURN"), cancellable = true)
    private static void skillcraft$looting(Holder<Enchantment> enchantment, LivingEntity entity,
                                         CallbackInfoReturnable<Integer> result) {
        if (enchantment.is(Enchantments.LOOTING) && entity instanceof ServerPlayer player) {
            result.setReturnValue(Skillcraft.combineEnchantment(Skillcraft.state(player).active(Skill.LOOTING), result.getReturnValueI()));
        }
    }
}

