package skillcraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import skillcraft.SkillFlight;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class SkillFlightMovementMixin {
    @Shadow public ServerPlayer player;

    @ModifyConstant(method = "handleMovePlayer", constant = @Constant(floatValue = 300f))
    private float skillcraft$flightMovementBudget(float base) {
        int multiplier = SkillFlight.multiplier(player);
        return base * multiplier * multiplier;
    }
}
