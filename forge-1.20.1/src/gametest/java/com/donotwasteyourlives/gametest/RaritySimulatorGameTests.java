package com.donotwasteyourlives.gametest;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.worldgen.RaritySimulator;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * The config screen's preview ({@link RaritySimulator}) must give exactly the spots the game itself would accept (the real loaded
 * structure sets, the real exclusion zone, the level's seed), for several spacings. Each comparison uses its own spacing on the test thread.
 */
@GameTestHolder(DoNotWasteYourLives.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RaritySimulatorGameTests {
    private RaritySimulatorGameTests() {}

    private static StructurePlacement placement(GameTestHelper helper, String name) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET)
            .get(ResourceLocation.fromNamespaceAndPath(DoNotWasteYourLives.MOD_ID, name)).placement();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void simulatorMatchesTheGame(GameTestHelper helper) {
        int[][] cases = {{640, 960}, {128, 128}, {500, 500}, {128, 960}, {500, 960}, {16000, 16000}, {640, 128}, {16000, 960}};
        var state = helper.getLevel().getChunkSource().getGeneratorState();
        long seed = state.getLevelSeed();
        StructurePlacement labP = placement(helper, "abandoned_lab");
        StructurePlacement bunkerP = placement(helper, "underground_bunker");
        StringBuilder log = new StringBuilder("[SIM] seed " + seed + ":");
        for (int[] c : cases) {
            LivesConfig.withSimulationSpacing(c[0], c[1], () -> {
                var settings = LivesConfig.spacing();
                // window in chunks: big enough for a few regions even at 16000 blocks (1000 chunks)
                int r = c[0] >= 4000 || c[1] >= 4000 ? 2600 : 260;
                int minX = -r, minZ = -r + 37, maxX = r - 11, maxZ = r;
                RaritySimulator.Result sim = RaritySimulator.simulate(seed, c[0], c[1], minX, minZ, maxX, maxZ);

                Set<Long> gameLabs = new HashSet<>(), gameDropped = new HashSet<>(), gameBunkers = new HashSet<>();
                collect((RandomSpreadStructurePlacement) labP, labP, state, seed, minX, minZ, maxX, maxZ, gameLabs, gameDropped);
                collect((RandomSpreadStructurePlacement) bunkerP, bunkerP, state, seed, minX, minZ, maxX, maxZ, gameBunkers, new HashSet<>());

                check(helper, settings == LivesConfig.spacing(), "spacing changed during simulation for seed " + seed);
                check(helper, ((RandomSpreadStructurePlacement) labP).spacing() == sim.labSpacingChunks()
                    && ((RandomSpreadStructurePlacement) bunkerP).spacing() == sim.bunkerSpacingChunks(), "grid mismatch " + settings);
                check(helper, set(sim.labs()).equals(gameLabs), "labs differ for " + c[0] + "/" + c[1] + " (seed " + seed + ")");
                check(helper, set(sim.droppedLabs()).equals(gameDropped), "dropped labs differ for " + c[0] + "/" + c[1]);
                check(helper, set(sim.bunkers()).equals(gameBunkers), "bunkers differ for " + c[0] + "/" + c[1]);

                // Edge: dropped labs whose blocking bunker spot lies OUTSIDE the window (the preview must still drop them).
                int edge = 0;
                for (int i = 0; i < sim.droppedLabs().length; i += 2) {
                    int x = sim.droppedLabs()[i], z = sim.droppedLabs()[i + 1];
                    boolean inside = false;
                    for (int j = 0; j < sim.bunkers().length; j += 2) {
                        inside |= Math.abs(sim.bunkers()[j] - x) <= RaritySimulator.EXCLUSION_CHUNKS && Math.abs(sim.bunkers()[j + 1] - z) <= RaritySimulator.EXCLUSION_CHUNKS;
                    }
                    edge += inside ? 0 : 1;
                }
                log.append(String.format(" [%d/%d: labs %d, dropped %d (edge %d), bunkers %d, %.1f ms]", c[0], c[1], sim.labCount(),
                    sim.droppedLabCount(), edge, sim.bunkerCount(), sim.nanos() / 1e6));
            });
        }
        // Largest preview the screen can ask for: 65,536-block view on a wide map, 128/128.
        RaritySimulator.Result big = RaritySimulator.simulate(seed, 128, 128, -3500, -2048, 3500, 2048);
        log.append(String.format(" [worst case 112k x 65k blocks at 128/128: %d labs, %d bunkers, %.1f ms]", big.labCount(), big.bunkerCount(), big.nanos() / 1e6));
        System.out.println(log);
        helper.succeed();
    }

    /** Every region's candidate inside the window, sorted into accepted (isStructureChunk) and refused. */
    private static void collect(RandomSpreadStructurePlacement grid, StructurePlacement placement, net.minecraft.world.level.chunk.ChunkGeneratorStructureState state,
                                long seed, int minX, int minZ, int maxX, int maxZ, Set<Long> accepted, Set<Long> refused) {
        int s = grid.spacing();
        for (int rx = Math.floorDiv(minX, s); rx <= Math.floorDiv(maxX, s); rx++) {
            for (int rz = Math.floorDiv(minZ, s); rz <= Math.floorDiv(maxZ, s); rz++) {
                ChunkPos p = grid.getPotentialStructureChunk(seed, rx * s, rz * s);
                if (p.x < minX || p.x > maxX || p.z < minZ || p.z > maxZ) {
                    continue;
                }
                (placement.isStructureChunk(state, p.x, p.z) ? accepted : refused).add(ChunkPos.asLong(p.x, p.z));
            }
        }
    }

    private static Set<Long> set(int[] pairs) {
        Set<Long> out = new HashSet<>();
        for (int i = 0; i < pairs.length; i += 2) {
            out.add(ChunkPos.asLong(pairs[i], pairs[i + 1]));
        }
        return out;
    }

    private static void check(GameTestHelper helper, boolean ok, String message) {
        if (!ok) {
            helper.fail(message);
            throw new IllegalStateException(message);
        }
    }
}
