package com.bro.speedster;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public class InjectionItem extends Item {
    private static final int TEMP_TICKS = 20 * 60 * 5; // 5 минут
    private final boolean temporary;

    public InjectionItem(boolean temporary, Properties props) {
        super(props);
        this.temporary = temporary;
    }

    @Override public int getUseDuration(ItemStack stack) { return 40; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(user instanceof ServerPlayer p)) return stack;
        boolean added = command(p, "superpower add speedster @s") > 0;
        if (!temporary) {
            p.getPersistentData().remove("speedster_temp");
        } else if (added || p.getPersistentData().contains("speedster_temp")) {
            p.getPersistentData().putLong("speedster_temp",
                    p.server.overworld().getGameTime() + TEMP_TICKS);
        }
        p.displayClientMessage(Component.literal("Ты чувствуешь скорость..."), true);
        return p.isCreative() ? stack : new ItemStack(Speedster.SYRINGE.get());
    }

    static int command(ServerPlayer p, String command) {
        return p.server.getCommands().performPrefixedCommand(
                p.createCommandSourceStack().withSuppressedOutput().withPermission(2), command);
    }
}
