package com.donotwasteyourlives.item;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.client.ClientLivesState;
import com.donotwasteyourlives.lives.LifeGainEffects;
import com.donotwasteyourlives.lives.LivesManager;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** One right-click: +1 life. Does not stack and is not consumed if you are already at the maximum. */
public class BeatingHeartItem extends Item {
    public BeatingHeartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            // The client only uses the number the server sent, to refuse without waiting; the server decides.
            if (ClientLivesState.isFull()) {
                player.displayClientMessage(
                    Component.translatable("message." + DoNotWasteYourLives.MOD_ID + ".lives_full"), true);
                return InteractionResultHolder.fail(stack);
            }
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer sp) || !LivesManager.tryGainLife(sp)) {
            player.displayClientMessage(
                Component.translatable("message." + DoNotWasteYourLives.MOD_ID + ".lives_full"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!sp.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        LifeGainEffects.play(sp);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("item." + DoNotWasteYourLives.MOD_ID + ".beating_heart.desc")
            .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
    }
}
