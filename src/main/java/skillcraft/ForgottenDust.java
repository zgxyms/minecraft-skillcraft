package skillcraft;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

final class ForgottenDust extends DustUse {
    private static final int[] COLORS = {0xF4F5FD, 0xEE315E, 0x7650A5};

    ForgottenDust(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (DustFlight.erasingChord(player)) return InteractionResult.PASS;
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack item, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        long elapsed = System.currentTimeMillis() % 5400;
        int step = (int) (elapsed / 1800);
        float blend = (elapsed % 1800) / 1800f;
        int first = COLORS[step];
        int next = COLORS[(step + 1) % COLORS.length];
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (first >> shift) & 255;
            int b = (next >> shift) & 255;
            rgb |= Math.round(a + (b - a) * blend) << shift;
        }
        lines.accept(Component.literal("汝掌遗世尘，万象了无痕").withColor(rgb));
        lines.accept(Component.translatable("tooltip.skillcraft.worldly_dust.use").withColor(0xAAAAAA));
        lines.accept(Component.translatable("tooltip.skillcraft.forgotten_dust.erase").withColor(0xAAAAAA));
    }
}
