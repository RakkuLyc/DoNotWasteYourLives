package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.ModItems;
import com.donotwasteyourlives.lives.LivesManager;
import com.mojang.logging.LogUtils;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

/**
  * CLIENT script for the item (development only; -Ddnwyl.smoke.item=true):
  * icon in the inventory, holding the item to the end, trying to use it at the maximum. Run: ./gradlew runSmokeItemClient
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientItemSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.item");
    private static final int HOLD_TICKS = 6; // one click: the effect is immediate; it only waits a little before moving on

    private enum State { CREATE_WORLD, IN_WORLD, SETUP, INVENTORY, USE_START, USE_HOLD, USE_CHECK, NEXT_SETUP, FULL_SETUP, FULL_USE, FULL_CHECK, GROUP_SETUP, GROUP_USE, GROUP_CHECK, DEAD_SETUP, DEAD_SHOT, REVIVE, REVIVE_CHECK, NOBODY_SETUP, NOBODY_USE, NOBODY_CHECK, RESTORED_SHOT, DONE }

    private static State state = State.CREATE_WORLD;
    private static int wait;
    private static int idx;
    /** Starting lives of each use: the "Nice." must get lighter at each step. */
    private static final int[] START_LIVES = {1, 2, 3, 4};

    private ClientItemSmokeTest() {}

    private static void go(State next) {
        state = next;
        wait = 0;
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "item_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
        LOG.info("[SMOKE-ITEM] screenshot {}", name);
    }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().get(0)));
    }

    private static void logState(Minecraft mc, String label) {
        onServer(mc, p -> LOG.info("[SMOKE-ITEM] {}: lives={} hearts_in_hand={}", label,
            p.getData(ModAttachments.LIVES), p.getMainHandItem().getCount()));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean playing = mc.player != null && mc.level != null;
        switch (state) {
            case CREATE_WORLD -> {
                if (!playing && mc.screen instanceof TitleScreen && ++wait > 40) {
                    LevelSettings settings = new LevelSettings("item" + System.currentTimeMillis(), GameType.SURVIVAL,
                        false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions, mc.screen);
                    go(State.IN_WORLD);
                }
            }
            case IN_WORLD -> {
                if (playing && mc.screen == null && ++wait > 100) {
                    go(State.SETUP);
                }
            }
            case SETUP -> {
                // 3 lives (of 5) and 1 heart in hand (does not stack). The sync sends the new value to the client.
                onServer(mc, p -> {
                    p.setData(ModAttachments.LIVES, START_LIVES[0]);
                    p.getInventory().setItem(p.getInventory().selected, new ItemStack(ModItems.BEATING_HEART.get()));
                    LivesManager.sync(p);
                    // Simulates the message of a previous death (short title + subtitle) to prove it does not reappear.
                    p.connection.send(new ClientboundSetTitlesAnimationPacket(2, 6, 2));
                    p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("STALE SUBTITLE")));
                    p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("OLD TITLE")));
                });
                go(State.INVENTORY);
            }
            case INVENTORY -> {
                if (wait == 10) {
                    mc.setScreen(new InventoryScreen(mc.player));
                }
                if (wait == 30) {
                    shot(mc, "01_inventory_icon_x3");
                    mc.player.closeContainer();
                }
                if (++wait > 45) {
                    go(State.USE_START);
                }
            }
            case USE_START -> {
                // As the player does it: ONE right click (the item acts at once, no holding).
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                LOG.info("[SMOKE-ITEM] started using, client isUsingItem={}", mc.player.isUsingItem());
                go(State.USE_HOLD);
            }
            case USE_HOLD -> {
                ++wait;
                if (wait == 3) {
                    shot(mc, "02_holding_mid_use");
                }
                if (wait >= HOLD_TICKS) {
                    go(State.USE_CHECK);
                }
            }
            case USE_CHECK -> {
                if (++wait == 6) {
                    shot(mc, "03_after_use_from_" + START_LIVES[idx]);
                    logState(mc, "after use starting at " + START_LIVES[idx] + " (expected lives=" + (START_LIVES[idx] + 1) + " hearts=0)");
                }
                if (wait > 30) {
                    go(++idx < START_LIVES.length ? State.NEXT_SETUP : State.FULL_SETUP);
                }
            }
            case NEXT_SETUP -> {
                if (wait == 0) {
                    int lives = START_LIVES[idx];
                    onServer(mc, p -> {
                        p.setData(ModAttachments.LIVES, lives);
                        p.getInventory().setItem(p.getInventory().selected, new ItemStack(ModItems.BEATING_HEART.get()));
                        LivesManager.sync(p);
                    });
                }
                if (++wait > 12) {
                    go(State.USE_START);
                }
            }
            case FULL_SETUP -> {
                onServer(mc, p -> {
                    p.setData(ModAttachments.LIVES, 5);
                    p.getInventory().setItem(p.getInventory().selected, new ItemStack(ModItems.BEATING_HEART.get()));
                    LivesManager.sync(p);
                });
                go(State.FULL_USE);
            }
            case FULL_USE -> {
                if (++wait == 15) {
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    LOG.info("[SMOKE-ITEM] tried at max, client isUsingItem={}", mc.player.isUsingItem());
                }
                if (wait == 20) {
                    shot(mc, "04_at_max_refused");
                    go(State.FULL_CHECK);
                }
            }
            case FULL_CHECK -> {
                if (++wait == 30) {
                    logState(mc, "after use at max (expected lives=5 hearts=1)");
                    go(State.GROUP_SETUP);
                }
            }
            case GROUP_SETUP -> {
                // Glorified Heart: the player has 2 lives; the item is decided on the server.
                if (wait == 0) {
                    onServer(mc, p -> {
                        p.setData(ModAttachments.LIVES, 2);
                        p.getInventory().setItem(p.getInventory().selected, new ItemStack(ModItems.GLORIFIED_HEART.get()));
                        LivesManager.sync(p);
                    });
                    LOG.info("[SMOKE-ITEM] names on the client: '{}' / '{}'",
                        new ItemStack(ModItems.BEATING_HEART.get()).getHoverName().getString(),
                        new ItemStack(ModItems.GLORIFIED_HEART.get()).getHoverName().getString());
                }
                if (wait == 10) {
                    mc.setScreen(new InventoryScreen(mc.player));
                }
                if (wait == 30) {
                    shot(mc, "05_glorified_inventory_icon");
                    mc.player.closeContainer();
                }
                if (++wait > 45) {
                    go(State.GROUP_USE);
                }
            }
            case GROUP_USE -> {
                if (wait == 0) {
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    LOG.info("[SMOKE-ITEM] glorified: started using, client isUsingItem={}", mc.player.isUsingItem());
                }
                if (wait == 3) {
                    shot(mc, "06_glorified_holding");
                }
                if (++wait >= HOLD_TICKS) {
                    go(State.GROUP_CHECK);
                }
            }
            case GROUP_CHECK -> {
                if (++wait == 6) {
                    shot(mc, "07_glorified_after_use");
                    logState(mc, "after Glorified Heart from 2 (expected lives=3 hearts=0)");
                }
                if (wait > 30) {
                    go(State.DEAD_SETUP);
                }
            }
            case DEAD_SETUP -> {
                // Simulates "being at 0 lives locked in spectator" and, in the next step, another player using the item.
                onServer(mc, p -> {
                    p.setData(ModAttachments.LIVES, 0);
                    p.getInventory().clearContent();
                    LivesManager.enforceSpectator(p);
                    LivesManager.sync(p);
                    LOG.info("[SMOKE-ITEM] dead: lives={} mode={}", LivesManager.getLives(p), p.gameMode.getGameModeForPlayer());
                });
                go(State.DEAD_SHOT);
            }
            case DEAD_SHOT -> {
                if (++wait == 40) {
                    shot(mc, "08_dead_spectator_x0");
                    go(State.REVIVE);
                }
            }
            case REVIVE -> {
                if (wait == 0) {
                    onServer(mc, p -> {
                        LivesManager.GroupResult r = LivesManager.restoreGroup(p, java.util.List.of(p));
                        LOG.info("[SMOKE-ITEM] restoreGroup on the dead player: {} lives={} mode={}", r,
                            LivesManager.getLives(p), p.gameMode.getGameModeForPlayer());
                    });
                }
                if (++wait == 30) {
                    shot(mc, "09_revived_x1");
                    go(State.REVIVE_CHECK);
                }
            }
            case REVIVE_CHECK -> {
                // waits more than 20 ticks: the spectator safety net must not give the player back
                if (++wait == 50) {
                    shot(mc, "10_revived_after_safety_net");
                    onServer(mc, p -> LOG.info("[SMOKE-ITEM] revived 2s later: lives={} mode={}", LivesManager.getLives(p),
                        p.gameMode.getGameModeForPlayer()));
                    go(State.NOBODY_SETUP);
                }
            }
            case NOBODY_SETUP -> {
                // Alone and with maximum lives: nobody needs it; the item must stay in hand and show the message.
                onServer(mc, p -> {
                    p.setData(ModAttachments.LIVES, 5);
                    p.getInventory().setItem(p.getInventory().selected, new ItemStack(ModItems.GLORIFIED_HEART.get()));
                    LivesManager.sync(p);
                });
                if (++wait > 15) {
                    go(State.NOBODY_USE);
                }
            }
            case NOBODY_USE -> {
                if (wait == 0) {
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
                if (++wait >= HOLD_TICKS) {
                    go(State.NOBODY_CHECK);
                }
            }
            case NOBODY_CHECK -> {
                if (++wait == 4) {
                    shot(mc, "11_glorified_nobody_needs");
                    logState(mc, "Glorified Heart with everybody full (expected lives=5 hearts=1)");
                }
                if (wait > 25) {
                    go(State.RESTORED_SHOT);
                }
            }
            case RESTORED_SHOT -> {
                // Real text of the notice (a solo player has no other players; the rule of when to show it is the GameTest's).
                if (wait == 0) {
                    onServer(mc, p -> {
                        p.displayClientMessage(com.donotwasteyourlives.item.GlorifiedHeartItem.restoredMessage(3), true);
                    });
                }
                if (++wait == 8) {
                    shot(mc, "12_restored_message");
                }
                if (wait > 14) {
                    onServer(mc, p -> p.displayClientMessage(com.donotwasteyourlives.item.GlorifiedHeartItem.restoredMessage(1), true));
                }
                if (wait == 22) {
                    shot(mc, "13_restored_message_one");
                    go(State.DONE);
                }
            }
            case DONE -> {
                if (++wait > 15) {
                    LOG.info("[SMOKE-ITEM] DONE");
                    mc.stop();
                }
            }
        }
    }
}
