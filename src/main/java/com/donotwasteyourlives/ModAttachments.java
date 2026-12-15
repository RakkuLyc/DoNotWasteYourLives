package com.donotwasteyourlives;

import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Data the mod stores "inside" each player (survives closing the game and death). */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, DoNotWasteYourLives.MOD_ID);

    /** Key of the last death phrase shown to the player (so the same one is not repeated at the next death). Survives death and restarts. */
    public static final Supplier<AttachmentType<String>> LAST_DEATH_MESSAGE = ATTACHMENTS.register("last_death_message",
        () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath().build());

    /**
      * Remaining lives. The initial value is only created the first time the data is read; after that it is stored.
      * That is why changing the config does not change the lives of those who already played.
     */
    public static final Supplier<AttachmentType<Integer>> LIVES = ATTACHMENTS.register("lives",
        () -> AttachmentType.builder(LivesConfig::startingLives).serialize(Codec.INT).copyOnDeath().build());

    /** There is a counted death whose message has not been shown yet (it appears when the player respawns). */
    public static final Supplier<AttachmentType<Boolean>> MESSAGE_PENDING = ATTACHMENTS.register("message_pending",
        () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());

    /** Prevents counting the same death twice. Not copied: the player who respawns is a new object. */
    public static final Supplier<AttachmentType<Boolean>> DEATH_COUNTED = ATTACHMENTS.register("death_counted",
        () -> AttachmentType.builder(() -> false).build());

    private ModAttachments() {}
}
