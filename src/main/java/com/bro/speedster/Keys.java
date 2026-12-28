package com.bro.speedster;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.lwjgl.glfw.GLFW;

public class Keys {
    private static final KeyMapping FASTER = key("faster", GLFW.GLFW_KEY_RIGHT_BRACKET);
    private static final KeyMapping SLOWER = key("slower", GLFW.GLFW_KEY_LEFT_BRACKET);

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.speedster." + name, InputConstants.Type.KEYSYM, code, "key.categories.speedster");
    }

    public static void init(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(FASTER);
            e.register(SLOWER);
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END) return;
            while (FASTER.consumeClick()) Powers.CHANNEL.sendToServer(1);
            while (SLOWER.consumeClick()) Powers.CHANNEL.sendToServer(-1);
        });
    }
}
