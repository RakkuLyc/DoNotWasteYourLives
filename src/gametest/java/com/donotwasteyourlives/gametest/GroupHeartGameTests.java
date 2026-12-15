package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.ModItems;
import com.donotwasteyourlives.lives.LivesManager;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
  * Tests of the Glorified Heart (life for the whole group). The logic is tested with explicit lists of fake players,
  * because all the tests' fake players stay "online" in the same server list.
  * Run with: ./gradlew runGameTestServer
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GroupHeartGameTests {
    private static final String TEMPLATE = "empty";

    private GroupHeartGameTests() {}

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    /** Fake player in survival with the requested lives; with 0 lives it is in spectator, as in the game. */
    @SuppressWarnings("removal")
    private static ServerPlayer mock(GameTestHelper helper, int lives) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setData(ModAttachments.LIVES, lives);
        if (lives == 0) {
            player.setGameMode(GameType.SPECTATOR);
        }
        return player;
    }

    private static GameType mode(ServerPlayer p) {
        return p.gameMode.getGameModeForPlayer();
    }

    private static int lives(ServerPlayer p) {
        return p.getData(ModAttachments.LIVES);
    }

    @GameTest(template = TEMPLATE)
    public static void groupRestoresEveryoneAndRevivesTheFallen(GameTestHelper helper) {
        int max = LivesConfig.maxLives();
        ServerPlayer user = mock(helper, max);
        ServerPlayer low = mock(helper, 2);
        ServerPlayer almostFull = mock(helper, max - 1);
        ServerPlayer fallen = mock(helper, 0);
        ServerPlayer full = mock(helper, max);
        // the GameTest fake player overrides isSpectator() to false: the mode is read straight from gameMode
        check(helper, mode(fallen) == GameType.SPECTATOR && LivesManager.isOut(fallen), "setup: fallen mode=" + mode(fallen) + " lives=" + lives(fallen));
        user.teleportTo(user.getX() + 12, user.getY(), user.getZ() + 7);

        LivesManager.GroupResult result = LivesManager.restoreGroup(user, List.of(user, low, almostFull, fallen, full));

        check(helper, result.gained() == 2 && result.revived() == 1, "result was " + result + ", expected 2 gained and 1 revived");
        check(helper, lives(user) == max && lives(full) == max, "players at the maximum changed");
        check(helper, lives(low) == 3, "low player has " + lives(low) + " lives, expected 3");
        check(helper, lives(almostFull) == max, "almost full player has " + lives(almostFull) + ", expected " + max);
        check(helper, lives(fallen) == 1, "fallen player has " + lives(fallen) + " lives, expected 1");
        GameType expected = fallen.server.getDefaultGameType() == GameType.SPECTATOR ? GameType.SURVIVAL : fallen.server.getDefaultGameType();
        check(helper, mode(fallen) == expected, "fallen player is in " + mode(fallen) + ", expected the server default " + expected);
        check(helper, fallen.distanceToSqr(user) < 1.0, "fallen player was not taken to the user: " + fallen.distanceToSqr(user));
        // the spectator safety net (every 20 ticks) must not drag the revived player back
        LivesManager.enforceSpectator(fallen);
        check(helper, mode(fallen) != GameType.SPECTATOR, "the safety net pulled the revived player back");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void groupDoesNothingWhenNobodyNeedsALife(GameTestHelper helper) {
        int max = LivesConfig.maxLives();
        ServerPlayer a = mock(helper, max);
        ServerPlayer b = mock(helper, max);
        LivesManager.GroupResult result = LivesManager.restoreGroup(a, List.of(a, b));
        check(helper, !result.any(), "result was " + result + " with everybody full");
        check(helper, lives(a) == max && lives(b) == max, "lives changed with everybody full");
        helper.succeed();
    }

    /** The real item uses the list of all online players: it only checks this test's own players. */
    @GameTest(template = TEMPLATE, batch = "glorified")
    public static void glorifiedHeartItemIsConsumedWhenSomeoneBenefits(GameTestHelper helper) {
        int max = LivesConfig.maxLives();
        ServerPlayer user = mock(helper, max);
        ServerPlayer other = mock(helper, 2);
        ItemStack stack = new ItemStack(ModItems.GLORIFIED_HEART.get());
        user.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        stack.getItem().use(helper.getLevel(), user, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(helper, lives(other) == 3, "other player has " + lives(other) + " lives, expected 3");
        check(helper, lives(user) == max, "the full user changed to " + lives(user));
        check(helper, stack.isEmpty(), "the item was not consumed although someone gained a life");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "glorified")
    public static void glorifiedHeartIsNotConsumedInCreative(GameTestHelper helper) {
        ServerPlayer user = mock(helper, LivesConfig.maxLives());
        ServerPlayer other = mock(helper, 1);
        user.setGameMode(GameType.CREATIVE);
        ItemStack stack = new ItemStack(ModItems.GLORIFIED_HEART.get());
        user.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        stack.getItem().use(helper.getLevel(), user, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(helper, lives(other) == 2, "other player has " + lives(other) + " lives, expected 2");
        check(helper, stack.getCount() == 1, "the item was consumed in creative");
        helper.succeed();
    }

    /** Whoever uses it at full lives and helps others is told; whoever also gained a life (or nobody did) is not. */
    @GameTest(template = TEMPLATE)
    public static void restoredMessageOnlyWhenTheUserDidNotChange(GameTestHelper helper) {
        LivesManager.GroupResult two = new LivesManager.GroupResult(1, 1);
        check(helper, com.donotwasteyourlives.item.GlorifiedHeartItem.shouldAnnounce(5, 5, two), "full user who helped 2 was not told");
        check(helper, !com.donotwasteyourlives.item.GlorifiedHeartItem.shouldAnnounce(2, 3, two), "user who gained a life was also told");
        check(helper, !com.donotwasteyourlives.item.GlorifiedHeartItem.shouldAnnounce(5, 5, new LivesManager.GroupResult(0, 0)),
            "message shown although nobody was restored");
        helper.succeed();
    }
}
