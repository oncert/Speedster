package com.bro.speedster;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import team.lodestar.lodestone.handlers.ScreenshakeHandler;
import team.lodestar.lodestone.registry.common.particle.LodestoneParticleRegistry;
import team.lodestar.lodestone.systems.particle.builder.WorldParticleBuilder;
import team.lodestar.lodestone.systems.particle.data.GenericParticleData;
import team.lodestar.lodestone.systems.particle.data.color.ColorParticleData;
import team.lodestar.lodestone.systems.screenshake.PositionedScreenshakeInstance;

import java.awt.Color;

/** Эффекты на Lodestone. Только клиент. */
public class Particles {
    static void spark(Level level, Vec3 pos, Vec3 motion, int rgb, float size, int life) {
        WorldParticleBuilder.create(LodestoneParticleRegistry.SPARKLE_PARTICLE)
                .setColorData(ColorParticleData.create(new Color(rgb), new Color(rgb).darker()).build())
                .setScaleData(GenericParticleData.create(size, 0f).build())
                .setTransparencyData(GenericParticleData.create(0.9f, 0f).build())
                .setLifetime(life)
                .enableNoClip()
                .setMotion(motion.x, motion.y, motion.z)
                .spawn(level, pos.x, pos.y, pos.z);
    }

    /** Кольцо искр и лёгкая тряска: включение скорости и надевание костюма. */
    static void burst(Level level, Vec3 pos, int rgb) {
        for (int i = 0; i < 36; i++) {
            double a = Math.PI * 2 * i / 36;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            spark(level, pos.add(0, 0.2, 0), dir.scale(0.35), rgb, 0.2f, 12);
            if (i % 3 == 0) spark(level, pos.add(dir.scale(0.4)), new Vec3(0, 0.15, 0), 0xFFFFFF, 0.1f, 14);
        }
        ScreenshakeHandler.addScreenshake(
                new PositionedScreenshakeInstance(8, pos, 1f, 8f).setIntensity(0.4f, 0f));
    }
}
