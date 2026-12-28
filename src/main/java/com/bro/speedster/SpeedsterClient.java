package com.bro.speedster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.HashSet;
import java.util.Set;

public class SpeedsterClient {
    private static PlayerModel<AbstractClientPlayer> arm;
    private static final Set<Player> TILTED = new HashSet<>();

    public static void init(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.AddLayers e) -> {
            for (String skin : e.getSkins()) {
                if (e.getSkin(skin) instanceof PlayerRenderer r)
                    r.addLayer(new SuitLayer(r, e.getEntityModels()));
            }
        });
        // шприц пустеет, пока держишь ПКМ
        bus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            for (var item : java.util.List.of(Speedster.INJECTION.get(), Speedster.INJECTION_TEMP.get())) {
                ItemProperties.register(item, new ResourceLocation(Speedster.ID, "used"), (stack, level, entity, seed) ->
                        entity != null && entity.getUseItem() == stack ? entity.getTicksUsingItem() / 40f : 0f);
            }
        }));
        MinecraftForge.EVENT_BUS.addListener(SpeedsterClient::renderArm);
        MinecraftForge.EVENT_BUS.addListener(SpeedsterClient::before);
        MinecraftForge.EVENT_BUS.addListener((RenderPlayerEvent.Post e) -> {
            if (TILTED.remove(e.getEntity())) e.getPoseStack().popPose();
        });
        MinecraftForge.EVENT_BUS.addListener((RenderNameTagEvent e) -> {
            if (e.getEntity() instanceof Player p && SuitItem.isWearing(p)) e.setContent(Component.literal("???"));
        });
        MinecraftForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> {
            var p = Minecraft.getInstance().player;
            if (p != null && p.getAttributeValue(Speedster.FLASHTIME.get()) > 0.5)
                e.getGuiGraphics().fill(0, 0, e.getWindow().getGuiScaledWidth(),
                        e.getWindow().getGuiScaledHeight(), 0x302060FF);
        });
        Keys.init(bus);
        MinecraftForge.EVENT_BUS.addListener(Effects::tick);
        MinecraftForge.EVENT_BUS.addListener(Effects::render);
    }

    private static void before(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        if (SuitItem.isWearing(p)) {
            var m = e.getRenderer().getModel();
            m.hat.visible = m.jacket.visible = m.leftSleeve.visible = false;
            m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = false;
        }
        boolean climbing = p.getAttributeValue(Speedster.SPEED.get()) > 0.5 && p.getY() - p.yo > 0.15
                && !p.level().noCollision(p, p.getBoundingBox().inflate(0.3, 0, 0.3));
        boolean phasing = p.getAttributeValue(Speedster.PHASING.get()) > 0.5;
        if (!climbing && !phasing) return;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        TILTED.add(p);
        if (phasing) pose.translate((Math.random() - 0.5) * 0.12, 0, (Math.random() - 0.5) * 0.12);
        if (climbing) { // наклон к стене
            pose.translate(0, 0.9, 0);
            pose.mulPose(Axis.YP.rotationDegrees(-p.yBodyRot));
            pose.mulPose(Axis.XP.rotationDegrees(40));
            pose.mulPose(Axis.YP.rotationDegrees(p.yBodyRot));
            pose.translate(0, -0.9, 0);
        }
    }

    // рука в костюме от первого лица
    private static void renderArm(RenderArmEvent e) {
        var p = e.getPlayer();
        if (!SuitItem.isWearing(p) || p.isInvisible()) return;
        if (arm == null) arm = new PlayerModel<>(
                Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        boolean right = e.getArm() == HumanoidArm.RIGHT;
        var limb = right ? arm.rightArm : arm.leftArm;
        var sleeve = right ? arm.rightSleeve : arm.leftSleeve;
        limb.resetPose();
        sleeve.copyFrom(limb);
        var buffer = e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(SuitLayer.TEXTURE));
        limb.render(e.getPoseStack(), buffer, e.getPackedLight(), OverlayTexture.NO_OVERLAY);
        sleeve.render(e.getPoseStack(), buffer, e.getPackedLight(), OverlayTexture.NO_OVERLAY);
        e.setCanceled(true);
    }
}
