package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public enum DustAccess {
    WORLDLY("worldly_dust"), OTHERWORLDLY("otherworldly_dust");

    public static final int WHOLE = 1;
    public static final int FLIGHT = 2;
    public static final int INVULNERABILITY = 4;
    public static final int ACTION = 8;
    static int clientLocks;
    final String id;

    DustAccess(String id) {
        this.id = id;
    }

    public boolean allowed(Player player, int ability) {
        int locks = player instanceof ServerPlayer server ? Skillcraft.state(server).dustLocks : clientLocks;
        return (locks & ((WHOLE | ability) << shift())) == 0;
    }

    void setLocked(SkillState state, int ability, boolean lock) {
        int bits = (!lock && ability == WHOLE ? 15 : ability) << shift();
        if (lock) state.dustLocks |= bits;
        else state.dustLocks &= ~bits;
    }

    private int shift() {
        return ordinal() * 4;
    }
}
