package skillcraft.mixin;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.level.gamerules.GameRules;
import skillcraft.MiningMode;

@Mixin(Block.class)
abstract class MiningDropsMixin {
    @Redirect(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"))
    private static List<ItemStack> skillcraft$applyMode(BlockState state, ServerLevel level, BlockPos pos,
            BlockEntity blockEntity, Entity miner, ItemInstance tool) {
        var original = Block.getDrops(state, level, pos, blockEntity, miner, tool);
        if (!(miner instanceof ServerPlayer player) || !level.getGameRules().get(GameRules.BLOCK_DROPS)) return original;
        if (skillcraft.SavageImpact.breaking(player, pos)) return original;
        int mode = MiningMode.active(player);
        if (mode == 0) return original;
        List<ItemStack> drops = new ArrayList<>();
        double experience = 0;
        for (var stack : original) {
            if (mode == 1) experience += MiningMode.smelt(level, stack, drops::add);
            else MiningMode.silkDrop(player, player.getMainHandItem(), stack, drops::add);
        }
        MiningMode.spawnSmeltingExperience(level, Vec3.atCenterOf(pos), experience);
        return drops;
    }
}
