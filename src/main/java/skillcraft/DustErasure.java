package skillcraft;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GameMasterBlock;

final class DustErasure {
    private static final Set<String> ADMIN_BLOCKS = Set.of("barrier", "light", "structure_void",
        "command_block", "chain_command_block", "repeating_command_block", "structure_block", "jigsaw",
        "test_block", "test_instance_block");

    private DustErasure() {}

    static void handle(ServerPlayer player, SkillPackets.EraseTarget request) {
        if (!DustFlight.canErase(player) || player.isSpectator() || !DustFlight.erasingChord(player)) return;
        var catalyst = player.getMainHandItem();
        boolean erased = request.block() ? block(player, BlockPos.of(request.target())) : entity(player, (int) request.target());
        if (!erased) return;
        player.setItemInHand(InteractionHand.MAIN_HAND, catalyst.copyWithCount(catalyst.getCount() - 1));
        player.containerMenu.broadcastChanges();
    }

    private static boolean block(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        if (!level.isLoaded(pos) || !player.isWithinBlockInteractionRange(pos, 0.5) || !player.mayInteract(level, pos)) return false;
        var state = level.getBlockState(pos);
        var block = state.getBlock();
        var key = BuiltInRegistries.BLOCK.getKey(block);
        if (state.isAir() || block instanceof GameMasterBlock
                || (key.getNamespace().equals("minecraft") && ADMIN_BLOCKS.contains(key.getPath()))) return false;
        return level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static boolean entity(ServerPlayer player, int id) {
        var target = player.level().getEntity(id);
        if (target == null || target == player || !target.isAlive()
                || !player.isWithinEntityInteractionRange(target, 0.5) || !player.hasLineOfSight(target)) return false;
        if (target instanceof ServerPlayer victim) {
            if (!Skillcraft.revive(victim)) {
                victim.setLastHurtByPlayer(player, 100);
                victim.setHealth(0);
                victim.die(player.damageSources().playerAttack(player));
            }
        } else {
            target.discard();
        }
        return true;
    }
}
