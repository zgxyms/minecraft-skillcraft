package skillcraft;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class HeatRayHud {
    private static final double RADIUS = 4.6;
    private static final int ARC_BOUNDS = 6;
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

    public static boolean isVisible() {
        var client = Minecraft.getInstance();
        return visible && System.nanoTime() - receivedAt < EXPIRY_NANOS && SkillBindings.heatRayHeld(client)
            && client.options.getCameraType().isFirstPerson();
    }

    private static void render(GuiGraphicsExtractor graphics) {
        if (!isVisible()) return;
        double remaining = fractionAt(System.nanoTime());
        int centerX = graphics.guiWidth() / 2;
        int topY = graphics.guiHeight() / 2 + 8;
        for (ArcPixel pixel : ARC) {
            double lit = remaining == 0 || remaining == 1 ? remaining
                : Math.clamp(0.5 + (remaining - pixel.progress()) * Math.PI * RADIUS, 0, 1);
            int alpha = (int) (pixel.coverage() * (222 + 33 * lit));
            int gray = (int) (21 + 234 * lit);
            int color = alpha << 24 | gray * 0x010101;
            int x = centerX + pixel.x();
            int y = topY + pixel.y();
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static List<ArcPixel> arcPixels() {
        var pixels = new ArrayList<ArcPixel>();
        for (int y = 0; y < ARC_BOUNDS; y++) {
            for (int x = -ARC_BOUNDS; x < ARC_BOUNDS; x++) {
                double px = x + 0.5;
                double py = y + 0.5;
                double coverage = Math.clamp(1.08 - Math.abs(Math.hypot(px, py) - RADIUS), 0, 1);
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
