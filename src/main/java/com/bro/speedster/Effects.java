package com.bro.speedster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix4f;

import java.util.*;

/** Тонкие молнии, копии и частицы. */
public class Effects {
    private record Point(Vec3 pos, float yaw, float swing) {}
    private static final Map<AbstractClientPlayer, Deque<Point>> TRAILS = new WeakHashMap<>();
    private static final Set<AbstractClientPlayer> FAST = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<AbstractClientPlayer> SUITED = Collections.newSetFromMap(new WeakHashMap<>());
    private static PlayerModel<AbstractClientPlayer> ghost;
    private static int clock;

    private static boolean has(AbstractClientPlayer p, Attribute a) {
        return !p.isInvisible() && p.getAttributeValue(a) > 0.5;
    }

    private static boolean flashing() {
        var me = Minecraft.getInstance().player;
        return me != null && me.getAttributeValue(Speedster.FLASHTIME.get()) > 0.5;
    }

    public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.level == null) { TRAILS.clear(); return; }
        clock++;
        boolean slow = flashing();
        for (var p : mc.level.players()) {
            if (p.distanceToSqr(mc.player) > 64 * 64) { TRAILS.remove(p); continue; } // далеко не рисуем
            int color = (int) p.getAttributeValue(Speedster.COLOR.get());
            boolean suit = SuitItem.isWearing(p);
            if (suit && SUITED.add(p)) Particles.burst(mc.level, p.position(), color);
            if (!suit) SUITED.remove(p);
            boolean fast = has(p, Speedster.SPEED.get());
            if (fast && FAST.add(p)) Particles.burst(mc.level, p.position(), color);
            if (!fast) { FAST.remove(p); TRAILS.remove(p); continue; }

            int level = (int) p.getAttributeValue(Speedster.LEVEL.get());
            Vec3 moved = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo);
            boolean moving = moved.lengthSqr() > 0.01;
            if (moving && !slow) {
                Vec3 back = moved.scale(-0.2);
                Particles.spark(mc.level, p.position().add(rand(0.6), 0.1, rand(0.6)),
                        back.add(0, 0.05, 0), color, 0.12f, 8);
                if (mc.level.getFluidState(BlockPos.containing(p.position().add(0, -0.2, 0))).is(FluidTags.WATER))
                    for (int i = 0; i < 4; i++)
                        mc.level.addParticle(ParticleTypes.SPLASH, p.getX() + rand(0.6), p.getY() + 0.1,
                                p.getZ() + rand(0.6), 0, 0.2, 0);
                if (level >= 10 && clock % 5 == 0) // воздушная волна на максимуме
                    mc.level.addParticle(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 0, 0, 0);
            }
            if (slow && clock % 10 == 0)
                Particles.spark(mc.level, p.position().add(rand(4), 1 + rand(2), rand(4)),
                        Vec3.ZERO, color, 0.08f, 60);

            var t = TRAILS.computeIfAbsent(p, k -> new ArrayDeque<>());
            int length = 4 + level * 3; // чем быстрее, тем длиннее след
            var last = t.peekFirst();
            if (last == null || last.pos.distanceToSqr(p.position()) > 0.001) {
                t.addFirst(new Point(p.position(), p.yBodyRot, p.walkAnimation.position()));
                while (t.size() > length) t.removeLast();
            } else if (!t.isEmpty() && (!slow || clock % 8 == 0)) {
                t.removeLast();
            }
        }
    }

    private static double rand(double size) { return (Math.random() - 0.5) * size; }

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || FAST.isEmpty()) return;
        if (ghost == null) ghost = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        var buffers = mc.renderBuffers().bufferSource();
        var pose = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        TRAILS.forEach((player, trail) -> {
            if (player.level() != mc.level) return;
            var points = new ArrayList<>(trail);
            if (has(player, Speedster.AFTERIMAGE.get())) ghosts(pose, buffers, player, points);
            if (has(player, Speedster.LIGHTNING.get())) {
                // в первом лице свои молнии по телу не лезут в камеру
                boolean own = player == mc.player && mc.options.getCameraType().isFirstPerson();
                bolts(pose.last().pose(), buffers.getBuffer(RenderType.lightning()), player,
                        e.getPartialTick(), points, own);
            }
        });
        pose.popPose();
        buffers.endBatch();
    }

    private static void ghosts(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player,
                               List<Point> points) {
        var texture = SuitItem.isWearing(player) ? SuitLayer.TEXTURE : player.getSkinTextureLocation();
        for (int i = 3; i < points.size(); i += 4) {
            Point pt = points.get(i);
            float swing = (float) Math.cos(pt.swing * 0.6662f);
            ghost.young = false;
            ghost.rightArm.xRot = -swing;
            ghost.leftArm.xRot = swing;
            ghost.rightLeg.xRot = swing;
            ghost.leftLeg.xRot = -swing;
            ghost.rightSleeve.copyFrom(ghost.rightArm);
            ghost.leftSleeve.copyFrom(ghost.leftArm);
            ghost.rightPants.copyFrom(ghost.rightLeg);
            ghost.leftPants.copyFrom(ghost.leftLeg);
            float alpha = 0.5f * (1f - (float) i / points.size());
            int light = LevelRenderer.getLightColor(player.level(), BlockPos.containing(pt.pos.add(0, 1, 0)));
            pose.pushPose();
            pose.translate(pt.pos.x, pt.pos.y, pt.pos.z);
            pose.mulPose(Axis.YP.rotationDegrees(180f - pt.yaw));
            pose.scale(-0.9375f, -0.9375f, 0.9375f);
            pose.translate(0, -1.501, 0);
            ghost.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)),
                    light, OverlayTexture.NO_OVERLAY, 1, 1, 1, alpha);
            pose.popPose();
        }
    }

    private static void bolts(Matrix4f m, VertexConsumer vc, AbstractClientPlayer player, float partial,
                              List<Point> points, boolean own) {
        int color = (int) player.getAttributeValue(Speedster.COLOR.get());
        // во флэштайме молнии мерцают медленно
        var random = new Random((flashing() ? clock / 20 : clock) * 31L + player.getId());
        Vec3 base = player.getPosition(partial);
        for (double height : new double[]{0.5, 1.0, 1.5}) {
            Vec3 from = base.add(0, height, 0);
            for (int i = own ? 3 : 1; i < points.size(); i++) {
                Vec3 to = points.get(i).pos.add(jitter(random, 0.3)).add(0, height, 0);
                if (own && i == 3) from = to;
                int alpha = 255 * (points.size() - i) / points.size();
                zigzag(m, vc, random, from, to, color, alpha);
                if (random.nextInt(4) == 0)
                    zigzag(m, vc, random, to, to.add(jitter(random, 1.0)), color, alpha / 2);
                from = to;
            }
        }
        if (own) return;
        for (int i = 0; i < 4; i++) { // разряды по телу
            Vec3 a = base.add(jitter(random, 0.6)).add(0, 0.3 + random.nextDouble() * 1.4, 0);
            zigzag(m, vc, random, a, a.add(jitter(random, 0.6)), color, 220);
        }
    }

    private static Vec3 jitter(Random r, double size) {
        return new Vec3((r.nextDouble() - 0.5) * size, (r.nextDouble() - 0.5) * size, (r.nextDouble() - 0.5) * size);
    }

    private static void zigzag(Matrix4f m, VertexConsumer vc, Random random, Vec3 a, Vec3 b, int color, int alpha) {
        Vec3 mid = a.add(b).scale(0.5).add(jitter(random, 0.25));
        line(m, vc, a, mid, color, alpha);
        line(m, vc, mid, b, color, alpha);
    }

    /** Тонкая светлая сердцевина и слабое свечение вокруг. */
    private static void line(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, int color, int alpha) {
        Vec3 side = b.subtract(a).cross(new Vec3(0, 1, 0)).normalize();
        for (double[] layer : new double[][]{{0.008, 1, 1}, {0.028, 0.35, 0}}) {
            int c = layer[2] > 0 ? mix(color) : color;
            int al = (int) (alpha * layer[1]);
            quad(m, vc, a, b, new Vec3(0, layer[0], 0), c, al);
            quad(m, vc, a, b, side.scale(layer[0]), c, al);
        }
    }

    private static int mix(int c) { // наполовину белый
        return (((c >> 16 & 255) + 255) / 2 << 16) | (((c >> 8 & 255) + 255) / 2 << 8) | ((c & 255) + 255) / 2;
    }

    private static void quad(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 w, int color, int alpha) {
        Vec3[] v = {a.subtract(w), b.subtract(w), b.add(w), a.add(w)};
        for (int i = 0; i < 4; i++) vertex(m, vc, v[i], color, alpha);
        for (int i = 3; i >= 0; i--) vertex(m, vc, v[i], color, alpha);
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, Vec3 p, int c, int alpha) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(c >> 16 & 255, c >> 8 & 255, c & 255, alpha).endVertex();
    }
}
