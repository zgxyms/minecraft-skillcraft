package skillcraft.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import skillcraft.Disguise;

@Mixin(HurtByTargetGoal.class)
abstract class DisguiseRetaliationMixin extends TargetGoal {
    private DisguiseRetaliationMixin(net.minecraft.world.entity.Mob mob, boolean mustSee) {
        super(mob, mustSee);
    }

    @Redirect(method = "canUse", at = @At(value = "INVOKE", target = "Ljava/lang/Class;isAssignableFrom(Ljava/lang/Class;)Z"))
    private boolean skillcraft$considerAttackerSameSpecies(Class<?> ignored, Class<?> original) {
        LivingEntity attacker = mob.getLastHurtByMob();
        return ignored.isAssignableFrom(Disguise.enabled(attacker) ? mob.getClass() : original);
    }
}
