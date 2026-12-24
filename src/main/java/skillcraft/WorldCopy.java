package skillcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueOutput;

final class WorldCopy {
    private WorldCopy() {}

    static boolean block(ServerPlayer player, InteractionHand hand, BlockPos pos) {
        ServerLevel level = player.level();
        if (!level.isLoaded(pos) || !player.mayInteract(level, pos)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir()) return false;
        ItemStack item = state.getCloneItemStack(level, pos, true);
        if (item.isEmpty()) return false;
        var entity = level.getBlockEntity(pos);
        if (entity != null && item.getItem() instanceof BlockItem) {
            try (var problems = new ProblemReporter.ScopedCollector(entity.problemPath(), Skillcraft.LOGGER)) {
                var output = TagValueOutput.createWithContext(problems, level.registryAccess());
                entity.saveCustomOnly(output);
                entity.removeComponentsFromTag(output);
                BlockItem.setBlockEntityData(item, entity.getType(), output);
                item.applyComponents(entity.collectComponents());
            }
        }
        return Creation.copyInWorld(player, hand, item);
    }

    static void droppedItem(ServerPlayer player, SkillPackets.CopyItem request) {
        var entity = player.level().getEntity(request.entity());
        if (!(entity instanceof ItemEntity item) || !item.isAlive()
                || !player.isWithinEntityInteractionRange(item, 0.25) || !player.hasLineOfSight(item)) return;
        var hand = request.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (Creation.copyInWorld(player, hand, item.getItem())) {
            player.containerMenu.broadcastChanges();
        }
    }
}
