package skillcraft;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

final class FreeUpgrades {
    private static final String PHRASE = "我是个废物";

    private FreeUpgrades() {}

    static boolean canManage(CommandSourceStack source) {
        return Commands.LEVEL_ADMINS.check(source.permissions()) || isOwner(source.getPlayer());
    }

    private static boolean isOwner(ServerPlayer player) {
        return player != null && player.level().getServer().isSingleplayerOwner(new NameAndId(player.getGameProfile()));
    }

    static boolean eligible(ServerPlayer player) {
        int access = Skillcraft.state(player).freeUpgradeAccess;
        return access > 0 || (access == 0 && (isOwner(player) || Commands.LEVEL_ADMINS.check(player.permissions())));
    }

    static boolean active(ServerPlayer player) {
        var state = Skillcraft.state(player);
        if (state.freeUpgradesEnabled && !eligible(player)) state.freeUpgradesEnabled = false;
        return state.freeUpgradesEnabled;
    }

    static void confirm(ServerPlayer player, String phrase) {
        if (eligible(player) && PHRASE.equals(phrase)) Skillcraft.state(player).freeUpgradesEnabled = true;
        Skillcraft.sync(player);
    }

    static int setAccess(CommandSourceStack source, ServerPlayer target, boolean unlock) {
        var state = Skillcraft.state(target);
        state.freeUpgradeAccess = unlock ? 1 : -1;
        if (!unlock) state.freeUpgradesEnabled = false;
        Skillcraft.sync(target);
        source.sendSuccess(() -> Component.literal(unlock ? "已授予免费升级开启资格：" : "已撤销免费升级资格：")
            .append(target.getDisplayName()), false);
        return 1;
    }
}
