package com.bro.speedster;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;

/** Уровни скорости, флэштайм и подгорание от трения. */
public class Powers {
    // баланс крутить тут
    private static final int MAX_LEVEL = 10;
    private static final double BONUS_PER_LEVEL = 0.4; // +40% скорости за уровень
    private static final int BURN_FROM_LEVEL = 4;      // с этого уровня без защиты горишь
    private static final double FLASH_RADIUS = 32;
    private static final int SLOW = 10;                // мобы получают 1 тик из 10

    private static final UUID SPEED_ID = UUID.fromString("b7e1a0c2-0001-4f3a-9a11-5d2c6e7f8a01");
    private static final UUID STEP_ID = UUID.fromString("b7e1a0c2-0002-4f3a-9a11-5d2c6e7f8a02");

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Speedster.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public static void init() {
        CHANNEL.registerMessage(0, Integer.class,
                (delta, buf) -> buf.writeByte(delta),
                buf -> (int) buf.readByte(),
                (delta, ctx) -> {
                    ServerPlayer p = ctx.get().getSender();
                    ctx.get().enqueueWork(() -> { if (p != null) change(p, Integer.signum(delta)); });
                    ctx.get().setPacketHandled(true);
                });
        MinecraftForge.EVENT_BUS.addListener(Powers::playerTick);
        MinecraftForge.EVENT_BUS.addListener(Powers::slowTime);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.Clone e) -> {
            var from = e.getOriginal().getPersistentData();
            var to = e.getEntity().getPersistentData();
            for (String key : new String[]{"speedster_level", "speedster_temp", "speedster_color"})
                if (from.contains(key)) to.put(key, from.get(key).copy());
            if (from.contains("speedster_color"))
                e.getEntity().getAttribute(Speedster.COLOR.get()).setBaseValue(from.getInt("speedster_color"));
        });
        MinecraftForge.EVENT_BUS.addListener((AttackEntityEvent e) -> {
            // чтобы в замедлении можно было бить несколько раз
            if (isFlashing(e.getEntity())) e.getTarget().invulnerableTime = 0;
        });
    }

    private static int level(Player p) {
        int level = p.getPersistentData().getInt("speedster_level");
        return level == 0 ? 3 : level;
    }

    private static void change(ServerPlayer p, int delta) {
        int level = Math.max(1, Math.min(MAX_LEVEL, level(p) + delta));
        p.getPersistentData().putInt("speedster_level", level);
        p.getAttribute(Speedster.LEVEL.get()).setBaseValue(level);
        p.displayClientMessage(Component.literal("Скорость: " + level + "/" + MAX_LEVEL), true);
    }

    private static boolean isFlashing(Player p) {
        return p.getAttributeValue(Speedster.FLASHTIME.get()) > 0.5;
    }

    private static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        boolean on = p.getAttributeValue(Speedster.SPEED.get()) > 0.5;
        int level = level(p);
        p.getAttribute(Speedster.LEVEL.get()).setBaseValue(level);
        long until = p.getPersistentData().getLong("speedster_temp");
        if (until != 0 && p.level().getServer().overworld().getGameTime() >= until) {
            p.getPersistentData().remove("speedster_temp");
            InjectionItem.command(p, "superpower remove speedster @s");
            p.displayClientMessage(Component.literal("Действие инъекции закончилось"), true);
        }
        set(p.getAttribute(Attributes.MOVEMENT_SPEED), SPEED_ID, on, level * BONUS_PER_LEVEL,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
        set(p.getAttribute(ForgeMod.STEP_HEIGHT_ADDITION.get()), STEP_ID, on, 0.5,
                AttributeModifier.Operation.ADDITION);

        boolean protectedSuit = SuitItem.isWearing(p)
                || p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE);
        if (on && level >= BURN_FROM_LEVEL && p.isSprinting() && !protectedSuit) p.setSecondsOnFire(2);

        if (isFlashing(p) && !p.isCreative()) p.causeFoodExhaustion(0.2f); // флэштайм тратит сытость
    }

    private static void set(AttributeInstance attr, UUID id, boolean on, double value,
                            AttributeModifier.Operation op) {
        if (attr == null) return;
        var old = attr.getModifier(id);
        if (old != null && (!on || old.getAmount() != value)) attr.removeModifier(id);
        if (on && attr.getModifier(id) == null)
            attr.addTransientModifier(new AttributeModifier(id, "speedster", value, op));
    }

    private static void slowTime(LivingEvent.LivingTickEvent e) {
        LivingEntity mob = e.getEntity();
        if (mob instanceof Player || mob.level().getGameTime() % SLOW == 0) return;
        for (Player p : mob.level().players()) {
            if (isFlashing(p) && p.distanceToSqr(mob) < FLASH_RADIUS * FLASH_RADIUS) {
                e.setCanceled(true);
                return;
            }
        }
    }
}
