package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.HudConfig;
import com.donotwasteyourlives.ModAttachments;
import com.donotwasteyourlives.client.ClientLivesState;
import com.donotwasteyourlives.client.HudLayout;
import com.donotwasteyourlives.client.HudPositionScreen;
import com.donotwasteyourlives.client.LivesHud;
import com.donotwasteyourlives.lives.LivesManager;
import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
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
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
  * CLIENT script for the position of the lives counter (development only; -Ddnwyl.smoke.hud=true):
  * the real J key, dragging, the 8 position buttons, "x15" on the right edge, writing of the config file.
  * Run: ./gradlew runSmokeHudClient
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientHudSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.hud");
    private static final String[] PRESETS = {"Top left", "Top", "Top right", "Left", "Right", "Bottom left", "Bottom", "Bottom right"};

    private enum State { CREATE_WORLD, IN_WORLD, DEFAULT_SHOT, PRESS_J, EDIT_SHOT, DRAG, DRAG_SHOT, PRESETS, X10, CLOSE_WITH_J, DONE }

    private static State state = State.CREATE_WORLD;
    private static int wait;
    private static int idx;

    private ClientHudSmokeTest() {}

    private static void go(State next) {
        state = next;
        wait = 0;
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "hud_" + name + ".png", mc.getMainRenderTarget(), msg -> {});
        LOG.info("[SMOKE-HUD] screenshot {}", name);
    }

    private static void pressKey(Minecraft mc, int key) {
        long window = mc.getWindow().getWindow();
        int scan = GLFW.glfwGetKeyScancode(key);
        mc.keyboardHandler.keyPress(window, key, scan, GLFW.GLFW_PRESS, 0);
        mc.keyboardHandler.keyPress(window, key, scan, GLFW.GLFW_RELEASE, 0);
    }

    private static Button button(HudPositionScreen screen, String label) {
        for (var child : screen.children()) {
            if (child instanceof Button b && b.getMessage().equals(Component.translatable(labelKey(label)))) {
                return b;
            }
        }
        throw new IllegalStateException("button not found: " + label);
    }

    private static String labelKey(String label) {
        return "screen.donotwasteyourlives.hud." + label.toLowerCase().replace(' ', '_');
    }

    private static String file(String name) {
        return name.toLowerCase().replace(' ', '_');
    }

    private static void logPos(Minecraft mc, String label) {
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int ew = LivesHud.elementWidth(mc);
        LOG.info("[SMOKE-HUD] {}: fx={} fy={} scale={} opacity={} pixel=({}, {}) screen={}x{} elementWidth={}", label, HudConfig.x(), HudConfig.y(),
            HudConfig.scale(), HudConfig.opacity(),
            HudLayout.pixelX(HudConfig.x(), w, ew), HudLayout.pixelY(HudConfig.y(), h, LivesHud.elementHeight()), w, h, ew);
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
                    LevelSettings settings = new LevelSettings("hud" + System.currentTimeMillis(), GameType.SURVIVAL,
                        false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings,
                        WorldOptions.defaultWithRandomSeed(), WorldPresets::createNormalWorldDimensions, mc.screen);
                    go(State.IN_WORLD);
                }
            }
            case IN_WORLD -> {
                if (playing && mc.screen == null && ++wait > 100) {
                    HudConfig.save(0, 0); // starts from the default, even if an earlier test left another value
                    mc.options.pauseOnLostFocus = false; // without focus the game opens the pause menu and the J key is ignored
                    go(State.DEFAULT_SHOT);
                }
            }
            case DEFAULT_SHOT -> {
                if (++wait == 10) {
                    logPos(mc, "default (expected pixel 6,6)");
                    shot(mc, "01_default_top_left");
                }
                if (wait > 20) {
                    go(State.PRESS_J);
                }
            }
            case PRESS_J -> {
                if (wait == 0) {
                    pressKey(mc, GLFW.GLFW_KEY_J);
                }
                if (++wait > 6) {
                    LOG.info("[SMOKE-HUD] after J: screen={} (expected HudPositionScreen)", mc.screen == null ? null : mc.screen.getClass().getSimpleName());
                    go(State.EDIT_SHOT);
                }
            }
            case EDIT_SHOT -> {
                if (++wait == 8) {
                    shot(mc, "02_edit_screen");
                }
                if (wait > 14) {
                    go(State.DRAG);
                }
            }
            case DRAG -> {
                if (mc.screen instanceof HudPositionScreen screen) {
                    int w = mc.getWindow().getGuiScaledWidth();
                    int h = mc.getWindow().getGuiScaledHeight();
                    int ew = LivesHud.elementWidth(mc);
                    double cx = HudLayout.pixelX(HudConfig.x(), w, ew) + 10;
                    double cy = HudLayout.pixelY(HudConfig.y(), h, LivesHud.elementHeight()) + 9;
                    boolean clicked = screen.mouseClicked(cx, cy, 0);
                    screen.mouseDragged(w * 0.7, h * 0.3, 0, 0, 0);
                    screen.mouseReleased(w * 0.7, h * 0.3, 0);
                    LOG.info("[SMOKE-HUD] drag: clickedCounter={}", clicked);
                    logPos(mc, "after drag (expected near 0.7/0.3 of the free space)");
                }
                go(State.DRAG_SHOT);
            }
            case DRAG_SHOT -> {
                if (++wait == 8) {
                    shot(mc, "03_dragged");
                }
                if (wait > 14) {
                    idx = 0;
                    go(State.PRESETS);
                }
            }
            case PRESETS -> {
                if (wait == 0 && mc.screen instanceof HudPositionScreen screen) {
                    button(screen, PRESETS[idx]).onPress();
                    logPos(mc, "preset " + PRESETS[idx]);
                }
                if (++wait == 8) {
                    shot(mc, "04_preset_" + file(PRESETS[idx]));
                }
                if (wait > 12) {
                    if (++idx >= PRESETS.length) {
                        go(State.X10);
                    } else {
                        wait = 0;
                    }
                }
            }
            case X10 -> {
                if (wait == 0) {
                    // Client only: fakes 15/15 lives to see whether "x15" fits on the right edge (the heart must not move).
                    ClientLivesState.update(15, 15);
                    // And at the maximum size (300%) and with 60% opacity: on the J key screen the counter stays solid and the frame follows the size,
                    // and on the real HUD (after closing) it shows up big and translucent, still inside the edge.
                    HudConfig.setScale(3.0);
                    HudConfig.setOpacity(0.6);
                    if (mc.screen instanceof HudPositionScreen screen) {
                        button(screen, "Top right").onPress();
                    }
                    logPos(mc, "x15 at top right, size 300%, opacity 60% (expect pixel x + elementWidth <= screen width - 6)");
                }
                if (++wait == 8) {
                    shot(mc, "05_x15_top_right");
                }
                if (wait > 14) {
                    go(State.CLOSE_WITH_J);
                }
            }
            case CLOSE_WITH_J -> {
                if (wait == 0) {
                    // Closes with the same key and checks the real HUD (without the screen), in the corner chosen last.
                    pressKey(mc, GLFW.GLFW_KEY_J);
                }
                if (++wait == 10) {
                    LOG.info("[SMOKE-HUD] after second J: screen={} (expected null)", mc.screen);
                    logPos(mc, "after close");
                    shot(mc, "06_closed_x15_top_right");
                    // the author's steps of 25% that are not whole numbers (75, 125, 175): full-size screenshots of the real HUD at the top left, to look at the pixel art
                    ClientLivesState.update(5, 5);
                    HudConfig.set(0, 0);
                    HudConfig.setOpacity(1.0);
                    HudConfig.setScale(0.75);
                    HudConfig.saveFile(); // the file is written too: NeoForge reloads a changed file and would undo a value kept only in memory
                }
                if (wait == 18) {
                    logPos(mc, "size 75%");
                    shot(mc, "06b_size_75");
                    HudConfig.setScale(1.25);
                    HudConfig.saveFile();
                }
                if (wait == 26) {
                    logPos(mc, "size 125%");
                    shot(mc, "06c_size_125");
                    HudConfig.setScale(1.75);
                    HudConfig.saveFile();
                }
                if (wait == 34) {
                    logPos(mc, "size 175%");
                    shot(mc, "06d_size_175");
                    HudConfig.setScale(1.0); // back to the normal size before anything is saved
                    // and the middle of the bottom: does it sit on top of the hotbar?
                    HudConfig.save(0.5, 1.0);
                }
                if (wait == 44) {
                    shot(mc, "07_bottom_center_over_hotbar");
                    HudConfig.save(0, 0);
                    go(State.DONE);
                }
            }
            case DONE -> {
                if (++wait > 15) {
                    LOG.info("[SMOKE-HUD] DONE");
                    mc.stop();
                }
            }
        }
    }
}
