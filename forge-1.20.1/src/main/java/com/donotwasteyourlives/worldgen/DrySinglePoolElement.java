package com.donotwasteyourlives.worldgen;

import com.donotwasteyourlives.ModStructures;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * A single template that does not take up the water it is placed in: stairs, slabs and the like keep exactly the state the file has.
 * This is what {@code liquid_settings: ignore_waterlogging} does in the NeoForge 1.21.1 edition; 1.20.1 has no such option in the data.
 */
public class DrySinglePoolElement extends SinglePoolElement {
    public static final Codec<DrySinglePoolElement> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(templateCodec(), processorsCodec(), projectionCodec()).apply(instance, DrySinglePoolElement::new));

    protected DrySinglePoolElement(Either<ResourceLocation, StructureTemplate> template, Holder<StructureProcessorList> processors,
                                   StructureTemplatePool.Projection projection) {
        super(template, processors, projection);
    }

    @Override
    protected StructurePlaceSettings getSettings(Rotation rotation, BoundingBox box, boolean keepJigsaws) {
        return super.getSettings(rotation, box, keepJigsaws).setKeepLiquids(false);
    }

    @Override
    public StructurePoolElementType<?> getType() {
        return ModStructures.DRY_SINGLE_POOL_ELEMENT.get();
    }
}
