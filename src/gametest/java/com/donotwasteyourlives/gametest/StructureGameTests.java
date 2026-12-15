package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
  * Tests of the laboratory structure file (src/main/resources/data/donotwasteyourlives/structure).
  * They load the file by resource name, as the game does, without placing it in the world.
  * Run with: ./gradlew runGameTestServer
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StructureGameTests {
    private static final String TEMPLATE = "empty";
    private static final ResourceLocation LAB = ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, "abandoned_lab");

    private StructureGameTests() {}

    private static StructureTemplate lab(GameTestHelper helper) {
        return helper.getLevel().getStructureManager().get(LAB)
            .orElseThrow(() -> new AssertionError("structure " + LAB + " was not found in the mod resources"));
    }

    private static int count(StructureTemplate lab, Block block) {
        return lab.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), block).size();
    }

    @GameTest(template = TEMPLATE)
    public static void labLoadsWithExpectedSize(GameTestHelper helper) {
        StructureTemplate lab = lab(helper);
        if (lab.getSize().getX() != 42 || lab.getSize().getY() != 23 || lab.getSize().getZ() != 36) {
            helper.fail("lab size is " + lab.getSize() + ", expected 42x23x36");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void labHasNoContainers(GameTestHelper helper) {
        StructureTemplate lab = lab(helper);
        for (Block block : new Block[] {Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST, Blocks.BARREL}) {
            int n = count(lab, block);
            if (n != 0) {
                helper.fail("lab still has " + n + " x " + block.getName().getString());
            }
        }
        helper.succeed();
    }

    /** Makes sure only the containers were removed: the rest of the decoration is still in the file. */
    @GameTest(template = TEMPLATE)
    public static void labKeepsRestOfDecoration(GameTestHelper helper) {
        StructureTemplate lab = lab(helper);
        int stands = count(lab, Blocks.BREWING_STAND);
        int shelves = count(lab, Blocks.BOOKSHELF);
        if (stands != 6 || shelves != 23) {
            helper.fail("expected 6 brewing stands and 23 bookshelves, found " + stands + " and " + shelves);
        }
        helper.succeed();
    }
}
