package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
  * Swaps the blocks of the LOT around the laboratory (everything outside the building's box) for those of the biome where it spawned:
  * sand in the desert, snow in the cold, podzol in the taiga and so on. The table is data (JSON): a list of palettes, each with the
  * biomes it applies to and rules "file block -> blocks drawn with weight". The first palette that contains the biome wins;
  * a biome without a palette (plains, forest...) leaves the lot as it is in the file.
 *
  * <p>The biome is read ONCE per placement, at the centre of the lot (all pieces of the laboratory see the same one), and the draw of each
  * block uses only its position in the world, so the pieces agree. It runs after the other processors, swapping the blocks
  * at the same index (the lists stay aligned with the chest processor).
 */
public final class LabBiomeProcessor extends StructureProcessor {
    private static final long SALT = 0x4C4142494F4D4530L; // "LABIOME0"

    public record Weighted(BlockState state, int weight) {
        public static final Codec<Weighted> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockState.CODEC.fieldOf("state").forGetter(Weighted::state),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Weighted::weight)
        ).apply(i, Weighted::new));
    }

    public record Rule(RuleTest from, List<Weighted> to) {
        public static final Codec<Rule> CODEC = RecordCodecBuilder.create(i -> i.group(
            RuleTest.CODEC.fieldOf("from").forGetter(Rule::from),
            Weighted.CODEC.listOf().fieldOf("to").forGetter(Rule::to)
        ).apply(i, Rule::new));
    }

    public record Palette(String name, HolderSet<Biome> biomes, List<Rule> rules) {
        public static final Codec<Palette> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(Palette::name),
            RegistryCodecs.homogeneousList(Registries.BIOME).fieldOf("biomes").forGetter(Palette::biomes),
            Rule.CODEC.listOf().fieldOf("rules").forGetter(Palette::rules)
        ).apply(i, Palette::new));
    }

    public static final MapCodec<LabBiomeProcessor> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Vec3i.CODEC.fieldOf("keep_min").forGetter(p -> new Vec3i(p.keep.minX(), p.keep.minY(), p.keep.minZ())),
        Vec3i.CODEC.fieldOf("keep_max").forGetter(p -> new Vec3i(p.keep.maxX(), p.keep.maxY(), p.keep.maxZ())),
        Vec3i.CODEC.fieldOf("center").forGetter(p -> p.center),
        Palette.CODEC.listOf().fieldOf("palettes").forGetter(p -> p.palettes)
    ).apply(i, LabBiomeProcessor::new));

    private final BoundingBox keep;
    private final Vec3i center;
    private final List<Palette> palettes;
    /** For tests only: uses this palette without looking at the biome. */
    private final String forcedPalette;

    public LabBiomeProcessor(Vec3i keepMin, Vec3i keepMax, Vec3i center, List<Palette> palettes) {
        this(BoundingBox.fromCorners(keepMin, keepMax), center, palettes, null);
    }

    private LabBiomeProcessor(BoundingBox keep, Vec3i center, List<Palette> palettes, String forcedPalette) {
        this.keep = keep;
        this.center = center;
        this.palettes = List.copyOf(palettes);
        this.forcedPalette = forcedPalette;
    }

    /** Copy that always uses the palette with the given name (for tests). */
    public LabBiomeProcessor withForcedPalette(String name) {
        return new LabBiomeProcessor(keep, center, palettes, name);
    }

    public List<Palette> palettes() {
        return palettes;
    }

    /** The first palette that contains the biome, or null (the lot stays as in the file). */
    public Palette paletteFor(Holder<Biome> biome) {
        for (Palette palette : palettes) {
            if (palette.biomes().contains(biome)) {
                return palette;
            }
        }
        return null;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructures.LAB_BIOME.get();
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
                                                       List<StructureBlockInfo> originals, List<StructureBlockInfo> processed,
                                                       StructurePlaceSettings settings) {
        if (originals.size() != processed.size()) {
            return processed;
        }
        Palette palette;
        if (forcedPalette != null) {
            palette = palettes.stream().filter(p -> p.name().equals(forcedPalette)).findFirst().orElse(null);
        } else {
            BlockPos middle = StructureTemplate.calculateRelativePosition(settings, new BlockPos(center)).offset(offset);
            // Do NOT use level.getBiome(): during generation the centre chunk can be outside the region of this piece and the game throws
            // "Requested chunk unavailable during world generation". The biome generator answers for any point, with no chunk.
            palette = paletteFor(level.getLevel().getUncachedNoiseBiome(middle.getX() >> 2, middle.getY() >> 2, middle.getZ() >> 2));
        }
        if (palette == null || palette.rules().isEmpty()) {
            return processed;
        }
        List<StructureBlockInfo> result = new ArrayList<>(processed);
        for (int i = 0; i < originals.size(); i++) {
            StructureBlockInfo original = originals.get(i);
            if (keep.isInside(original.pos())) {
                continue;
            }
            for (Rule rule : palette.rules()) {
                // The file's block is compared without rotation (the half of a tall plant, for example, does not change when rotated).
                if (!rule.from().test(original.state(), new XoroshiroRandomSource(0))) {
                    continue;
                }
                StructureBlockInfo current = processed.get(i);
                BlockState chosen = pick(rule.to(), Mth.getSeed(current.pos()) ^ SALT);
                result.set(i, new StructureBlockInfo(current.pos(), chosen, null));
                break;
            }
        }
        return result;
    }

    private static BlockState pick(List<Weighted> options, long seed) {
        if (options.size() == 1) {
            return options.get(0).state();
        }
        int total = 0;
        for (Weighted w : options) {
            total += w.weight();
        }
        RandomSource random = new XoroshiroRandomSource(seed);
        int roll = random.nextInt(total);
        for (Weighted w : options) {
            roll -= w.weight();
            if (roll < 0) {
                return w.state();
            }
        }
        return options.get(options.size() - 1).state();
    }
}
