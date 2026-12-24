package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class DustFlight {
    private DustFlight() {}

    public interface LocalKeys {
        boolean skillcraft$eraseKeys();
    }

    public static boolean phase(Player player) {
        return player.isAlive() && player.getMainHandItem().is(Creation.forgottenDust);
    }

    public static boolean flight(Player player) {
        return phase(player) || (player.isAlive() && player.getMainHandItem().is(Creation.dust));
    }

    public static boolean erasingChord(Player player) {
        if (player instanceof ServerPlayer server) {
            var input = server.getLastClientInput();
            return input.shift() && input.jump();
        }
        return player instanceof LocalKeys local && local.skillcraft$eraseKeys();
    }
}
