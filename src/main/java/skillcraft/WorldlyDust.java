package skillcraft;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.component.TooltipDisplay;

final class WorldlyDust extends Item {
    private static final int[] COLORS = {0x56F0E0, 0xC984FF, 0xFFC960};

    WorldlyDust(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isSpectator() || player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            ItemStack dust = player.getItemInHand(hand);
            int balance = Experience.balance(serverPlayer);
            if (!dust.is(this) || balance == Integer.MAX_VALUE) return InteractionResult.FAIL;
            dust.shrink(1);
            Experience.setBalance(serverPlayer, balance + 1);
            Skillcraft.sync(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isSpectator() || !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            return WorldCopy.block(serverPlayer, context.getHand(), context.getClickedPos())
                ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        return context.getLevel().getBlockState(context.getClickedPos()).isAir()
            ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack item, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        long elapsed = System.currentTimeMillis() % 5400;
        int step = (int) (elapsed / 1800);
        float blend = (elapsed % 1800) / 1800f;
        int start = COLORS[step];
        int end = COLORS[(step + 1) % COLORS.length];
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (start >> shift) & 255;
            int b = (end >> shift) & 255;
            color |= Math.round(a + (b - a) * blend) << shift;
        }
        lines.accept(Component.literal("汝掌尘埃物，浮世万千源").withColor(color));
        lines.accept(Component.translatable("tooltip.skillcraft.worldly_dust.use").withColor(0xAAAAAA));
        lines.accept(Component.translatable("tooltip.skillcraft.worldly_dust.copy").withColor(0xAAAAAA));
    }
}


