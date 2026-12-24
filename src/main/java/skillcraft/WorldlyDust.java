package skillcraft;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

final class WorldlyDust extends Item {
    private static final int[] COLORS = {0x56F0E0, 0xC984FF, 0xFFC960};

    WorldlyDust(Properties properties) {
        super(properties);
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
    }
}
