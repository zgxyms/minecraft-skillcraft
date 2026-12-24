package skillcraft.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.SkillAttributes;

@Mixin(AttributeInstance.class)
abstract class AttributeLimitMixin {
    @Redirect(method = "calculateValue", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/ai/attributes/Attribute;sanitizeValue(D)D"))
    private double skillcraft$includeSkillCapacity(Attribute attribute, double value) {
        AttributeInstance instance = (AttributeInstance) (Object) this;
        Holder<Attribute> type = instance.getAttribute();
        var id = type.equals(Attributes.MAX_HEALTH) ? SkillAttributes.HEALTH
            : type.equals(Attributes.ATTACK_DAMAGE) ? SkillAttributes.STRENGTH : null;
        var contribution = id == null ? null : instance.getModifier(id);
        if (attribute instanceof RangedAttribute range && contribution != null
                && contribution.amount() > 0 && value > range.getMaxValue()) {
            return Math.min(value, range.getMaxValue() + contribution.amount());
        }
        return attribute.sanitizeValue(value);
    }
}
