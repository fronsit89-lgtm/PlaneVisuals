package dev.plane;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.*;

public class World3d {
    private record Circle(Vec3d pos, long born) {}
    private record Point(Vec3d pos, long born) {}
    private record Spark(Vec3d pos, Vec3d vel, long born) {}

    private static final List<Circle> circles = new ArrayList<>();
    private static final List<Point> trail = new ArrayList<>();
    private static final List<Spark> sparks = new ArrayList<>();
    private static final List<Spark> motes = new ArrayList<>();
    private static boolean wasOnGround;
    private static final Random random = new Random();

    static void tick(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        circles.removeIf(c -> now - c.born > 900);
        trail.removeIf(p -> now - p.born > 500);
        sparks.removeIf(s -> now - s.born > 700);
        if (mc.player == null) { circles.clear(); trail.clear(); sparks.clear(); motes.clear(); return; }
        motes.removeIf(s -> now - s.born > 4000);
        if (Config.get().worldParticles && motes.size() < 120) {
            Vec3d at = mc.player.getPos().add(random.nextDouble() * 20 - 10, random.nextDouble() * 6, random.nextDouble() * 20 - 10);
            motes.add(new Spark(at, new Vec3d(random.nextGaussian() * 0.15, 0.15, random.nextGaussian() * 0.15), now));
        }
        boolean ground = mc.player.isOnGround();
        if (wasOnGround && !ground && mc.player.getVelocity().y > 0)
            circles.add(new Circle(new Vec3d(mc.player.getX(), mc.player.prevY + 0.02, mc.player.getZ()), now));
        wasOnGround = ground;
        if (mc.player.squaredDistanceTo(mc.player.prevX, mc.player.prevY, mc.player.prevZ) > 0.002)
            trail.add(new Point(mc.player.getPos(), now));
    }

    static void burst(LivingEntity e) {
        if (!Config.get().hitParticles) return;
        Vec3d center = e.getPos().add(0, e.getHeight() * 0.6, 0);
        for (int i = 0; i < 18; i++) {
            Vec3d v = new Vec3d(random.nextGaussian(), random.nextGaussian() + 0.5, random.nextGaussian()).multiply(0.9);
            sparks.add(new Spark(center, v, System.currentTimeMillis()));
        }
    }

    static void render(WorldRenderContext ctx) {
        var matrices = ctx.matrixStack();
        if (matrices == null) return;
        Config c = Config.get();
        long now = System.currentTimeMillis();
        Vec3d cam = ctx.camera().getPos();
        var consumers = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getDebugQuads());
        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        if (c.jumpCircles) for (Circle circle : circles) {
            float t = Math.min(1, (now - circle.born) / 900f);
            double r = 0.2 + 1.3 * (1 - Math.pow(1 - t, 3));
            int alpha = (int) (220 * (1 - t));
            for (int i = 0; i < 64; i++) {
                double a = i * Math.PI / 32, b = (i + 1) * Math.PI / 32;
                int col = Config.color((float) a, alpha);
                ring(vc, m, circle.pos, a, r * 0.75, col & 0x00FFFFFF);
                ring(vc, m, circle.pos, a, r, col);
                ring(vc, m, circle.pos, b, r, col);
                ring(vc, m, circle.pos, b, r * 0.75, col & 0x00FFFFFF);
            }
        }

        // Шлейф виден только от третьего лица, чтобы не мешать в бою
        if (c.trails && !MinecraftClient.getInstance().options.getPerspective().isFirstPerson())
            for (int i = 1; i < trail.size(); i++) {
                Point a = trail.get(i - 1), b = trail.get(i);
                int ca = Config.color(i * 0.2f, (int) (160 * Math.max(0, 1 - (now - a.born) / 500f)));
                int cb = Config.color(i * 0.2f, (int) (160 * Math.max(0, 1 - (now - b.born) / 500f)));
                put(vc, m, a.pos.add(0, 0.1, 0), ca);
                put(vc, m, b.pos.add(0, 0.1, 0), cb);
                put(vc, m, b.pos.add(0, 1.5, 0), cb);
                put(vc, m, a.pos.add(0, 1.5, 0), ca);
            }

        Vector3f right = new Vector3f(1, 0, 0).rotate(ctx.camera().getRotation());
        Vector3f up = new Vector3f(0, 1, 0).rotate(ctx.camera().getRotation());
        for (Spark s : sparks) {
            float age = (now - s.born) / 1000f;
            Vec3d p = s.pos.add(s.vel.multiply(age)).add(0, -2 * age * age, 0);
            double size = 0.05 * Math.max(0, 1 - age / 0.7);
            Vec3d rv = new Vec3d(right.x, right.y, right.z).multiply(size);
            Vec3d uv = new Vec3d(up.x, up.y, up.z).multiply(size);
            int col = Config.color(age * 6, 230);
            put(vc, m, p.add(rv), col);
            put(vc, m, p.add(uv), col);
            put(vc, m, p.subtract(rv), col);
            put(vc, m, p.subtract(uv), col);
        }

        if (c.worldParticles) for (Spark s : motes) {
            float age = (now - s.born) / 4000f;
            double size = 0.04 * Math.sin(Math.PI * Math.min(1, age));
            Vec3d p = s.pos.add(s.vel.multiply(age * 4));
            Vec3d rv = new Vec3d(right.x, right.y, right.z).multiply(size);
            Vec3d uv = new Vec3d(up.x, up.y, up.z).multiply(size);
            int col = Config.color((float) p.x, 180);
            put(vc, m, p.add(rv), col); put(vc, m, p.add(uv), col);
            put(vc, m, p.subtract(rv), col); put(vc, m, p.subtract(uv), col);
        }

        var mc = MinecraftClient.getInstance();
        float delta = ctx.tickCounter().getTickDelta(false);
        LivingEntity target = Hud.activeTarget();
        if (c.targetRing && target != null) {
            Vec3d base = target.getLerpedPos(delta).add(0, (Math.sin(now / 350.0) * 0.5 + 0.5) * target.getHeight(), 0);
            band(vc, m, base, target.getWidth() * 0.9, 0, target.getWidth() * 0.9, 0.08, 220);
        }
        if (mc.player != null && !mc.options.getPerspective().isFirstPerson()) {
            Vec3d head = mc.player.getLerpedPos(delta).add(0, mc.player.getHeight(), 0);
            if (c.chinaHat) band(vc, m, head.add(0, -0.05, 0), 0.6, 0, 0.02, 0.3, 170);
            if (c.halo) band(vc, m, head.add(0, 0.45, 0), 0.32, 0, 0.42, 0, 230);
        }

        matrices.pop();
        consumers.draw(RenderLayer.getDebugQuads());
    }

    /** Кольцевая лента: от радиуса r1 на высоте y1 до радиуса r2 на высоте y2. */
    private static void band(VertexConsumer vc, Matrix4f m, Vec3d c, double r1, double y1, double r2, double y2, int alpha) {
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, b = (i + 1) * Math.PI / 24;
            int col = Config.color((float) a, alpha);
            ring(vc, m, c.add(0, y1, 0), a, r1, col);
            ring(vc, m, c.add(0, y1, 0), b, r1, col);
            ring(vc, m, c.add(0, y2, 0), b, r2, col);
            ring(vc, m, c.add(0, y2, 0), a, r2, col);
        }
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Vec3d c, double angle, double r, int col) {
        put(vc, m, c.add(Math.cos(angle) * r, 0, Math.sin(angle) * r), col);
    }

    private static void put(VertexConsumer vc, Matrix4f m, Vec3d p, int col) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(col);
    }
}
