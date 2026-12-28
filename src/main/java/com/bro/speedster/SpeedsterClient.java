package com.bro.speedster;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

public class SpeedsterClient {
    public static void init(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.AddLayers e) -> {
            for (String skin : e.getSkins()) {
                if (e.getSkin(skin) instanceof PlayerRenderer r)
                    r.addLayer(new SuitLayer(r, e.getEntityModels()));
            }
        });
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderPlayerEvent.Pre e) -> {
            if (!SuitItem.isWearing(e.getEntity())) return;
            var m = e.getRenderer().getModel();
            m.hat.visible = m.jacket.visible = m.leftSleeve.visible = false;
            m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = false;
        });
        MinecraftForge.EVENT_BUS.addListener((RenderNameTagEvent e) -> {
            if (e.getEntity() instanceof Player p && SuitItem.isWearing(p)) e.setContent(Component.literal("???"));
        });
        Keys.init(bus);
        MinecraftForge.EVENT_BUS.addListener(Effects::tick);
        MinecraftForge.EVENT_BUS.addListener(Effects::render);
    }
}
