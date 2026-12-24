package skillcraft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

final class HeatRayRendering {
    private static final DustParticleOptions EMBER = new DustParticleOptions(0xFF5920, 0.65f);
    private static final Map<Integer, VisibleBeam> beams = new HashMap<>();
    private static ClientLevel world;

    private HeatRayRendering() {}

    private record VisibleBeam(SkillPackets.RayBeam packet, long expiry) {}

    static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(HeatRayRendering::render);
    }

    static void tick(ClientLevel level) {
        if (world != level) {
            world = level;
            beams.clear();
        }
        if (world != null) beams.values().removeIf(beam -> beam.expiry <= world.getGameTime());
    }

    static void removeOwn(Minecraft client) {
        if (client.player != null) beams.remove(client.player.getId());
    }

    static void receive(Minecraft client, SkillPackets.RayBeam packet) {
        if (client.level == null) return;
        if (client.player != null && packet.shooter() == client.player.getId()
                && !SkillBindings.heatRayHeld(client)) return;
        tick(client.level);
        beams.put(packet.shooter(), new VisibleBeam(packet, world.getGameTime() + 4));
        var random = world.getRandom();
        var direction = packet.end().subtract(packet.start());
        for (int i = 0; i < 3; i++) {
            Vec3 spark = packet.start().add(direction.scale(random.nextDouble()))
                .add(random.nextGaussian() * 0.06, random.nextGaussian() * 0.06, random.nextGaussian() * 0.06);
            world.addParticle(EMBER, spark.x, spark.y, spark.z, 0, 0, 0);
        }
        if (packet.block()) {
            Vec3 impact = packet.end().subtract(direction.normalize().scale(0.06));
            for (int i = 0; i < 4; i++) {
                world.addParticle(ParticleTypes.SMALL_FLAME, impact.x, impact.y, impact.z,
                    random.nextGaussian() * 0.075, random.nextDouble() * 0.1, random.nextGaussian() * 0.075);
            }
        }
    }

    private static void render(LevelRenderContext context) {
        if (beams.isEmpty()) return;
        var client = Minecraft.getInstance();
        Vec3 camera = context.levelState().cameraRenderState.pos;
        for (var beam : beams.values()) {
            var packet = beam.packet;
            Vec3 start = packet.start();
            if (client.player != null && client.player.getId() == packet.shooter()
                    && client.options.getCameraType().isFirstPerson()) {
                start = camera.add(client.player.getLookAngle().scale(0.35)).add(0, -0.18, 0);
            }
            Vec3 from = start.subtract(camera);
            Vec3 to = packet.end().subtract(camera);
            if (from.distanceToSqr(to) < 0.01) continue;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.linesTranslucent(), (pose, vertices) -> {
                var normal = to.subtract(from).normalize().toVector3f();
                line(pose, vertices, from, to, normal, 0x55FF2708, 11);
                line(pose, vertices, from, to, normal, 0xCCFF4F13, 6);
                line(pose, vertices, from, to, normal, 0xFFFFF2C0, 2);
            });
        }
    }

    private static void line(PoseStack.Pose pose, VertexConsumer vertices, Vec3 from, Vec3 to,
                             org.joml.Vector3f normal, int color, float width) {
        vertices.addVertex(pose, from.toVector3f()).setColor(color).setNormal(pose, normal).setLineWidth(width);
        vertices.addVertex(pose, to.toVector3f()).setColor(color).setNormal(pose, normal).setLineWidth(width);
    }
}
