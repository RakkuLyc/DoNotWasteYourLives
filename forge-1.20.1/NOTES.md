# Do Not Waste Your Lives for Minecraft 1.20.1

A project separate from the NeoForge 1.21.1 edition in the parent folder. It uses Java 17 and requires at least Forge 47.4.22. The `forge_version` property in `gradle.properties` sets both the version it is compiled against and the minimum accepted on client and server. Install the same JAR from `build/libs/` on both. Use a 1.20.1 world. Do not open 1.21.1 worlds in older versions.

## How to check

On this machine, go into `forge-1.20.1/` and run `export JAVA_HOME="$HOME/.local/share/ElyPrismLauncher/java/java-runtime-gamma"` in the current terminal. On another machine, use a JDK 17.

- `./gradlew build` compiles, runs the unit tests and prepares the distributable JAR. See `build/reports/tests/test/index.html`.
- `./gradlew runGameTestServer` runs tests inside the Minecraft server. Keep `run/gametest/` for the disposable world.
- `./gradlew runClient -Psmoke` creates a test world, records five deaths with the default configuration and tries to leave spectator. Check `[SMOKE]` in `run/smoke/logs/latest.log` and the images in `run/smoke/screenshots/`. If the game shows the accessibility screen on the first launch, move on to the main menu.
- In the game, press J to move the counter. The general values are in `config/donotwasteyourlives-common.toml`. If the mod does not load, look for the first `Caused by` in the instance's `logs/latest.log`.

## Implementation

`ServerEvents` receives deaths and respawns. `LivesManager` applies the rules. `ModAttachments` uses Forge's PlayerPersisted tag to keep lives and messages across respawn. `ModNetwork` sends the counter and the messages to the client. The structures use the `structures` and `loot_tables` folders and Forge's biome tags.

## Record of 2026-12-13

- `curl -IL` on the isolated network returned `Could not resolve host`. Downloading the 47.4.28 kit from the authorized official repository worked.
- `./gradlew build` with Java 21 failed in `extractServer` with `NoToolchainAvailableException` for Java 17. With ElyPrismLauncher's Java 17 the project compiled and the 36 unit tests passed.
- `./gradlew runGameTestServer` first gave 9 compilation errors in the tests. 1.20.1 uses isEdible and the LootTable field in the chest's saved data. After adapting, 20 of 44 tests failed. Forge queries the connection during login, and Minecraft's simulated player provides no channel. The tests now use EmbeddedChannel. The `c` biome tags were replaced by the equivalent `forge` ones, checked in the JAR. The palette comparison moved to Y 270 to remove natural differences underground.
- `./gradlew runClient -Psmoke` ended with `BUILD SUCCESSFUL in 1m 5s`. The client showed four lives after the first death. The server logged 4, 3, 2, 1 and 0. After the two mode change commands it logged `mode=SPECTATOR lives=0`. The game's narrator logged `Failed to load library flite`, without interrupting the test.
- `./gradlew runGameTestServer` repeated after the fixes on 2026-12-13: `All 44 required tests passed :)`. The ten palettes kept the building intact above the ground, which ruled out the hypothesis that the processor had altered the building in the earlier comparison.
- Final `./gradlew build` on 2026-12-13: `BUILD SUCCESSFUL in 10s`. The JAR was checked with Python zipfile and the XML reports with ElementTree.

## Startup failure on 2026-12-13

- `grep -nE 'Requested by|Caused by: java.lang.ClassNotFoundException' ~/Downloads/'message(6).txt'` showed Forge 47.4.22, below the minimum the mod required, on line 23 and a missing CustomSkinLoader class (IFakeIResourceManager$V1) on line 81. That ruled out the hypothesis that the installation met the requirement. Whether the second error persists with the right Forge was not checked.
- `unzip -p forge-1.20.1/build/libs/*.jar META-INF/mods.toml | grep -A2 'modId="forge"'` at the root confirmed mandatory=true and versionRange="[47.4.28,)" in the local JAR.

## Compatibility with 47.4.22 on 2026-12-13

Tests with Java 17 in temporary copies of the project. Client and server logged `Forge mod loading, version 47.4.22, for MC 1.20.1`. That ruled out a need for 47.4.28 for the features tested.

- `./gradlew build` ended with `BUILD SUCCESSFUL in 34s`. The XML files recorded 36 tests with no failures, errors or skips.
- `./gradlew -p server runGameTestServer` logged `All 44 required tests passed :)`. The server created server.properties after the initial missing-file warning.
- `./gradlew -p client runClient -Psmoke` ended with `BUILD SUCCESSFUL in 1m 13s`. Lives 4, 3, 2, 1, 0 and the lock confirmed with `mode=SPECTATOR lives=0`. The flite narrator error persisted without interrupting the game. Without CustomSkinLoader or the friend's other mods.
- `unzip -p build/libs/*.jar META-INF/mods.toml` confirmed `[47.4.22,)`. The previous JAR was kept in `build/backup-47.4.28/` and the mod version is still 1.0.0. The `clean` command can delete the backup.

## Port from 1.21.1 to Forge 1.20.1 (version 1.1.0), 2026-12-17/18

Port made by another assistant (GPT) and finished on 2026-12-18. Backup of the previous state: `../forge-backup-2026-12-17.tar.gz` (version 1.0.0). Java 17 (`~/.local/share/ElyPrismLauncher/java/java-runtime-gamma`), always with `--offline`.

Defects found and fixed (both the same mistake: a block name that only exists in 1.21 and in 1.20.1 silently becomes AIR):
- `abandoned_lab_chests.json` used `minecraft:short_grass` (in 1.20.1 it is `minecraft:grass`). The `block_match` rule turned into "matches air" and covered all the air of the lot (snow floating over iron bars). Detected by the GameTest `everyPaletteLeavesAValidLot`. Fixed: 8 occurrences.
- `abandoned_lab.nbt` had 16 `minecraft:short_grass` blocks (they became air). Palette renamed to `minecraft:grass`. Backup of the file before the change: `~/backups/forge-nbt-2026-12-17/`. `underground_bunker.nbt` and the loot JSON files were checked against the 1.20.1 blocks and items: no other invalid names.
- The `.nbt` still declares DataVersion 3955 (1.21.1); 1.20.1 loads it anyway (the test server read both structures). Not changed.

Test `everyPaletteLeavesAValidLot` (only the test changed): the 1.20.1 test world has real terrain. Two placements in different columns differed in cells the `.nbt` does not record (e.g. (4,0,8): cave clay vs. deepslate) and in trapdoors waterlogged by natural water at the edge. The test now clears the laboratory's box plus a 1-block margin (air) before each placement (`clearBox`). It passed 2 of 2 runs after that.

Pending, NOT diagnosed: `simulatormatchesthegame` ("labs differ for 500/500") failed in 2 of the 5 GameTest runs I saw and passed in the other 3. Confirmed: seed -1846436439554308728 passed twice here in the repository; the seed of the two failing runs was not recorded (the error message now carries the seed). Hypothesis: it depends on order/state between tests or on the seed, not proven. Confirmed: `LabRelocation` and `RaritySimulator` are identical to the 1.21.1 ones (code without comments) and `ConfigurableSpreadPlacement` differs in 2 lines; there is no mutable static field in these three. So the failure probably exists in 1.21.1 too (hypothesis, not tested there). It is not known which side diverges (simulator or game), so it cannot be said that the real generation is correct in that case. Deliberately not fixed.

`liquid_settings: ignore_waterlogging` is still in the JSON of both structures, but it is a 1.21 field; hypothesis (not checked): 1.20.1 ignores it, and then near water the real generation spreads water into blocks that accept it (like the trapdoors the test reported), which is normal 1.20.1 behaviour.

Final evidence (2026-12-18): `./gradlew --offline test build` = BUILD SUCCESSFUL; `runGameTestServer` = 51 tests, second run with no failures (`exit 0`); jar `build/libs/donotwasteyourlives-forge-1.20.1-1.1.0.jar` (254086 bytes) with no `short_grass` in the `.nbt` or the JSON files, `mods.toml` at 1.1.0. The real client (`runClient -Psmoke`) was NOT repeated after the data fixes; GPT only got as far as opening 4 configuration tabs before the fix.

## 2026-12-18 — Counter missing on Forge 47.4.22
- `javap -v` on `LivesHud$ModBus` in the previous JAR confirmed that Bus.MOD, required by RegisterGuiOverlaysEvent, was missing. Zero opacity in the "Forge 1.20.1 Base" instance was ruled out (hudOpacity=1.0).
- `./gradlew --offline runClient -Psmoke` in a temporary copy paused when it lost focus. With pauseOnLostFocus:false, the fixed registration showed the number and a clipped heart. Fixed the reading of the 9×9 texture for drawing at 18×18.
- `./gradlew --offline build` passed the 64 tests. A repeat of `runClient -Psmoke` with the instance's configuration showed the whole heart, x5 and x4, and ended with lives=0, SPECTATOR and [SMOKE] DONE.
- Fixed 1.1.0 JAR in build/hud-fix and installed in Forge 1.20.1 Base (identical by cmp). Backup in ~/backups/dnw-forge-hud-2026-12-18/. build/libs still holds the previous version until the next build.

## 2026-12-18 — Forge 47.4.22 audit
- In /tmp/dnw-audit.VrCivZ and probe/, `./gradlew --offline runGameTestServer --console=plain` with a temporary diagnostic of the differences. BUILD FAILED in both runs (49/51 and 50/52). Seeds 2158258412854288625 and -3432488250755600174. No change to the project code.
- simulatorMatchesTheGame 500/500 failed in both. `python3 compare.py` reproduced the 10 extra sampled coordinates with a 40-chunk grid (640 blocks), none with 31 (500 rounded). The configuration read after the comparison was 500/500. grep in run/gametest/logs/debug.log showed 14 and 13 change notifications for common.toml despite setSpacingInMemory. Hypothesis of a concurrent reload, causality not yet isolated. To check: keep the configuration fixed from server start with the same seeds.
- labPlacementFollowsThePlanInEveryRotation CLOCKWISE_180. `python3 chests.py` compared position, facing and loot table. All 18 and 7 planned chests match. The 2 and 1 extras are exclusively minecraft:chests/simple_dungeon. That ruled out an error in the mod's chest list in these cases.
- Additional test revivalBeforeRespawn with two simulated players, death, a 35-tick wait, restoreGroup and a real respawn. PROBE GroupResult[gained=0, revived=1] after alive=true mode=SURVIVAL lives=1. Did not reproduce the lock in spectator.

## 2026-12-18 — Fix of the Forge simulator comparison
- In /tmp/dnw-grid.Zhfe74, `./gradlew --offline runGameTestServer` logging the grids with seed 2158258412854288625 reproduced "labs differ for 500/500". After SET 500/500 the laboratory read 640/500 (40 chunks) and the bunker 500/500 (31 chunks). `javap -c -p ConfigFileTypeHandler` confirmed autosave. That ruled out a mathematical divergence in these cases. The screen preview keeps its fixed illustrative seed.
- The first fix passed in one, but in two, on saving and reloading 500/500, "spacing changed during simulation for seed -3432488250755600174" appeared after the file notification. LivesConfig now keeps the comparison's temporary pair separate per thread, restored in finally. CommonConfigReload publishes the validated pair, StructuresPage applies the values together and ConfigurableSpreadPlacement reads that same pair in the laboratory calculation.
- `./gradlew --offline runGameTestServer` with only RaritySimulatorGameTests, 15 repetitions of 8 pairs with each of the two seeds above, BUILD SUCCESSFUL in 31s and 29s. 240 comparisons, including 30 of 500/500. In two, INITIAL and RELOAD Spacing[lab=500, bunker=500] after switching to 128/128 and back. The whole suite and the graphical client were not repeated. The chest test is handled separately.
- `./gradlew --offline build` in release, BUILD SUCCESSFUL in 16s, 64 tests with no failure. build/simulador-fix/ holds the 1.1.0 installed in Forge 1.20.1 Base, identical by cmp, SHA-256 a35a0096d97ffca2ae5dfb0b8dff716763e574c5d3da159e6034ec323855f334. Previous backup in ~/backups/dnw-forge-simulador-2026-12-18/. The local build/libs stays old.

## 2026-12-22 — Gameplay bugs fixed (see the root `NOTES.md`)
The death-screen revive lock did exist: the earlier probe `revivalBeforeRespawn` did not reproduce it (hypothesis: waiting server ticks did not tick that player, so the safety net never ran). `RealPlayerGameTests` now covers it, the XP duplication and the fake-player crash. `runGameTestServer`: 62 tests pass. The config reload bug that could cut lives is fixed too (details in the root `NOTES.md`).

## 2026-12-23 — Release check of the final jar
Passed on Forge 47.4.22 (dedicated server, two clients, singleplayer) and started with death and respawn on 47.4.28. Details, limits and the jar's SHA-256 are in the root `NOTES.md`.
