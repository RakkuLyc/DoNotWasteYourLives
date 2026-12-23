package com.donotwasteyourlives;

import com.donotwasteyourlives.worldgen.AdaptedJigsawStructure;
import com.donotwasteyourlives.worldgen.ConfigurableSpreadPlacement;
import com.donotwasteyourlives.worldgen.DrySinglePoolElement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import com.donotwasteyourlives.worldgen.LabBiomeProcessor;
import com.donotwasteyourlives.worldgen.LabSpotsProcessor;
import com.donotwasteyourlives.worldgen.TerrainPadPiece;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraftforge.registries.DeferredRegister;

/** The mod's structure generation parts: the chest processor, the structure type that levels the terrain and the levelling piece. */
public final class ModStructures {
    public static final DeferredRegister<StructureProcessorType<?>> PROCESSORS =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, DoNotWasteYourLives.MOD_ID);

    public static final RegistryObject<StructureProcessorType<LabSpotsProcessor>> LAB_SPOTS =
        PROCESSORS.register("lab_spots", () -> () -> LabSpotsProcessor.CODEC);
    public static final RegistryObject<StructureProcessorType<LabBiomeProcessor>> LAB_BIOME =
        PROCESSORS.register("lab_biome", () -> () -> LabBiomeProcessor.CODEC);

    public static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, DoNotWasteYourLives.MOD_ID);

    public static final RegistryObject<StructureType<AdaptedJigsawStructure>> ADAPTED_JIGSAW =
        TYPES.register("adapted_jigsaw", () -> () -> AdaptedJigsawStructure.CODEC);

    public static final DeferredRegister<StructurePieceType> PIECES =
        DeferredRegister.create(Registries.STRUCTURE_PIECE, DoNotWasteYourLives.MOD_ID);

    public static final RegistryObject<StructurePieceType> TERRAIN_PAD_PIECE =
        PIECES.register("terrain_pad", () -> (StructurePieceType) (context, tag) -> new TerrainPadPiece(tag));

    public static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
        DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, DoNotWasteYourLives.MOD_ID);
    public static final RegistryObject<StructurePlacementType<ConfigurableSpreadPlacement>> CONFIGURABLE_SPREAD =
        PLACEMENTS.register("configurable_spread", () -> () -> ConfigurableSpreadPlacement.CODEC);

    private ModStructures() {}

    public static final DeferredRegister<StructurePoolElementType<?>> POOL_ELEMENTS =
        DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, DoNotWasteYourLives.MOD_ID);
    public static final RegistryObject<StructurePoolElementType<DrySinglePoolElement>> DRY_SINGLE_POOL_ELEMENT =
        POOL_ELEMENTS.register("dry_single_pool_element", () -> () -> DrySinglePoolElement.CODEC);
}
