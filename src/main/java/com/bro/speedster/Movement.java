package com.bro.speedster;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/** Бег по воде и стенам. Движение игрока считается на его клиенте. */
public class Movement {
    private static final int MIN_LEVEL = 4;

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.PlayerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START) tick(e.player);
        });
    }

    private static void tick(Player p) {
        if (p.getAttributeValue(Speedster.SPEED.get()) < 0.5 || p.isSpectator() || p.getAbilities().flying) return;
        p.fallDistance = 0; // со скоростью не разбиваешься
        if (!p.level().isClientSide || !p.isLocalPlayer()) return;
        if (p.getAttributeValue(Speedster.LEVEL.get()) < MIN_LEVEL || p.isShiftKeyDown() || p.zza <= 0) return;
        Vec3 v = p.getDeltaMovement();
        if (p.horizontalCollision) {
            p.setDeltaMovement(v.x, 0.2 + p.getAttributeValue(Speedster.LEVEL.get()) * 0.03, v.z);
        } else if (p.isSprinting() && !p.isUnderWater()
                && p.level().getFluidState(p.blockPosition().below(0)).is(FluidTags.WATER)
                || p.isSprinting() && !p.isUnderWater()
                && p.level().getFluidState(net.minecraft.core.BlockPos.containing(p.position().add(0, -0.15, 0))).is(FluidTags.WATER)) {
            p.setDeltaMovement(v.x, p.isInWater() ? 0.15 : Math.max(v.y, 0), v.z);
            p.setOnGround(true);
        }
    }
}
