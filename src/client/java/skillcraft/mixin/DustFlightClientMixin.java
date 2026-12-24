package skillcraft.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import skillcraft.DustFlight;

@Mixin(LocalPlayer.class)
abstract class DustFlightClientMixin implements DustFlight.LocalKeys {
    @Override
    public boolean skillcraft$eraseKeys() {
        var keys = ((LocalPlayer) (Object) this).input.keyPresses;
        return keys.shift() && keys.jump();
    }
}
