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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix4f;

import java.util.*;

/** Молнии и прозрачные копии по следу игрока. Всё только на клиенте. */
public class Effects {
    private static final int LENGTH = 12;
    private static final int R = 255, G = 210, B = 30; // цвет молний
    private record Point(Vec3 pos, float yaw, float swing) {}
    private static final Map<AbstractClientPlayer, Deque<Point>> TRAILS = new WeakHashMap<>();
    private static PlayerModel<AbstractClientPlayer> ghost;

    private static boolean has(AbstractClientPlayer p, net.minecraft.world.entity.ai.attributes.Attribute a) {
        return !p.isInvisible() && p.getAttributeValue(a) > 0.5;
    }

    public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.level == null) { TRAILS.clear(); return; }
        for (var p : mc.level.players()) {
            if (!has(p, Speedster.LIGHTNING.get()) && !has(p, Speedster.AFTERIMAGE.get())) {
                TRAILS.remove(p);
                continue;
            }
            var t = TRAILS.computeIfAbsent(p, k -> new ArrayDeque<>());
            var last = t.peekFirst();
            if (last == null || last.pos.distanceToSqr(p.position()) > 0.001) {
                t.addFirst(new Point(p.position(), p.yBodyRot, p.walkAnimation.position()));
                if (t.size() > LENGTH) t.removeLast();
            } else if (!t.isEmpty()) {
                t.removeLast(); // стоим на месте: след тает
            }
        }
    }

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || TRAILS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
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
            if (has(player, Speedster.LIGHTNING.get()))
                bolts(pose.last().pose(), buffers.getBuffer(RenderType.lightning()), player,
                        e.getPartialTick(), points);
        });
        pose.popPose();
        buffers.endBatch();
    }

    private static void ghosts(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player,
                               List<Point> points) {
        var texture = SuitItem.isWearing(player) ? SuitLayer.TEXTURE : player.getSkinTextureLocation();
        for (int i = 2; i < points.size(); i += 3) {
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
            float alpha = 0.55f * (1f - (float) i / LENGTH);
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
                              List<Point> points) {
        var random = new Random(player.tickCount / 2 * 31L + player.getId());
        for (double height : new double[]{0.5, 1.0, 1.5}) {
            Vec3 from = player.getPosition(partial).add(0, height, 0);
            for (int i = 1; i < points.size(); i++) {
                Vec3 to = points.get(i).pos.add((random.nextDouble() - 0.5) * 0.4,
                        height + (random.nextDouble() - 0.5) * 0.4, (random.nextDouble() - 0.5) * 0.4);
                int a = 220 * (LENGTH - i) / LENGTH;
                quad(m, vc, from, to, new Vec3(0, 0.07, 0), a);
                Vec3 side = to.subtract(from).cross(new Vec3(0, 1, 0)).normalize().scale(0.07);
                quad(m, vc, from, to, side, a); // крест, чтобы было видно и сзади
                from = to;
            }
        }
    }

    private static void quad(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 w, int alpha) {
        Vec3[] v = {a.subtract(w), b.subtract(w), b.add(w), a.add(w)};
        for (int i = 0; i < 4; i++) vertex(m, vc, v[i], alpha);
        for (int i = 3; i >= 0; i--) vertex(m, vc, v[i], alpha); // обратная сторона
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, Vec3 p, int alpha) {
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(R, G, B, alpha).endVertex();
    }
}
