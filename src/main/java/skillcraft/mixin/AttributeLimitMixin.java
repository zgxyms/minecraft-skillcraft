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
            : type.equals(Attributes.ATTACK_DAMAGE) ? SkillAttributes.STRENGTH
            : type.equals(Attributes.ENTITY_INTERACTION_RANGE) ? SkillAttributes.ENTITY_REACH
            : type.equals(Attributes.BLOCK_INTERACTION_RANGE) ? SkillAttributes.BLOCK_REACH : null;
        var contribution = id == null ? null : instance.getModifier(id);
        var life = type.equals(Attributes.MAX_HEALTH) ? instance.getModifier(SkillAttributes.LIFE_MULTIPLIER) : null;
        double factor = life == null ? 1 : 1 + life.amount();
        double base = value / factor;
        if (attribute instanceof RangedAttribute range && contribution != null
                && contribution.amount() > 0 && base > range.getMaxValue()) {
            base = Math.min(base, range.getMaxValue() + contribution.amount());
        } else {
            base = attribute.sanitizeValue(base);
        }
        return Math.min(Float.MAX_VALUE, base * factor);
    }
}
