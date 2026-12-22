package com.donotwasteyourlives.item;

import com.donotwasteyourlives.DoNotWasteYourLives;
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

/**
  * One right-click: ALL online players below the maximum gain +1 life and whoever has no lives
  * comes back with 1. It is consumed if at least one person benefited. The user does not need a life to use it: the client only
  * knows its own lives, so the whole decision is the server's (and use starts with no check on the client).
 */
public class GlorifiedHeartItem extends Item {
    public GlorifiedHeartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer user)) {
            // Client: no check (it only knows its own lives); the server decides.
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        // machines of other mods (fake players) cannot use it: revived players would be teleported to the machine
        if (user instanceof net.neoforged.neoforge.common.util.FakePlayer) {
            return InteractionResultHolder.fail(stack);
        }
        int livesBefore = LivesManager.getLives(user);
        LivesManager.GroupResult result = LivesManager.restoreGroup(user, user.server.getPlayerList().getPlayers());
        if (!result.any()) {
            user.displayClientMessage(Component.translatable("message." + DoNotWasteYourLives.MOD_ID + ".group_full"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (shouldAnnounce(livesBefore, LivesManager.getLives(user), result)) {
            user.displayClientMessage(restoredMessage(result.gained() + result.revived()), true);
        }
        if (!user.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    /**
      * The user who gained a life already sees "+1 life"; only whoever used the item WITHOUT changing (full lives) and helped others
      * needs to be told how many were restored.
     */
    public static boolean shouldAnnounce(int userLivesBefore, int userLivesAfter, LivesManager.GroupResult result) {
        return userLivesAfter == userLivesBefore && result.any();
    }

    public static Component restoredMessage(int players) {
        String key = "message." + DoNotWasteYourLives.MOD_ID + (players == 1 ? ".group_restored.one" : ".group_restored");
        return Component.translatable(key, players);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("item." + DoNotWasteYourLives.MOD_ID + ".glorified_heart.desc")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }
}
