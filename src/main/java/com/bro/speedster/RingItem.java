package com.bro.speedster;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** ПКМ надевает костюм, ещё раз ПКМ убирает. Кольцо остаётся в руке. */
public class RingItem extends Item {
    public RingItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            if (chest.getItem() instanceof SuitItem) {
                player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                if (!chest.getOrCreateTag().getBoolean("fromRing")) player.getInventory().placeItemBackInInventory(chest);
            } else {
                ItemStack suit = new ItemStack(Speedster.SUIT.get());
                suit.getOrCreateTag().putBoolean("fromRing", true);
                player.setItemSlot(EquipmentSlot.CHEST, suit);
                if (!chest.isEmpty()) player.getInventory().placeItemBackInInventory(chest);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD, player.getSoundSource(), 1, 1.4f);
            player.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
