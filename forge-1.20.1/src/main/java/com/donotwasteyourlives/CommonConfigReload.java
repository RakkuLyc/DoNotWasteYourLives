package com.donotwasteyourlives;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/** NightConfig 3.6.4 ignores grouped writes and replacements by rename. */
public final class CommonConfigReload {
    private static CommentedFileConfig file;
    private static FileTime modified;

    private CommonConfigReload() {}

    static void onLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == LivesConfig.SPEC
                && event.getConfig().getConfigData() instanceof CommentedFileConfig config) {
            file = config;
            modified = null;
            check();
        }
    }

    static void onReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != LivesConfig.SPEC) return;
        synchronized (LivesConfig.class) {
            // Forge read a new version: publish it even if the timestamp did not move.
            if (modified != null) modified = FileTime.fromMillis(0);
            reloadIfChanged();
        }
    }

    public static void check() {
        synchronized (LivesConfig.class) {
            reloadIfChanged();
        }
    }

    private static void reloadIfChanged() {
        if (file == null) return;
        try {
            FileTime stamp = Files.getLastModifiedTime(file.getNioPath());
            if (stamp.equals(modified)) return;
            // Decode like NightConfig does: a stray non-UTF-8 byte in a comment must not reject the file.
            var text = new String(Files.readAllBytes(file.getNioPath()), StandardCharsets.UTF_8);
            var parsed = new TomlParser().parse(text);
            if (!LivesConfig.SPEC.isCorrect(parsed)) return;
            // Compare the values: NightConfig's equals() never matches a parsed config with a file config.
            if (modified != null && !parsed.valueMap().equals(file.valueMap())) {
                file.load();
                LivesConfig.SPEC.afterReload();
            }
            LivesConfig.loadLives(parsed.getInt("startingLives"), parsed.getInt("maxLives"));
            LivesConfig.loadSpacing(parsed.getInt("labSpacingBlocks"), parsed.getInt("bunkerSpacingBlocks"));
            modified = stamp;
        } catch (IOException | ParsingException e) {
            // The editor may be replacing the file. Try again on the next interval.
        }
    }
}
