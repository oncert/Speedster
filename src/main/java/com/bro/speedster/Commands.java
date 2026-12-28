package com.bro.speedster;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.Map;

/** /speedster color red  или  /speedster color #00ffaa */
public class Commands {
    private static final Map<String, Integer> COLORS = Map.of(
            "yellow", 0xFFD628, "orange", 0xFFA31A, "red", 0xFF3020,
            "blue", 0x3090FF, "white", 0xF0F0FF, "purple", 0xB040FF);

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                net.minecraft.commands.Commands.literal("speedster").then(
                        net.minecraft.commands.Commands.literal("color").then(
                                net.minecraft.commands.Commands.argument("color", StringArgumentType.greedyString())
                                        .suggests((c, b) -> {
                                            COLORS.keySet().forEach(b::suggest);
                                            return b.buildFuture();
                                        })
                                        .executes(c -> {
                                            var p = c.getSource().getPlayerOrException();
                                            String text = StringArgumentType.getString(c, "color").toLowerCase();
                                            Integer color = COLORS.get(text);
                                            if (color == null && text.matches("#[0-9a-f]{6}"))
                                                color = Integer.parseInt(text.substring(1), 16);
                                            if (color == null) {
                                                c.getSource().sendFailure(Component.literal(
                                                        "Цвета: yellow, orange, red, blue, white, purple или #rrggbb"));
                                                return 0;
                                            }
                                            p.getPersistentData().putInt("speedster_color", color);
                                            p.getAttribute(Speedster.COLOR.get()).setBaseValue(color);
                                            return 1;
                                        })))));
    }
}
