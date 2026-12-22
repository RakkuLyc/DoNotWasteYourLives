package com.donotwasteyourlives;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Forge copies PlayerPersisted on respawn. DEATH_COUNTED stays out so that it lasts a single life. */
public final class ModAttachments {
    public static final String LIVES = "lives";
    public static final String LAST_DEATH_MESSAGE = "last_death_message";
    public static final String MESSAGE_PENDING = "message_pending";
    public static final String DEATH_COUNTED = DoNotWasteYourLives.MOD_ID + ":death_counted";

    public static CompoundTag data(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, saved);
        CompoundTag data = saved.getCompound(DoNotWasteYourLives.MOD_ID);
        if (!saved.contains(DoNotWasteYourLives.MOD_ID)) saved.put(DoNotWasteYourLives.MOD_ID, data);
        if (!data.contains(LIVES)) data.putInt(LIVES, LivesConfig.startingLives());
        return data;
    }

    private ModAttachments() {}
}
