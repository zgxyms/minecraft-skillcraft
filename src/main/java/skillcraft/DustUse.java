package skillcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

final class DustUse {
    private DustUse() {}

    static InteractionResult redeem(Item item, Player player, InteractionHand hand) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            var stack = player.getItemInHand(hand);
            if (!stack.is(item)) return InteractionResult.FAIL;
            stack.shrink(1);
            if (Experience.balance(server) < Integer.MAX_VALUE) server.giveExperiencePoints(1);
            Skillcraft.sync(server);
        }
        return InteractionResult.SUCCESS;
    }
}
