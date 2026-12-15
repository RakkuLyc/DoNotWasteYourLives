package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.HudConfig;
import com.donotwasteyourlives.client.ClientLivesState;
import com.donotwasteyourlives.client.config.ConfigPage;
import com.donotwasteyourlives.client.config.ConfigScreen;
import com.donotwasteyourlives.client.config.HeartsPage;
import com.donotwasteyourlives.client.config.InterfacePage;
import com.donotwasteyourlives.client.config.LivesPage;
import com.donotwasteyourlives.client.config.StructuresPage;
import com.donotwasteyourlives.worldgen.RarityPreset;
import com.donotwasteyourlives.lives.LivesManager;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import com.donotwasteyourlives.client.config.RarityMap;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.ModListScreen;
import net.neoforged.neoforge.client.gui.widget.ModListWidget;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * CLIENT script for the config screen (development only; -Ddnwyl.smoke.config=true, own folder run/smoke-config).
 * Run it twice: the first run edits, cancels, applies 500/500 and leaves a marker file; the second run (after a real restart) checks that
 * the screen opens with 500/500, then restores the defaults. Run: ./gradlew runSmokeConfigClient (twice).
 */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID, value = Dist.CLIENT)
public final class ClientConfigSmokeTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("dnwyl.smoke.config");
    private static final String K = "screen.donotwasteyourlives.config.";

    private static int tick;
    private static int step;
    private static boolean phase2;
    private static RarityMap.Markers reference;
    private static long requestedAt;

    private ClientConfigSmokeTest() {}

    private static Path marker(Minecraft mc) {
        return mc.gameDirectory.toPath().resolve("config-smoke-phase2.marker");
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "config_" + (phase2 ? "p2_" : "") + name + ".png", mc.getMainRenderTarget(), msg -> {});
        LOG.info("[SMOKE-CONFIG] screenshot {}", name);
    }

    private static void pressKey(Minecraft mc, int key) {
        long window = mc.getWindow().getWindow();
        int scan = GLFW.glfwGetKeyScancode(key);
        mc.keyboardHandler.keyPress(window, key, scan, GLFW.GLFW_PRESS, 0);
        mc.keyboardHandler.keyPress(window, key, scan, GLFW.GLFW_RELEASE, 0);
    }

    private static Button button(Screen screen, Component message) {
        for (var child : screen.children()) {
            if (child instanceof Button b && b.getMessage().equals(message)) {
                return b;
            }
        }
        throw new IllegalStateException("button not found: " + message.getString() + " on " + screen.getClass().getSimpleName());
    }

    /** Title screen -> Mods -> select this mod -> Config, the way a player does it. */
    private static void openThroughModList(Minecraft mc) {
        ModListScreen list = new ModListScreen(mc.screen);
        mc.setScreen(list);
        configFromModList(mc, list);
    }

    private static void configFromModList(Minecraft mc, ModListScreen list) {
        for (var child : list.children()) {
            if (child instanceof ModListWidget w) {
                for (ModListWidget.ModEntry e : w.children()) {
                    if (e.getInfo().getModId().equals(DoNotWasteYourLives.MOD_ID)) {
                        list.setSelected(e);
                    }
                }
            }
        }
        Button config = button(list, Component.translatable("fml.menu.mods.config"));
        LOG.info("[SMOKE-CONFIG] mod list: config button active={}", config.active);
        config.onPress();
        LOG.info("[SMOKE-CONFIG] after Config: screen={}", mc.screen == null ? null : mc.screen.getClass().getSimpleName());
    }

    private static void state(Minecraft mc, String label) {
        if (mc.screen instanceof ConfigScreen s) {
            RarityMap.Snapshot snap = s.map().latest();
            LOG.info("[SMOKE-CONFIG] {}: terrain drawn in {} ms", label, String.format("%.1f", s.map().lastTerrainNanos / 1e6));
            LOG.info("[SMOKE-CONFIG] {}: pending lab={} bunker={} valid={} changes={} apply={} labText='{}' slider='{}' zoom={} map={}x{} sim={}",
                label, s.pendingLab(), s.pendingBunker(), s.isValid(), s.hasChanges(), s.applyButton().active, s.labBox().getValue(),
                s.labSlider().getMessage().getString(), RarityMap.VIEW_SIZES[s.zoom()], s.mapWidth(), s.mapHeight(),
                snap == null ? "none" : String.format("labs=%d dropped=%d bunkers=%d %.1fms (request %d/%d)", snap.result().labCount(),
                    snap.result().droppedLabCount(), snap.result().bunkerCount(), snap.result().nanos() / 1e6,
                    snap.request().labBlocks(), snap.request().bunkerBlocks()));
        } else {
            LOG.info("[SMOKE-CONFIG] {}: screen={}", label, mc.screen == null ? null : mc.screen.getClass().getSimpleName());
        }
        LOG.info("[SMOKE-CONFIG] {}: config in memory lab={} bunker={}", label, LivesConfig.labSpacingBlocks(), LivesConfig.bunkerSpacingBlocks());
    }

    private static void logFile(Minecraft mc, String label) {
        StringBuilder out = new StringBuilder();
        for (String file : new String[] {"donotwasteyourlives-common.toml", "donotwasteyourlives-client.toml"}) {
            try {
                for (String line : Files.readAllLines(mc.gameDirectory.toPath().resolve("config/" + file))) {
                    String t = line.trim();
                    if (!t.isEmpty() && !t.startsWith("#") && t.contains("=")) {
                        out.append(t.replace(" ", "")).append("  ");
                    }
                }
            } catch (IOException e) {
                out.append(file).append(": cannot read (").append(e).append(")  ");
            }
        }
        LOG.info("[SMOKE-CONFIG] {} files: {}", label, out.toString().trim());
    }

    private static void presets(Minecraft mc, String label) {
        if (!(mc.screen instanceof ConfigScreen s)) {
            LOG.info("[SMOKE-CONFIG] {}: screen={}", label, mc.screen == null ? null : mc.screen.getClass().getSimpleName());
            return;
        }
        StructuresPage p = s.structures();
        StringBuilder buttons = new StringBuilder();
        for (RarityPreset preset : RarityPreset.values()) {
            Button b = p.presetButton(preset);
            buttons.append(String.format("%s='%s'@%d,%d %dx%d visible=%s  ", preset, b.getMessage().getString(), b.getX(), b.getY(), b.getWidth(),
                b.getHeight(), b.visible));
        }
        LOG.info("[SMOKE-CONFIG] {}: chosen={} pending lab={} bunker={} valid={} changes={} apply={} | {}", label,
            p.selectedPreset() == null ? "NONE" : p.selectedPreset(), p.pendingLab(), p.pendingBunker(), p.isValid(), s.hasChanges(),
            s.applyButton().active, buttons);
    }

    private static void pages(Minecraft mc, String label) {
        if (!(mc.screen instanceof ConfigScreen s)) {
            LOG.info("[SMOKE-CONFIG] {}: screen={}", label, mc.screen == null ? null : mc.screen.getClass().getSimpleName());
            return;
        }
        LivesPage l = s.lives();
        HeartsPage h = s.hearts();
        InterfacePage i = s.hud();
        LOG.info("[SMOKE-CONFIG] {}: page={} | lives start='{}'({}) max='{}'({}) effective={} incompatible={} fixButtons={} | hearts '{}'({}) \"{}\""
                + " | hud x='{}' y='{}' size='{}' opacity='{}' | changes={} valid={} apply={} defaults={} cancel='{}'",
            label, s.currentPage().id(), l.start().box() == null ? "-" : l.start().box().getValue(), l.start().valid(),
            l.max().box() == null ? "-" : l.max().box().getValue(), l.max().valid(), l.effectiveStart(), l.incompatible(),
            l.lowerStartButton() != null && l.lowerStartButton().visible, h.chance().box() == null ? "-" : h.chance().box().getValue(),
            h.chance().valid(), h.sentence(), i.x().box() == null ? "-" : i.x().box().getValue(), i.y().box() == null ? "-" : i.y().box().getValue(),
            i.size().box() == null ? "-" : i.size().box().getValue(), i.opacity().box() == null ? "-" : i.opacity().box().getValue(),
            s.hasChanges(), s.isValid(), s.applyButton().active, s.defaultsButton().active, s.cancelButton().getMessage().getString());
    }

    private static void select(ConfigScreen s, ConfigPage page) {
        s.select(page);
    }

    private static void resize(Minecraft mc, int w, int h, int scale) {
        mc.options.guiScale().set(scale);
        GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), w, h);
        mc.resizeDisplay();
    }

    /** Wait until the preview finished the current request (or 200 ticks). */
    private static boolean ready(ConfigScreen s) {
        if (s.currentPage() != s.structures()) {
            return true; // the map only computes while its page is shown
        }
        RarityMap.Snapshot snap = s.map().latest();
        return snap != null && snap.request().labBlocks() == s.pendingLab() && snap.request().bunkerBlocks() == s.pendingBunker()
            && snap.request().width() == s.mapWidth() && snap.request().height() == s.mapHeight()
            && snap.request().blocksPerPixel() == RarityMap.blocksPerPixel(s.zoom(), s.mapWidth(), s.mapHeight());
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        tick++;
        if (step == 0) {
            if (mc.screen instanceof TitleScreen && tick > 60) {
                phase2 = Files.exists(marker(mc));
                LOG.info("[SMOKE-CONFIG] phase {}", phase2 ? 2 : 1);
                if (!phase2) {
                    LivesConfig.setSpacing(LivesConfig.DEFAULT_LAB_SPACING, LivesConfig.DEFAULT_BUNKER_SPACING); // known start
                    // values the player set by hand: Apply on another page must leave them exactly as they are
                    LivesConfig.setStartingLives(7);
                    LivesConfig.setMaxLives(5);
                    LivesConfig.setHeartChestChance(0.0537);
                    LivesConfig.save();
                    HudConfig.save(0.48372, 0.1); // a fraction the J-key screen could store; the page shows it as 48.4 / 10
                }
                logFile(mc, "start");
                openThroughModList(mc);
                next();
            }
            return;
        }
        if (--wait > 0) {
            return;
        }
        ConfigScreen s = mc.screen instanceof ConfigScreen c ? c : null;
        if (s != null && !ready(s) && waited++ < 200) {
            wait = 1;
            return;
        }
        waited = 0;
        if (s != null) {
            lastScreen = s;
        }
        if (phase2) {
            phase2(mc, s != null ? s : lastScreen); // a confirmation may be on top of the config screen
        } else {
            phase1(mc, s);
        }
    }

    private static int wait;
    private static int waited;
    private static int worldTicks;
    private static ConfigScreen lastScreen;

    private static void next() {
        step++;
        wait = 8;
    }

    private static void phase1(Minecraft mc, ConfigScreen s) {
        switch (step) {
            case 1 -> {
                state(mc, "opened (expect 640/960, default zoom 8192)");
                reference = s.map().latest().markers();
                shot(mc, "01_default_640_960");
                s.labBox().setValue("2000");
                s.bunkerBox().setValue("3000");
                requestedAt = System.nanoTime();
            }
            case 2 -> {
                state(mc, "typed 2000/3000 (preview updated before Apply)");
                shot(mc, "02_rare_2000_3000_same_zoom");
                s.labBox().setValue("640");
                s.bunkerBox().setValue("960");
            }
            case 3 -> {
                state(mc, "back to 640/960");
                LOG.info("[SMOKE-CONFIG] same distribution as at the start: {}", Arrays.equals(reference.labs(), s.map().latest().markers().labs())
                    && Arrays.equals(reference.bunkers(), s.map().latest().markers().bunkers())
                    && Arrays.equals(reference.dropped(), s.map().latest().markers().dropped()));
                var slider = s.labSlider();
                slider.mouseClicked(slider.getX() + slider.getWidth() * 0.25, slider.getY() + 10, 0);
                slider.mouseReleased(slider.getX() + slider.getWidth() * 0.25, slider.getY() + 10, 0);
            }
            case 4 -> {
                state(mc, "slider clicked at 25% (field must follow the slider)");
                shot(mc, "03_slider_25pct");
                s.setLayers(false, true);
            }
            case 5 -> {
                state(mc, "labs layer hidden");
                shot(mc, "04_labs_hidden");
                s.setLayers(true, false);
            }
            case 6 -> {
                state(mc, "bunkers layer hidden (simulation unchanged)");
                shot(mc, "05_bunkers_hidden");
                s.setLayers(true, true);
                s.labBox().setValue("16000");
                s.bunkerBox().setValue("16000");
                s.setZoom(RarityMap.VIEW_SIZES.length - 1);
            }
            case 7 -> {
                state(mc, "16000/16000 at the widest zoom 65536");
                shot(mc, "06_16000_zoom_65536");
                s.labBox().setValue("128");
                s.bunkerBox().setValue("128");
                requestedAt = System.nanoTime();
            }
            case 8 -> {
                state(mc, String.format("128/128 at zoom 65536 (ready %.0f ms after the edit)", (System.nanoTime() - requestedAt) / 1e6));
                shot(mc, "07_128_zoom_65536_grouped");
                s.bunkerBox().setValue("960");
                s.setZoom(RarityMap.DEFAULT_ZOOM);
            }
            case 9 -> {
                state(mc, "128/960 at 8192");
                shot(mc, "08_128_960");
                s.labBox().setValue("12");
            }
            case 10 -> {
                state(mc, "invalid '12' (expect valid=false, apply=false, preview still 128)");
                shot(mc, "09_invalid_12");
                s.labBox().setValue("");
                state(mc, "empty field");
                pressKey(mc, GLFW.GLFW_KEY_ESCAPE);
            }
            case 11 -> {
                state(mc, "after Esc with changes (expect ConfirmScreen)");
                shot(mc, "10_esc_confirm");
                if (mc.screen instanceof ConfirmScreen c) {
                    button(c, Component.translatable(K + "discard.no")).onPress();
                }
            }
            case 12 -> {
                state(mc, "after Keep editing (expect ConfigScreen, field still empty)");
                s.defaultsButton().onPress();
            }
            case 13 -> {
                state(mc, "after Restore defaults (expect 640/960, valid, no changes)");
                shot(mc, "11_defaults");
                s.labBox().setValue("500");
                s.cancelButton().onPress();
            }
            case 14 -> {
                state(mc, "Cancel with 500 pending (expect ConfirmScreen)");
                if (mc.screen instanceof ConfirmScreen c) {
                    button(c, Component.translatable(K + "discard.yes")).onPress();
                }
            }
            case 15 -> {
                state(mc, "after Discard (expect ModListScreen, config still 640/960)");
                logFile(mc, "after discard");
                mc.setScreen(new TitleScreen());
                openThroughModList(mc);
            }
            case 16 -> {
                state(mc, "reopened (expect 640/960)");
                s.labBox().setValue("500");
                s.bunkerBox().setValue("500");
                s.applyButton().onPress();
            }
            case 17 -> {
                state(mc, "after Apply 500/500 (expect no changes, config 500/500)");
                logFile(mc, "after apply (expect startingLives=7, heartChestChance=0.0537, hudX=0.48372 and hudY=0.1 untouched)");
                shot(mc, "12_applied_500_500");
                resize(mc, 1280, 720, 2);
            }
            case 18 -> {
                state(mc, "window 1280x720 scale 2");
                shot(mc, "13_1280x720_scale2");
                resize(mc, 1920, 1080, 2);
            }
            case 19 -> {
                state(mc, "window 1920x1080 scale 2");
                shot(mc, "14_1920x1080_scale2");
                resize(mc, 1920, 1080, 4);
            }
            case 20 -> {
                state(mc, "window 1920x1080 scale 4");
                shot(mc, "15_1920x1080_scale4");
                resize(mc, 1920, 1080, 1);
            }
            case 21 -> {
                state(mc, "window 1920x1080 scale 1 (largest map)");
                shot(mc, "15b_1920x1080_scale1");
                s.setZoom(s.zoom() + 1);
            }
            case 22 -> {
                state(mc, "largest map after one zoom step");
                s.setZoom(s.zoom() - 1);
                resize(mc, 854, 480, 1);
            }
            case 23 -> {
                state(mc, "window 854x480 scale 1");
                shot(mc, "16_854x480_scale1");
                resize(mc, 854, 480, 0);
            }
            case 24 -> {
                state(mc, "window 854x480 auto scale (small: column scrolls)");
                shot(mc, "17_854x480_auto_top");
                s.mouseScrolled(s.width - 20, s.height - 40, 0, -10);
                state(mc, "scrolled down");
                shot(mc, "18_854x480_auto_scrolled");
            }
            case 25 -> {
                resize(mc, 1280, 720, 2);
                select(s, s.lives());
            }
            case 26 -> {
                pages(mc, "Lives page (file: start 7 > max 5: expect warning, effective 5, fix buttons)");
                shot(mc, "19_lives_incompatible");
                s.lives().lowerStartButton().onPress();
            }
            case 27 -> {
                pages(mc, "after 'Start = 5' (expect start 5, no warning)");
                shot(mc, "20_lives_5_5");
                s.lives().max().box().setValue("15");
                s.lives().start().box().setValue("8");
            }
            case 28 -> {
                pages(mc, "start 8, max 15");
                shot(mc, "21_lives_8_15");
                s.lives().start().box().setValue("0");
            }
            case 29 -> {
                pages(mc, "start '0' (expect invalid, apply off)");
                shot(mc, "22_lives_invalid");
                pressKey(mc, GLFW.GLFW_KEY_ESCAPE);
            }
            case 30 -> {
                state(mc, "Esc with an invalid Lives field (expect ConfirmScreen)");
                if (mc.screen instanceof ConfirmScreen c) {
                    button(c, Component.translatable(K + "discard.no")).onPress();
                }
            }
            case 31 -> {
                s.lives().start().box().setValue("3");
                select(s, s.hearts());
            }
            case 32 -> {
                pages(mc, "Hearts page (file 0.0537: expect 5.4, about 1 in 19)");
                shot(mc, "23_hearts_from_file");
                s.hearts().chance().box().setValue("5");
            }
            case 33 -> {
                pages(mc, "hearts 5 (expect exactly 1 in 20)");
                shot(mc, "24_hearts_5");
                s.hearts().chance().box().setValue("0");
            }
            case 34 -> {
                pages(mc, "hearts 0 (expect never)");
                shot(mc, "25_hearts_0");
                s.hearts().chance().box().setValue("100");
                pages(mc, "hearts 100 (expect every chest)");
                s.hearts().chance().box().setValue("101");
                pages(mc, "hearts 101 (expect invalid)");
                s.hearts().chance().box().setValue("33,3");
            }
            case 35 -> {
                pages(mc, "hearts '33,3' typed with a comma (expect valid, about 1 in 3)");
                shot(mc, "26_hearts_33_3");
                var slider = s.hearts().chance().slider();
                slider.mouseClicked(slider.getX() + slider.getWidth() * 0.5, slider.getY() + 10, 0);
                slider.mouseReleased(slider.getX() + slider.getWidth() * 0.5, slider.getY() + 10, 0);
                pages(mc, "hearts slider clicked at 50% (quadratic: expect 25)");
                s.hearts().chance().box().setValue("33.3");
                select(s, s.hud());
            }
            case 36 -> {
                pages(mc, "Interface page (file 0.48372 / 0.1: expect 48.4 / 10)");
                s.hud().y().box().setValue("20");
                s.applyButton().onPress();
                logFile(mc, "after Apply with only the vertical position changed (expect hudX=0.48372 kept, hudY=0.2)");
                s.hud().restoreDefaults();
                pages(mc, "Interface restored to 0/0 (not applied)");
                shot(mc, "27_hud_default");
                // drag in the copy of the screen: from the counter to the lower right
                var hx = s.hud().x().box();
                int top = hx.getY() - 21 - 8; // the copy ends 8 px above the first control
                int left = s.hud().x().slider().getX();
                s.mouseClicked(left + 10, top - 60, 0);
                s.mouseDragged(left + 200, top - 10, 0, 190, 50);
                s.mouseReleased(left + 200, top - 10, 0);
            }
            case 37 -> {
                pages(mc, "after a drag to the lower right of the copy");
                shot(mc, "28_hud_dragged");
                s.hud().x().box().setValue("50");
                s.hud().y().box().setValue("100");
                s.hud().size().box().setValue("200");
                s.hud().opacity().box().setValue("50");
            }
            case 38 -> {
                pages(mc, "hud typed 50 / 100, size 200, opacity 50 (expect bottom middle at double size, half faint, on top of the hotbar)");
                shot(mc, "29_hud_bottom_middle");
                s.applyButton().onPress();
            }
            case 39 -> {
                pages(mc, "after Apply on every page (expect no changes)");
                logFile(mc, "after apply of all pages (expect startingLives=3 maxLives=15 heartChestChance=0.333 lab/bunker 500 hudX=0.5 hudY=1.0 hudScale=2.0 hudOpacity=0.5)");
                select(s, s.structures());
                s.mouseScrolled(s.width - 20, s.height - 40, 0, 40); // the page remembers the scroll of the 854x480 steps: back to the top
            }
            case 40 -> {
                presets(mc, "Structures page with 500/500 (expect no preset highlighted)");
                shot(mc, "30_presets_none_500_500");
                s.structures().presetButton(RarityPreset.COMMON).onPress();
            }
            case 41 -> {
                presets(mc, "clicked Common (expect 320/480, COMMON, unsaved changes)");
                shot(mc, "31_preset_common");
                s.structures().presetButton(RarityPreset.VERY_RARE).onPress();
            }
            case 42 -> {
                presets(mc, "clicked Very rare (expect 1280/1920, VERY_RARE)");
                shot(mc, "32_preset_very_rare");
                s.structures().presetButton(RarityPreset.RARE).onPress();
            }
            case 43 -> {
                presets(mc, "clicked Rare (expect 640/960, RARE, back to the defaults)");
                shot(mc, "33_preset_rare_default");
                s.labBox().setValue("700"); // the controls stay editable: touching one drops the highlight unless the pair is another preset
            }
            case 44 -> {
                presets(mc, "typed lab 700 (expect no preset, 700/960)");
                shot(mc, "34_custom_after_edit");
                s.labBox().setValue("640"); // back to exactly a preset
            }
            case 45 -> {
                presets(mc, "typed lab 640 again (expect RARE found from the values)");
                shot(mc, "35_rare_found_from_values");
                resize(mc, 854, 480, 0); // the small window: the buttons may go on two rows and the column scrolls
            }
            case 46 -> {
                presets(mc, "window 854x480 auto scale (expect RARE still chosen after the resize)");
                shot(mc, "36_presets_854x480_top");
                s.mouseScrolled(s.width - 20, s.height - 40, 0, -40); // to the very end: the last line of the notes must be fully visible
            }
            case 47 -> {
                presets(mc, "854x480 scrolled to the end");
                shot(mc, "37_presets_854x480_scrolled_end");
                resize(mc, 1280, 720, 2);
            }
            case 48 -> {
                presets(mc, "window 1280x720 scale 2");
                shot(mc, "38_presets_1280x720");
                s.structures().presetButton(RarityPreset.COMMON).onPress();
                s.applyButton().onPress();
            }
            case 49 -> {
                presets(mc, "Common applied (expect no changes, COMMON still chosen)");
                logFile(mc, "after Apply of Common (expect labSpacingBlocks=320 bunkerSpacingBlocks=480 and nothing else changed)");
                s.labBox().setValue("500");
                s.bunkerBox().setValue("500");
                s.applyButton().onPress();
            }
            case 50 -> {
                presets(mc, "500/500 applied again for phase 2 (expect no preset)");
                logFile(mc, "after Apply of 500/500");
                select(s, s.hud());
                resize(mc, 854, 480, 0); // the smallest window: the four controls and the copy of the screen share a short page
            }
            case 51 -> {
                pages(mc, "Interface at 854x480 (expect 50 / 100 / 200 / 50, no changes)");
                shot(mc, "39_interface_854x480_top");
                s.mouseScrolled(s.width - 20, s.height - 40, 0, -40); // to the very end: the last control must be fully visible
            }
            case 52 -> {
                pages(mc, "Interface at 854x480 scrolled to the end");
                shot(mc, "40_interface_854x480_scrolled_end");
                resize(mc, 1280, 720, 2);
            }
            case 53 -> {
                pages(mc, "Interface at 1280x720 scale 2");
                shot(mc, "41_interface_1280x720_200_50");
                s.hud().opacity().box().setValue("0"); // the author allows 0%: the preview keeps a faint frame
                s.hud().size().box().setValue("50");
            }
            case 54 -> {
                pages(mc, "opacity 0, size 50 (expect valid, unsaved changes)");
                shot(mc, "42_interface_opacity_0_size_50");
                s.hud().opacity().box().setValue("150");
                s.hud().size().box().setValue("30");
            }
            case 55 -> {
                pages(mc, "opacity 150, size 30 (expect both invalid, Apply disabled)");
                shot(mc, "43_interface_invalid_size_opacity");
                s.hud().size().box().setValue("130"); // between two steps of 25: the author asked for steps of 25
                s.hud().opacity().box().setValue("37"); // the opacity field takes any whole number
            }
            case 56 -> {
                pages(mc, "size 130 (expect INVALID: not a step of 25), opacity 37 (expect valid)");
                shot(mc, "44_interface_size_130_opacity_37");
                s.hud().size().box().setValue("200");
                s.hud().opacity().box().setValue("50"); // back to what is saved
            }
            case 57 -> {
                pages(mc, "back to 200 / 50 (expect no changes)");
                int[] b = s.hud().counterBox();
                LOG.info("[SMOKE-CONFIG] counter box in the copy: x={} y={} w={} h={}", b[0], b[1], b[2], b[3]);
                boolean up = s.mouseScrolled(b[0] + 3, b[1] + 3, 0, 1); // wheel up over the counter: expect 225
                LOG.info("[SMOKE-CONFIG] wheel up over the counter: handled={} size={}", up, s.hud().size().box().getValue());
            }
            case 58 -> {
                pages(mc, "after the wheel up (expect size 225, unsaved changes)");
                shot(mc, "45_interface_wheel_225");
                int[] b = s.hud().counterBox();
                s.mouseScrolled(b[0] + 3, b[1] + 3, 0, -1);
                b = s.hud().counterBox();
                s.mouseScrolled(b[0] + 3, b[1] + 3, 0, -1);
                b = s.hud().counterBox();
                s.mouseScrolled(b[0] + 3, b[1] + 3, 0, -1);
                LOG.info("[SMOKE-CONFIG] three wheel downs: size={} (expect 150)", s.hud().size().box().getValue());
                for (int i = 0; i < 4; i++) { // below the minimum: it stops at 50
                    b = s.hud().counterBox();
                    s.mouseScrolled(b[0] + 1, b[1] + 1, 0, -1);
                }
                LOG.info("[SMOKE-CONFIG] four more wheel downs: size={} (expect 50, the minimum)", s.hud().size().box().getValue());
                for (int i = 0; i < 14; i++) {
                    b = s.hud().counterBox();
                    s.mouseScrolled(b[0] + 1, b[1] + 1, 0, 1);
                }
                LOG.info("[SMOKE-CONFIG] fourteen wheel ups: size={} (expect 300, the maximum)", s.hud().size().box().getValue());
                b = s.hud().counterBox();
                boolean sky = s.mouseScrolled(b[0] + b[2] / 2.0, 80, 0, 1); // y=80 is above the counter, in the sky of the copy
                LOG.info("[SMOKE-CONFIG] wheel over the sky: handled={} size={} (expect size 300 unchanged)", sky, s.hud().size().box().getValue());
                s.hud().size().box().setValue("200"); // back to what is saved
            }
            case 59 -> {
                pages(mc, "after the wheel tests, size typed back to 200 (expect no changes)");
                try {
                    Files.writeString(marker(mc), "phase 2 next");
                } catch (IOException e) {
                    LOG.info("[SMOKE-CONFIG] cannot write marker: {}", e.toString());
                }
                LOG.info("[SMOKE-CONFIG] PHASE 1 DONE");
                mc.stop();
            }
            default -> {
            }
        }
        if (step < 59) {
            next();
        }
    }

    private static void phase2(Minecraft mc, ConfigScreen s) {
        switch (step) {
            case 1 -> {
                state(mc, "phase 2 opened after restart (expect 500/500 loaded)");
                pages(mc, "phase 2 pages (expect lives 3/15, hearts 33.3, hud 50/100, size 200, opacity 50)");
                logFile(mc, "phase 2 start");
                shot(mc, "01_reopened_500_500");
                presets(mc, "phase 2 before restore (expect no preset: the file holds 500/500)");
                for (ConfigPage p : s.pages()) {
                    p.restoreDefaults();
                }
                pages(mc, "restored defaults on every page");
                presets(mc, "phase 2 after restore (expect RARE 640/960)");
                s.applyButton().onPress();
            }
            case 2 -> {
                state(mc, "defaults applied");
                logFile(mc, "phase 2 after defaults (expect 5/5, 0.05, 640/960, hud 0/0, hudScale=1.0 hudOpacity=1.0)");
                LevelSettings settings = new LevelSettings("configsmoke" + System.currentTimeMillis(), GameType.SURVIVAL, false,
                    Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(20261216L, false, false),
                    WorldPresets::createNormalWorldDimensions, new TitleScreen());
                wait = 0;
            }
            case 3 -> {
                if (mc.player == null || mc.screen != null || ++worldTicks < 100) {
                    wait = 1;
                    return;
                }
                livesInWorld(mc, "in the world");
                mc.options.pauseOnLostFocus = false;
                mc.setScreen(new PauseScreen(true));
            }
            case 4 -> {
                shot(mc, "02_pause_menu");
                Button mods = null;
                for (var child : mc.screen.children()) {
                    if (child instanceof Button b && b.getMessage().getString().equals("Mods")) {
                        mods = b;
                    }
                }
                LOG.info("[SMOKE-CONFIG] pause menu {} has a Mods button: {}", mc.screen.getClass().getSimpleName(), mods != null);
                mods.onPress();
                if (mc.screen instanceof ModListScreen list) {
                    configFromModList(mc, list);
                }
            }
            case 5 -> {
                pages(mc, "config opened from the pause menu in a world");
                s.select(s.lives());
                s.lives().max().box().setValue("3");
            }
            case 6 -> {
                pages(mc, "max lowered to 3 in a running world");
                shot(mc, "03_in_world_lives_max_3");
                s.applyButton().onPress();
            }
            case 7 -> {
                state(mc, "Apply that lowers the maximum in an open world (expect ConfirmScreen)");
                shot(mc, "03b_lower_confirm");
                if (mc.screen instanceof ConfirmScreen c) {
                    button(c, Component.translatable(K + "discard.no")).onPress();
                }
                pages(mc, "after Keep editing (expect still unsaved, file max 5)");
                livesInWorld(mc, "after Keep editing (expect lives still 5)");
                s.applyButton().onPress();
                if (mc.screen instanceof ConfirmScreen c) {
                    button(c, Component.translatable(K + "lower.yes", 3)).onPress();
                }
                pages(mc, "after 'Lower to 3' (expect saved, back on the config screen)");
                s.onClose();
            }
            case 8 -> {
                state(mc, "closed after Apply (expect ModListScreen)");
                HudConfig.setScale(2.0); // in memory only (the file has the defaults): the HUD in the world at double size and half faint
                HudConfig.setOpacity(0.5);
                mc.setScreen(null);
                wait = 60;
            }
            case 9 -> {
                livesInWorld(mc, "3 seconds after Apply of max 3 (expect lives cut to 3)");
                shot(mc, "04_in_world_hud_after_apply");
                HudConfig.setScale(1.0);
                HudConfig.setOpacity(1.0);
                LivesConfig.setMaxLives(5); // leave the folder as it started
                LivesConfig.save();
                try {
                    Files.deleteIfExists(marker(mc));
                } catch (IOException e) {
                    LOG.info("[SMOKE-CONFIG] cannot delete marker: {}", e.toString());
                }
                LOG.info("[SMOKE-CONFIG] PHASE 2 DONE");
                mc.stop();
            }
            default -> {
            }
        }
        if (step < 9) {
            next();
        }
    }

    private static void livesInWorld(Minecraft mc, String label) {
        var server = mc.getSingleplayerServer();
        int[] server_lives = {-1};
        server.executeBlocking(() -> server_lives[0] = LivesManager.getLives(server.getPlayerList().getPlayers().get(0)));
        LOG.info("[SMOKE-CONFIG] {}: server lives={} client HUD lives={} max in config={}", label, server_lives[0], ClientLivesState.lives(),
            LivesConfig.maxLives());
    }
}
