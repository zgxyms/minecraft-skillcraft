package skillcraft;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

final class HeatRayHud {
    private static final int RADIUS = 19;
    private static final long TICK_NANOS = 50_000_000L;
    private static final long EXPIRY_NANOS = 6 * TICK_NANOS;
    private static final List<ArcPixel> ARC = arcPixels();
    private static long receivedAt;
    private static double start;
    private static double target;
    private static boolean visible;

    private HeatRayHud() {}

    static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
            Identifier.fromNamespaceAndPath("skillcraft", "heat_ray_charge"), (graphics, delta) -> render(graphics));
    }

    static void receive(Minecraft client, SkillPackets.RayCharge packet) {
        if (!SkillBindings.heatRayHeld(client)) return;
        long now = System.nanoTime();
        double fraction = packet.capacity() > 0
            ? Math.clamp((double) packet.remaining() / packet.capacity(), 0, 1) : 0;
        start = visible && now - receivedAt < EXPIRY_NANOS ? fractionAt(now) : fraction;
        target = fraction;
        receivedAt = now;
        visible = true;
    }

    static void clear() {
        visible = false;
    }

    private static double fractionAt(long now) {
        double blend = Math.clamp((double) (now - receivedAt) / TICK_NANOS, 0, 1);
        return start + (target - start) * blend;
    }

    private static void render(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        long now = System.nanoTime();
        if (!visible || now - receivedAt >= EXPIRY_NANOS || !SkillBindings.heatRayHeld(client)
                || !client.options.getCameraType().isFirstPerson()) return;
        double remaining = fractionAt(now);
        int centerX = graphics.guiWidth() / 2;
        int topY = graphics.guiHeight() / 2 + 11;
        for (ArcPixel pixel : ARC) {
            double lit = remaining == 0 ? 0 : Math.clamp(0.5 + (remaining - pixel.progress()) * Math.PI * RADIUS, 0, 1);
            int alpha = (int) (pixel.coverage() * (70 + 175 * lit));
            int red = (int) (117 + 138 * lit);
            int green = (int) (76 + 112 * lit);
            int blue = (int) (68 + 15 * lit);
            int color = alpha << 24 | red << 16 | green << 8 | blue;
            int x = centerX + pixel.x();
            int y = topY + pixel.y();
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static List<ArcPixel> arcPixels() {
        var pixels = new ArrayList<ArcPixel>();
        for (int y = 0; y <= RADIUS + 2; y++) {
            for (int x = -RADIUS - 2; x <= RADIUS + 1; x++) {
                double px = x + 0.5;
                double py = y + 0.5;
                double coverage = Math.clamp(1.7 - Math.abs(Math.hypot(px, py) - RADIUS), 0, 1);
                if (coverage > 0) {
                    double progress = 1 - Math.atan2(py, px) / Math.PI;
                    pixels.add(new ArcPixel(x, y, progress, coverage));
                }
            }
        }
        return List.copyOf(pixels);
    }

    private record ArcPixel(int x, int y, double progress, double coverage) {}
}
