package skillcraft.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import skillcraft.Immunity;

@Mixin(Entity.class)
abstract class AirSupplyMixin {
    @ModifyVariable(method = "setAirSupply", at = @At("HEAD"), argsOnly = true)
    private int skillcraft$fullAir(int air) {
        if ((Object) this instanceof Player player && Immunity.BREATHING.protects(player)) {
            return player.getMaxAirSupply();
        }
        return air;
    }
}

