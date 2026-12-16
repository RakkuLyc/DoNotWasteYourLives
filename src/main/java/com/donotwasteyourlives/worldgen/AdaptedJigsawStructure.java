package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
  * Wraps another structure (the bunker's jigsaw) and adds, BEFORE its pieces, a {@link TerrainPadPiece} that levels
  * the terrain around it. The ground height is the template's {@code ground_layer} layer (the template origin plus that layer).
  * Everything else (biomes, step, set, rarity) is still given in JSON.
 */
public class AdaptedJigsawStructure extends Structure {
    public static final MapCodec<AdaptedJigsawStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        settingsCodec(i),
        Structure.DIRECT_CODEC.fieldOf("delegate").forGetter(s -> s.delegate),
        Codec.intRange(0, 16).optionalFieldOf("pad_margin", 2).forGetter(s -> s.padMargin),
        Codec.intRange(0, 32).optionalFieldOf("blend", 12).forGetter(s -> s.blend),
        Codec.intRange(0, 64).optionalFieldOf("front_margin").forGetter(s -> Optional.of(s.frontMargin)),
        Codec.intRange(0, 64).fieldOf("ground_layer").forGetter(s -> s.groundLayer)
    ).apply(i, AdaptedJigsawStructure::new));

    private final Structure delegate;
    private final int padMargin;
    private final int blend;
    private final int frontMargin;
    private final int groundLayer;

    public AdaptedJigsawStructure(StructureSettings settings, Structure delegate, int padMargin, int blend, Optional<Integer> frontMargin, int groundLayer) {
        super(settings);
        this.delegate = delegate;
        this.padMargin = padMargin;
        this.blend = blend;
        this.frontMargin = frontMargin.orElse(padMargin); // without it the front has the same margin as the other sides
        this.groundLayer = groundLayer;
    }

    /** Blocks of margin the terrain pad adds around the piece's box. */
    public int padMargin() {
        return padMargin;
    }

    /** Blocks of margin on the side of the entrance (the template's -Z side, turned with the piece): a flat yard in front of the door. */
    public int frontMargin() {
        return frontMargin;
    }

    /** Blocks around the pad where terrain lower than the structure's level is filled flat (higher terrain is not cut there). */
    public int blend() {
        return blend;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Optional<GenerationStub> inner = delegate.findValidGenerationPoint(context);
        if (inner.isEmpty()) {
            return Optional.empty();
        }
        List<StructurePiece> pieces = inner.get().getPiecesBuilder().build().pieces();
        PoolElementStructurePiece main = null;
        for (StructurePiece piece : pieces) {
            if (piece instanceof PoolElementStructurePiece pool) {
                main = pool;
                break;
            }
        }
        if (main == null) {
            return Optional.empty();
        }
        int surface = main.getPosition().getY() + groundLayer;
        BoundingBox b = main.getBoundingBox();
        Direction front = main.getRotation().rotate(Direction.NORTH); // the template's front is -Z, turned like the piece
        BoundingBox pad = new BoundingBox(b.minX() - (front == Direction.WEST ? frontMargin : padMargin), b.minY(),
            b.minZ() - (front == Direction.NORTH ? frontMargin : padMargin),
            b.maxX() + (front == Direction.EAST ? frontMargin : padMargin), b.maxY(),
            b.maxZ() + (front == Direction.SOUTH ? frontMargin : padMargin));
        BoundingBox region = new BoundingBox(pad.minX() - blend, surface - 48, pad.minZ() - blend,
            pad.maxX() + blend, surface + 48, pad.maxZ() + blend);
        TerrainPadPiece terrain = new TerrainPadPiece(region, surface, pad);
        return Optional.of(new GenerationStub(inner.get().position(), builder -> {
            builder.addPiece(terrain);
            pieces.forEach(builder::addPiece);
        }));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.ADAPTED_JIGSAW.get();
    }
}
