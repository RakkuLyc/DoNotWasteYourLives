package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
  * "random_spread" whose square size comes from the configuration (in blocks) instead of the JSON. The same as the game's in everything else
  * (same position maths, which is why /locate and maps work); the JSON only says which structure it is ({@code source}), the salt and the exclusion zone.
  * Generation and /locate consult the same updated grid. The laboratory moves away from neighbouring bunkers ({@link LabRelocation}).
 */
public class ConfigurableSpreadPlacement extends RandomSpreadStructurePlacement {
    /** Which config option gives the size of the square. */
    public enum Source implements StringRepresentable {
        LAB("lab"), BUNKER("bunker");

        public static final Codec<Source> CODEC = StringRepresentable.fromEnum(Source::values);
        private final String name;

        Source(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** Side of the square, in blocks, configured for this structure. */
        public int configuredBlocks() {
            return this == LAB ? LivesConfig.labSpacingBlocks() : LivesConfig.bunkerSpacingBlocks();
        }
    }

    public static final Codec<ConfigurableSpreadPlacement> CODEC = RecordCodecBuilder.create(i -> placementCodec(i)
        .and(Source.CODEC.fieldOf("source").forGetter(p -> p.source))
        .apply(i, (offset, method, frequency, salt, exclusion, source) ->
            new ConfigurableSpreadPlacement(offset, method, frequency, salt, exclusion, source, source.configuredBlocks())));

    private final Source source;

    /** @param spacingBlocks side of the square in blocks (becomes chunks; the separation is derived) */
    public ConfigurableSpreadPlacement(Vec3i locateOffset, StructurePlacement.FrequencyReductionMethod method, float frequency, int salt,
                                       Optional<StructurePlacement.ExclusionZone> exclusionZone, Source source, int spacingBlocks) {
        super(locateOffset, method, frequency, salt, exclusionZone,
            SpreadMath.spacingChunks(spacingBlocks), SpreadMath.separationChunks(SpreadMath.spacingChunks(spacingBlocks)), RandomSpreadType.LINEAR);
        this.source = source;
    }

    // The game's class computes positions with fixed fields. Swap the whole grid
    // when the size changes, keeping each computation consistent across threads.
    private volatile RandomSpreadStructurePlacement grid;

    @Override
    public int spacing() {
        return SpreadMath.spacingChunks(source.configuredBlocks());
    }

    @Override
    public int separation() {
        return SpreadMath.separationChunks(spacing());
    }

    // The lab also needs the bunker grid (same live swap) to move its spot away from a bunker (LabRelocation).
    private volatile RandomSpreadStructurePlacement bunkerGrid;

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        LivesConfig.Spacing settings = LivesConfig.spacing();
        int size = SpreadMath.spacingChunks(source == Source.LAB ? settings.lab() : settings.bunker());
        RandomSpreadStructurePlacement current = grid;
        if (current == null || current.spacing() != size) {
            current = new RandomSpreadStructurePlacement(size, SpreadMath.separationChunks(size), spreadType(), salt());
            grid = current;
        }
        if (source != Source.LAB) {
            return current.getPotentialStructureChunk(seed, x, z);
        }
        int bunkerSize = SpreadMath.spacingChunks(settings.bunker());
        RandomSpreadStructurePlacement bunker = bunkerGrid;
        if (bunker == null || bunker.spacing() != bunkerSize) {
            bunker = new RandomSpreadStructurePlacement(bunkerSize, SpreadMath.separationChunks(bunkerSize), RandomSpreadType.LINEAR,
                RaritySimulator.BUNKER_SALT);
            bunkerGrid = bunker;
        }
        return LabRelocation.labSpot(seed, current, bunker, x, z);
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModStructures.CONFIGURABLE_SPREAD.get();
    }
}
