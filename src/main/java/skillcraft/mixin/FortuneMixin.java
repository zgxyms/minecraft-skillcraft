package skillcraft.mixin;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.MiningMode;
import skillcraft.Skill;
import skillcraft.Skillcraft;

@Mixin(ApplyBonusCount.class)
abstract class FortuneMixin {
    @Redirect(method = "run", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/core/Holder;Lnet/minecraft/world/item/ItemInstance;)I"))
    private int skillcraft$fortune(Holder<Enchantment> enchantment, ItemInstance tool,
                                   ItemStack drop, LootContext context) {
        int vanilla = EnchantmentHelper.getItemEnchantmentLevel(enchantment, tool);
        if (enchantment.is(Enchantments.FORTUNE)
                && context.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player) {
            if (MiningMode.active(player) == 2) return 0;
            return Skillcraft.combineEnchantment(Skillcraft.state(player).active(Skill.FORTUNE), vanilla);
        }
        return vanilla;
    }
}

