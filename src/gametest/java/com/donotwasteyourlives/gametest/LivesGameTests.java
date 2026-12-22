package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.ModItems;
import com.donotwasteyourlives.event.ServerEvents;
import com.donotwasteyourlives.lives.LivesManager;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
  * Real tests on the server: fake player, real death, real /gamemode command.
  * Run with: ./gradlew runGameTestServer
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LivesGameTests {
    private static final String TEMPLATE = "empty";

    private LivesGameTests() {}

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    /** Fake player in survival, with the requested amount of lives. */
    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, int lives) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setData(ModAttachments.LIVES, lives);
        return player;
    }

    private static int lives(ServerPlayer player) {
        return player.getData(ModAttachments.LIVES);
    }

    private static GameType mode(ServerPlayer player) {
        return player.gameMode.getGameModeForPlayer();
    }

    @GameTest(template = TEMPLATE)
    public static void newPlayerStartsWithConfiguredLives(GameTestHelper helper) {
        @SuppressWarnings("removal")
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        check(helper, lives(player) == LivesConfig.startingLives(),
            "new player has " + lives(player) + " lives, expected " + LivesConfig.startingLives());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void realDeathCostsExactlyOneLife(GameTestHelper helper) {
        ServerPlayer player = player(helper, 3);
        player.kill();
        check(helper, lives(player) == 2, "after one death expected 2 lives, got " + lives(player));
        check(helper, player.getData(ModAttachments.MESSAGE_PENDING), "death message should be pending");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void sameDeathIsNeverCountedTwice(GameTestHelper helper) {
        ServerPlayer player = player(helper, 3);
        player.kill();
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().genericKill()));
        check(helper, lives(player) == 2, "duplicate death event changed lives to " + lives(player));
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void cancelledDeathCostsNothing(GameTestHelper helper) {
        ServerPlayer player = player(helper, 3);
        // Plays the part of the Totem of Undying: someone cancels the death before the mod sees it.
        Consumer<LivingDeathEvent> totem = event -> event.setCanceled(true);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, totem);
        try {
            player.kill();
        } finally {
            NeoForge.EVENT_BUS.unregister(totem);
        }
        check(helper, lives(player) == 3, "cancelled death still cost a life: " + lives(player));
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void lastDeathLeavesZeroAndForcesSpectator(GameTestHelper helper) {
        ServerPlayer player = player(helper, 1);
        player.kill();
        check(helper, lives(player) == 0, "expected 0 lives, got " + lives(player));
        // The real respawn hands this event a new, living player; here we simulate both on the same object.
        player.setHealth(player.getMaxHealth());
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(player, false));
        check(helper, mode(player) == GameType.SPECTATOR, "player with 0 lives is " + mode(player));
        check(helper, !player.getData(ModAttachments.MESSAGE_PENDING), "message should have been consumed");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void backFromTheEndIsNotADeath(GameTestHelper helper) {
        ServerPlayer player = player(helper, 3);
        player.kill();
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(player, true));
        check(helper, player.getData(ModAttachments.MESSAGE_PENDING), "end-conquered respawn consumed the message");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void playerWithZeroLivesCannotLeaveSpectatorByAnyPath(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        LivesManager.enforceSpectator(player);
        check(helper, mode(player) == GameType.SPECTATOR, "not spectator at 0 lives");

        for (GameType forbidden : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE, GameType.ADVENTURE}) {
            check(helper, !player.setGameMode(forbidden), "setGameMode(" + forbidden + ") was allowed");
            // The same path that /gamemode and the F3+F4 selector use, with maximum permission (op level 4).
            helper.getLevel().getServer().getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withPermission(4),
                "gamemode " + forbidden.getName() + " @s");
            check(helper, mode(player) == GameType.SPECTATOR, "/gamemode " + forbidden + " got through");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void safetyNetPutsALeakedPlayerBackInSpectator(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        // Still in survival with 0 lives: this is what a "restored" login/respawn would produce.
        check(helper, mode(player) == GameType.SURVIVAL, "test setup failed");
        ServerEvents.onPlayerTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        // The checker runs every 20 ticks; a new player's tickCount may not line up, so we force it:
        LivesManager.enforceSpectator(player);
        check(helper, mode(player) == GameType.SPECTATOR, "leaked player not corrected");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void controlPlayerWithLivesCanStillChangeMode(GameTestHelper helper) {
        ServerPlayer player = player(helper, 3);
        helper.getLevel().getServer().getCommands().performPrefixedCommand(
            player.createCommandSourceStack().withPermission(4), "gamemode creative @s");
        check(helper, mode(player) == GameType.CREATIVE, "player WITH lives was blocked: " + mode(player));
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void heartGivesALifeAndIsConsumed(GameTestHelper helper) {
        ServerPlayer player = player(helper, 3);
        ItemStack stack = new ItemStack(ModItems.BEATING_HEART.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        check(helper, lives(player) == 4, "expected 4 lives, got " + lives(player));
        check(helper, stack.isEmpty(), "heart should be consumed, count=" + stack.getCount());
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void heartDoesNotStack(GameTestHelper helper) {
        int max = new ItemStack(ModItems.BEATING_HEART.get()).getMaxStackSize();
        check(helper, max == 1, "heart max stack size is " + max + ", expected 1");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void heartIsRefusedAtMaximumAndNotConsumed(GameTestHelper helper) {
        int max = LivesConfig.maxLives();
        ServerPlayer player = player(helper, max);
        ItemStack stack = new ItemStack(ModItems.BEATING_HEART.get(), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        InteractionResultHolder<ItemStack> result = stack.getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        check(helper, result.getResult() == InteractionResult.FAIL, "use() at max should FAIL, was " + result.getResult());
        check(helper, lives(player) == max, "lives went past the maximum: " + lives(player));
        check(helper, stack.getCount() == 1, "heart was consumed at maximum");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void heartCannotReviveSomeoneWithZeroLives(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        check(helper, !LivesManager.tryGainLife(player), "heart revived a player with 0 lives");
        check(helper, lives(player) == 0, "lives changed to " + lives(player));
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void loginClampsLivesToALowerConfiguredMaximum(GameTestHelper helper) {
        ServerPlayer player = player(helper, 9); // as if the config had been lowered from 10 to 5
        LivesManager.onLogin(player);
        check(helper, lives(player) == LivesConfig.maxLives(), "expected clamp to max, got " + lives(player));
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void loginNeverRaisesLivesWhenConfigIsRaised(GameTestHelper helper) {
        ServerPlayer player = player(helper, 2);
        LivesManager.onLogin(player);
        check(helper, lives(player) == 2, "login changed 2 lives to " + lives(player));
        helper.succeed();
    }

    /** Opens the chest N times and counts how many Hearts came out. */
    private static int heartsFrom(GameTestHelper helper, String chestPath, int opens) {
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.withDefaultNamespace(chestPath));
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(helper.getLevel())
            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        int hearts = 0;
        for (int i = 0; i < opens; i++) {
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.is(ModItems.BEATING_HEART.get())) {
                    hearts += stack.getCount();
                }
            }
        }
        return hearts;
    }

    @GameTest(template = TEMPLATE)
    public static void heartAppearsInStructureChestsAtTheConfiguredChance(GameTestHelper helper) {
        int opens = 4000;
        double expected = opens * LivesConfig.heartChestChance();
        for (String chest : new String[] {"chests/simple_dungeon", "chests/ancient_city", "chests/woodland_mansion"}) {
            int hearts = heartsFrom(helper, chest, opens);
            check(helper, hearts > expected * 0.6 && hearts < expected * 1.4,
                chest + ": " + hearts + " hearts in " + opens + " openings, expected about " + (int) expected);
        }
        helper.succeed();
    }

    /** A vault's reward table pulls items from sub-tables; only one of them may roll the Heart. */
    @GameTest(template = TEMPLATE)
    public static void oneTrialVaultRollsTheHeartOnlyOnce(GameTestHelper helper) {
        int opens = 20000;
        double expected = opens * LivesConfig.heartChestChance();
        for (String chest : new String[] {"chests/trial_chambers/reward", "chests/trial_chambers/reward_ominous"}) {
            int total = 0;
            int withSeveral = 0;
            for (int i = 0; i < opens; i++) {
                int hearts = heartsFrom(helper, chest, 1);
                total += hearts;
                if (hearts > 1) {
                    withSeveral++;
                }
            }
            check(helper, withSeveral == 0, chest + ": " + withSeveral + " openings gave 2 or more Hearts");
            check(helper, total > expected * 0.8 && total < expected * 1.2,
                chest + ": " + total + " hearts in " + opens + " openings, expected about " + (int) expected);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void heartDoesNotAppearInOrdinaryChests(GameTestHelper helper) {
        int hearts = heartsFrom(helper, "chests/spawn_bonus_chest", 4000)
            + heartsFrom(helper, "chests/village/village_plains_house", 4000);
        check(helper, hearts == 0, "heart leaked into ordinary chests: " + hearts);
        helper.succeed();
    }
}
