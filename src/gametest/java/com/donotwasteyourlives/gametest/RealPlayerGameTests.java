package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.ModItems;
import com.donotwasteyourlives.lives.LivesManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
  * Tests that the vanilla mock player cannot do: a real death screen and respawn, and a fake player (machines of
  * other mods). Every player joined here leaves the server list again, because the Glorified Heart reaches everyone online.
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RealPlayerGameTests {
    private static final String TEMPLATE = "empty";

    private RealPlayerGameTests() {}

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    private static void setLives(ServerPlayer player, int lives) {
        player.setData(ModAttachments.LIVES, lives);
    }

    private static GameType mode(ServerPlayer player) {
        return player.gameMode.getGameModeForPlayer();
    }

    private static void tick(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.tickCount++;
            player.doTick();
        }
    }

    /** Joins the players the test asks for and always removes them at the end, also when the test fails. */
    private static void withPlayers(GameTestHelper helper, Consumer<List<ServerPlayer>> body) {
        List<ServerPlayer> joined = new ArrayList<>();
        try {
            body.accept(joined);
        } finally {
            var list = helper.getLevel().getServer().getPlayerList();
            joined.forEach(player -> {
                if (list.getPlayers().contains(player)) {
                    list.remove(player);
                }
            });
        }
        helper.succeed();
    }

    private static ServerPlayer join(GameTestHelper helper, List<ServerPlayer> joined, int lives, GameType gameType) {
        ServerPlayer player = TestPlayers.join(helper);
        joined.add(player);
        setLives(player, 1);
        player.setGameMode(gameType);
        setLives(player, lives);
        return player;
    }

    /** The same call the game makes when the player presses "Respawn". */
    private static ServerPlayer respawn(GameTestHelper helper, List<ServerPlayer> joined, ServerPlayer dead) {
        ServerPlayer back = helper.getLevel().getServer().getPlayerList().respawn(dead, false, Entity.RemovalReason.KILLED);
        joined.add(back);
        return back;
    }

    @GameTest(template = TEMPLATE)
    public static void revivedOnTheDeathScreenRespawnsAsAPlayer(GameTestHelper helper) {
        withPlayers(helper, joined -> {
            ServerPlayer user = join(helper, joined, 5, GameType.SURVIVAL);
            ServerPlayer dead = join(helper, joined, 1, GameType.SURVIVAL);
            dead.giveExperienceLevels(30);
            dead.kill();
            tick(dead, 25); // longer than the spectator safety net interval
            check(helper, LivesManager.restoreGroup(user, List.of(dead)).revived() == 1, "nobody was revived");
            ServerPlayer back = respawn(helper, joined, dead);
            check(helper, LivesManager.getLives(back) == 1, "respawned with " + LivesManager.getLives(back) + " lives");
            check(helper, mode(back) != GameType.SPECTATOR, "revived player respawned in spectator");
            check(helper, back.experienceLevel == 0, "death kept " + back.experienceLevel + " XP levels");
        });
    }

    @GameTest(template = TEMPLATE)
    public static void spectatorWithNoLivesKilledAndThenRevivedRespawnsAsAPlayer(GameTestHelper helper) {
        withPlayers(helper, joined -> {
            ServerPlayer user = join(helper, joined, 5, GameType.SURVIVAL);
            ServerPlayer dead = join(helper, joined, 0, GameType.SPECTATOR);
            dead.kill();
            check(helper, !dead.isAlive(), "setup: the spectator did not die");
            LivesManager.restoreGroup(user, List.of(dead));
            ServerPlayer back = respawn(helper, joined, dead);
            check(helper, LivesManager.getLives(back) == 1, "respawned with " + LivesManager.getLives(back) + " lives");
            check(helper, mode(back) != GameType.SPECTATOR, "revived player respawned in spectator");
        });
    }

    @GameTest(template = TEMPLATE)
    public static void lastDeathDropsTheXpAndRespawnsLockedInSpectator(GameTestHelper helper) {
        withPlayers(helper, joined -> {
            ServerPlayer dead = join(helper, joined, 1, GameType.SURVIVAL);
            dead.giveExperienceLevels(30);
            dead.kill();
            tick(dead, 25);
            ServerPlayer back = respawn(helper, joined, dead);
            check(helper, LivesManager.getLives(back) == 0, "respawned with " + LivesManager.getLives(back) + " lives");
            check(helper, mode(back) == GameType.SPECTATOR, "player with no lives respawned in " + mode(back));
            check(helper, back.experienceLevel == 0, "XP dropped on death AND kept: " + back.experienceLevel + " levels");
        });
    }

    @GameTest(template = TEMPLATE)
    public static void safetyNetTickPutsALivingLeakedPlayerBackInSpectator(GameTestHelper helper) {
        withPlayers(helper, joined -> {
            ServerPlayer player = join(helper, joined, 1, GameType.SURVIVAL);
            setLives(player, 0); // alive, in survival and with no lives: a mode restored behind the mod's back
            tick(player, 20);
            check(helper, mode(player) == GameType.SPECTATOR, "leaked player stayed in " + mode(player));
        });
    }

    @GameTest(template = TEMPLATE)
    public static void fakePlayerUsingAHeartDoesNotCrashTheServer(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        setLives(player, 1);
        ItemStack stack = new ItemStack(ModItems.BEATING_HEART.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        check(helper, LivesManager.getLives(player) == 2, "fake player has " + LivesManager.getLives(player) + " lives");
        check(helper, stack.isEmpty(), "heart was not consumed");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void fakePlayerCannotUseTheGlorifiedHeart(GameTestHelper helper) {
        withPlayers(helper, joined -> {
            ServerPlayer hurt = join(helper, joined, 1, GameType.SURVIVAL);
            ServerPlayer machine = FakePlayerFactory.getMinecraft(helper.getLevel());
            setLives(machine, 1);
            ItemStack stack = new ItemStack(ModItems.GLORIFIED_HEART.get());
            machine.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.getItem().use(machine.level(), machine, InteractionHand.MAIN_HAND);
            check(helper, LivesManager.getLives(hurt) == 1, "a machine gave lives: " + LivesManager.getLives(hurt));
            check(helper, stack.getCount() == 1, "the Glorified Heart was consumed by a machine");
        });
    }
}
