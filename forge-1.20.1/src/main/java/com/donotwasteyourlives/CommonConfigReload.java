package com.donotwasteyourlives;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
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
        if (event.getConfig().getSpec() == LivesConfig.SPEC) check();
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
            var parsed = new TomlParser().parse(Files.readString(file.getNioPath()));
            if (!LivesConfig.SPEC.isCorrect(parsed)) return;
            if (modified != null && !parsed.equals(file)) {
                file.load();
                LivesConfig.SPEC.afterReload();
            }
            LivesConfig.loadSpacing(parsed.getInt("labSpacingBlocks"), parsed.getInt("bunkerSpacingBlocks"));
            modified = stamp;
        } catch (IOException | ParsingException e) {
            // The editor may be replacing the file. Try again on the next interval.
        }
    }
}
