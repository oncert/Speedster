package com.bro.speedster;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class SuitItem extends Item implements Equipable {
    public SuitItem(Properties props) { super(props); }

    @Override
    public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.CHEST; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override // броня как у железного нагрудника
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
            net.minecraft.world.entity.ai.attributes.AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        if (slot != EquipmentSlot.CHEST) return com.google.common.collect.ImmutableMultimap.of();
        return com.google.common.collect.ImmutableMultimap.of(
                net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        java.util.UUID.fromString("b7e1a0c2-0003-4f3a-9a11-5d2c6e7f8a03"), "speedster armor", 6,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION));
    }

    public static boolean isWearing(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof SuitItem;
    }
}
