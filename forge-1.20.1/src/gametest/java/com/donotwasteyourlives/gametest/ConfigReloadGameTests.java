package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.CommonConfigReload;
import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.IConfigEvent;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Config reloading. Each test runs inside one server tick and restores the options before returning,
 * and the batch keeps them away from the tests that depend on those options.
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ConfigReloadGameTests {
    private static final String TEMPLATE = "empty";
    private static final String BATCH = "config";

    private ConfigReloadGameTests() {}

    private interface Body {
        void run(ModConfig config, CommentedFileConfig file) throws Exception;
    }

    private static void withRestoredConfig(GameTestHelper helper, Body body) {
        ModConfig config = ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.COMMON).stream()
            .filter(c -> c.getSpec() == LivesConfig.SPEC).findFirst().orElseThrow();
        CommentedFileConfig file = (CommentedFileConfig) config.getConfigData();
        drainWatcher();
        CommonConfigReload.check();
        int start = LivesConfig.rawStartingLives();
        int max = LivesConfig.maxLives();
        double chance = LivesConfig.rawHeartChestChance();
        try {
            body.run(config, file);
        } catch (Exception e) {
            throw new AssertionError(e);
        } finally {
            LivesConfig.setStartingLives(start);
            LivesConfig.setMaxLives(max);
            LivesConfig.setHeartChestChance(chance);
            LivesConfig.save(); // the tests write other values straight to the file: leave it as it was for the next run
        }
        helper.succeed();
    }

    /** Forge's file watcher runs on its own thread: give it time to finish with earlier writes. */
    private static void drainWatcher() {
        LockSupport.parkNanos(300_000_000);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    /**
     * Replaces the file by renaming another one over it, which Forge's watcher does not notice.
     * A null timestamp keeps the one of the new file. Latin-1 keeps every byte as it is, and writes
     * a non-ASCII character of the extra line as a single byte that is not valid UTF-8.
     */
    private static void replaceUnnoticed(Path path, int max, double chance, FileTime stamp, String extraLine)
            throws IOException {
        String text = Files.readString(path, StandardCharsets.ISO_8859_1)
            .replaceAll("(?m)^maxLives = .*$", "maxLives = " + max)
            .replaceAll("(?m)^heartChestChance = .*$", "heartChestChance = " + chance);
        Path temporary = path.resolveSibling(path.getFileName() + ".test");
        Files.writeString(temporary, text + extraLine, StandardCharsets.ISO_8859_1);
        if (stamp != null) Files.setLastModifiedTime(temporary, stamp);
        Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void livesAreNotReadFromAHalfLoadedConfig(GameTestHelper helper) {
        withRestoredConfig(helper, (config, file) -> {
            LivesConfig.setStartingLives(8);
            LivesConfig.setMaxLives(10);
            try {
                // What a reader sees in the middle of CommentedFileConfig.load(): no keys and no cached values.
                CommentedConfig halfLoaded = CommentedConfig.inMemory();
                LivesConfig.SPEC.setConfig(halfLoaded);
                halfLoaded.clear();
                LivesConfig.SPEC.afterReload();
                int max = LivesConfig.maxLives();
                int start = LivesConfig.startingLives();
                check(helper, max == 10 && start == 8, "expected max 10 and start 8, got " + max + " and " + start);
            } finally {
                LivesConfig.SPEC.setConfig(file);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void unchangedConfigIsNotLoadedAgain(GameTestHelper helper) {
        withRestoredConfig(helper, (config, file) -> {
            drainWatcher();
            CommonConfigReload.check();
            // Every load parses a new Double, so the same instance means there was no load.
            Object before = file.get("heartChestChance");
            // Pretend the timestamp moved without touching the file, which would wake Forge's watcher.
            var modified = CommonConfigReload.class.getDeclaredField("modified");
            modified.setAccessible(true);
            modified.set(null, FileTime.fromMillis(1));
            CommonConfigReload.check();
            check(helper, before == file.get("heartChestChance"), "the file was loaded again although nothing changed");
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void editsMissedByForgeArePickedUp(GameTestHelper helper) {
        withRestoredConfig(helper, (config, file) -> {
            drainWatcher();
            replaceUnnoticed(file.getNioPath(), 12, 0.5, null, "");
            CommonConfigReload.check();
            int max = LivesConfig.maxLives();
            float chance = LivesConfig.heartChestChance();
            check(helper, max == 12 && chance == 0.5f, "expected max 12 and chance 0.5, got " + max + " and " + chance);
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void aByteThatIsNotUtf8DoesNotHideAnEdit(GameTestHelper helper) {
        withRestoredConfig(helper, (config, file) -> {
            drainWatcher();
            // What a Windows editor saving as ANSI writes for an accented letter in a comment.
            replaceUnnoticed(file.getNioPath(), 12, 0.5, null, "# \u00e7\n");
            CommonConfigReload.check();
            int max = LivesConfig.maxLives();
            check(helper, max == 12, "expected max 12, got " + max);
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void forgeValuesAreUsedUntilTheFileHasBeenRead(GameTestHelper helper) {
        withRestoredConfig(helper, (config, file) -> {
            LivesConfig.setMaxLives(12);
            var lives = LivesConfig.class.getDeclaredField("lives");
            lives.setAccessible(true);
            Object published = lives.get(null);
            try {
                // As before the first successful read, for example if the file could not be opened at startup.
                lives.set(null, null);
                LivesConfig.setMaxLives(11);
                int max = LivesConfig.maxLives();
                check(helper, max == 11, "expected max 11, got " + max);
            } finally {
                lives.set(null, published);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void forgeReloadWithTheSameTimestampIsApplied(GameTestHelper helper) {
        withRestoredConfig(helper, (config, file) -> {
            drainWatcher();
            CommonConfigReload.check();
            replaceUnnoticed(file.getNioPath(), 13, 0.5, Files.getLastModifiedTime(file.getNioPath()), "");
            // The same steps Forge's watcher takes when it does notice a change.
            file.load();
            LivesConfig.SPEC.afterReload();
            var onReload = CommonConfigReload.class.getDeclaredMethod("onReload", ModConfigEvent.Reloading.class);
            onReload.setAccessible(true);
            onReload.invoke(null, IConfigEvent.reloading(config));
            int max = LivesConfig.maxLives();
            check(helper, max == 13, "expected max 13, got " + max);
        });
    }
}
