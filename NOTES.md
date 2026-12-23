# Do Not Waste Your Lives (NeoForge 1.21.1)

Limited-lives mod. Clean reimplementation of the IDEA of the lives system from the CRYPTID 1.1.1 datapack (STEAMPWRED),
without copying code or text: its license forbids redistributing the pack. Mod ID: `donotwasteyourlives`.
Created 2026-11-26.

## Author decisions (2026-11-26)
- Lives are **per player**. Default 5, range 1 to 10 (config).
- At 0 lives the player is **locked** in spectator (no `/gamemode`, F3+F4, etc.), also in singleplayer.
- **The world is NEVER deleted** (replaces the original request; there is no world-deletion code).
- Recovering a life: **only** the `Beating Heart` item (hold right-click ~1.2 s; not consumed if already at max;
  cannot revive a player at 0). Found **only in structure chests** (no recipe).
- Changing the config later only affects NEW players; existing players are only clamped down if above the new maximum.
- Messages only for the player who died (title + subtitle on screen, no chat, no action bar), in 5 tone tiers:
  HOPEFUL (neutral/optimistic), UNEASY, ALARMING, LAST (1 life, pessimistic), FINAL (0 lives: pure lament).
- Text language: **English only** (PT-BR translation removed 2026-12-02; the game falls back to `en_us`).
  Backup of the removed file (author's machine): `~/backups/donotwasteyourlives-ptbr-2026-12-02/pt_br.json`.
- Deliberately NOT included (not requested): admin `/lives` command, gifting lives, ritual revival, world deletion.
  **Known consequence:** a solo player who reaches 0 is stuck in spectator in that world. To get out: edit the
  `playerdata` or delete the world by hand. If that is a problem, the simplest fix is an operator-only `/lives set`.

## Glorified Heart and the Heart rename (2026-12-02)
- Author decisions: a second item restores lives for the whole group; "all online players" is the group; players at 0 lives ARE revived
  (supersedes the 2026-11-26 line "cannot revive a player at 0" and the "ritual revival not included" line for this item only; the plain
  Heart still cannot revive); not obtainable yet (no recipe, no loot); name "Glorified Heart"; the Beating Heart is displayed as "Heart"
  (lang value only; id `beating_heart`, class, model, texture and the lab loot table are unchanged so existing worlds keep the item).
- Not asked, my defaults (change on request): gold recolour of the Heart texture, rarity EPIC, same 24-tick use time, revived players are
  teleported next to the user and put in the server's default game type, creative tab "Tools & Utilities" next to the Heart.
- Design points from the advisor: decision only on the server (a full client would block the use otherwise); logic takes an explicit player
  list (`restoreGroup(user, targets)`) because all GameTest mock players stay online in one shared list; lives are set to 1 BEFORE the mode
  change (a locked player's mode change is cancelled); a player on the death screen only gets the number changed (`LIVES` is `copyOnDeath`).
- Found: the GameTest mock player overrides `isSpectator()` to false and its server default game type is CREATIVE, so tests read
  `gameMode.getGameModeForPlayer()`.
- Tested 2026-12-02: `./gradlew test runGameTestServer` -> 27/27 (4 new in `GroupHeartGameTests`: mixed group of 5 incl. a fallen player taken to the
  user and the safety net not pulling it back; nobody needs a life; real item consumed; real item not consumed in creative).
  Real client (`runSmokeItemClient`, screenshots looked at): names 'Heart' / 'Glorified Heart'; gold icon in the inventory; hold + use from 2 lives -> 3
  with "Nice." and "+1 life (3)"; the 4 Heart uses and the refused use at max still work (this also re-ran the Heart after the refactor to `LifeGainEffects`);
  simulated 0 lives -> spectator HUD "x0" -> `restoreGroup` -> "x1", survival, still survival 2 s later.
  Solo at 5 lives with the Glorified Heart: action bar "Nobody needs a life right now." after the full hold, item kept (lives=5, hearts=1).
- Known limits (not decided by the author yet): offline players at 0 lives are not revived (the item sees only online players); a user already at the maximum
  gets no message when others benefit; the teleport to the user can drop a revived player from the air or into a 1-block tunnel.
- NOT tested: two real players (only one client is possible here), dedicated server, the revive of a player on the death screen, a revived player
  in another dimension/in the void, the stale-phrase fix when lives go up after a real death.

## Single-click use (2026-12-02, author request)
- Both hearts act on one right-click instead of a 1.2 s hold: the logic moved from `finishUsingItem` into `use()`; the use duration and the block
  animation were removed. The Heart still refuses at max lives (client uses the synced number to refuse at once, server decides). This supersedes
  the "hold right-click ~1.2 s" lines above and the "24 ticks" default for the Glorified Heart.
- Tested: `./gradlew test runGameTestServer` 27/27 (the item tests now call `use()`); real client `runSmokeItemClient` with one `useItem` call and no held
  key: 4 Heart uses 1->5, refused at max (item kept), Glorified Heart 2->3 (screenshot: "Nice." + "+1 life (3)"), nobody-needs case keeps the item.
- NOT tested: a real mouse click and holding the button down (vanilla repeats the use every ~4 ticks while held; harmless for a consumed Heart, but a
  Glorified Heart that benefits nobody would repeat its message).

## "Restored N players" (2026-12-02, author request)
- A Glorified Heart user whose own lives did not change (already full) now sees "Restored N players" when others were restored (N = gained + revived;
  I added "Restored 1 player" for N = 1 so it is not "1 players"; the author gave only the plural text). Not shown when the user gained a life too.
- Tested: GameTests 28/28 (new `restoredMessageOnlyWhenTheUserDidNotChange` on the decision helper `shouldAnnounce`); real client screenshots of
  the action bar text (N=3; the N=1 text was shown too but I only looked at N=3).
- NOT tested end to end: the item with a real second player (solo client only), so the message was shown by calling the helper, not by the item.
- The author approved everything else about the Glorified Heart (texts, gold icon, EPIC, teleport to the user, server default mode).

## Underground Bunker (2026-12-02)
- Author decisions: integrate `bunker-subterraneo/underground_bunker.nbt` (copied byte for byte, sha256 checked); same chest-picking system with exactly 1 chest
  and always a Glorified Heart (supersedes "Glorified Heart not obtainable yet"); spacing 60 chunks (~960x960); land biomes without water (overworld minus
  ocean, river, beach); loot = Glorified Heart + food/seeds like the lab; terrain: "adapt the terrain" (chosen over "flat sites only" and "accept as is");
  4-chunk exclusion zone around the lab (my default, approved).
- Finding that led to the terrain pad: with a plain jigsaw (start_height -9), 4 of 8 natural bunkers sat on slopes: ramp mouth floating 5-7 blocks (bunkers 3, 8),
  buried 4-10 blocks (7) or 3-4 (2), roof exposed in 27-201 of 252 columns (1, 3, 4, 8). Water: bunker 2 had 97 and bunker 6 553 water blocks in its box.
- Fix: `AdaptedJigsawStructure` + `TerrainPadPiece` (see CLAUDE.md). First version dried water in the WHOLE region (advisor found it; the code contradicted this
  note); now only water inside the pad is removed (`wet && d > 0 -> skip`). After it, same 8 bunkers (seed 20261203): approach to the ramp mouth with 1-block
  steps (max jump 1) in 6 of 8 (bunker 2 has a 2-block step ~10 blocks out, probably untouched natural terrain, not checked; bunker 4 has a ravine or tree in
  the way, left alone), water blocks in the bunker's box 0 (3 in bunker 6), every bunker exactly 1 chest with 1 Glorified Heart, 0 plain hearts, dry room.
  Exposed roof: 1 column in each bunker; HYPOTHESIS that it is the cell under a vent pipe (not checked in the .nbt).
- Region numbers (generator heights, design only; the real surface numbers are polluted by trees and ravines): deepest cut 1-32, highest fill 0-21, wall left at the
  edge of the 48x54 region 0-29 blocks. Bunkers 2 and 7 have a 29-block wall (a tall hill next to the pad: the cut slices into it); the meadow probe 13; others <= 8.
- `/place`-like probes (the code of the command: generate + placeInChunk): a meadow hillside with a 19-block range under the body (approach max jump 1, roof
  covered, chest ok, screenshot looked at: flat pad with a 1-block terraced skirt, only the vents and antenna above ground) and a river: the 54 water columns outside
  the pad before placement were all still water after (also checked by the same count on a real run: fix confirmed).
- Tested: `./gradlew test runGameTestServer` 35/35 (7 new in `BunkerGameTests`: file, loot, biome tag, 1 chest in 2000 seeds with 23 candidate spots all used,
  placement in 4 rotations chunk by chunk, pad height maths, piece save/load); real client `runSmokeBunkerClient` (log numbers above; screenshots looked at:
  bunker 1 entrance, bunker 3 entrance on a terraced pad, bunker 8 chest from above, before/after of bunker 3).
- NOT tested: a truly steep mountain (jagged peaks; the steepest was a 19-block range), the 29-block cliff next to bunkers 2 and 7 seen by eye, lakes bigger than the pad, a bunker next to a village or the lab (exclusion
  zone is data only), multiplayer, opening the chest in the GUI, walking the ramp by hand, structure save/reload of a real world with a bunker (only the piece's NBT round trip).
- Known: the terraced hillside around a levelled bunker is visibly artificial (1-block steps); the chest sits in the rooms, sometimes behind benches.
- Open options for the author (data/code, not done): exclude mountains (`#minecraft:is_mountain` in the tag's `remove`) or reject sites whose edge wall is above a limit.

## Lab structure (2026-12-02)
- The author asked to integrate the laboratory from `~/mc-estruturas/outros-mods/donotwasteyourlives/laboratorio-abandonado/`
  into the mod and to **remove all containers** first; the next steps (worldgen, loot) will be explained by the author later.
- Scope of the first step: ONLY the template file `src/main/resources/data/donotwasteyourlives/structure/abandoned_lab.nbt`
  (42x23x36, DataVersion 3955, ground layer y=7, front towards -Z). (Superseded by the next section: it now generates in the world.) Bare placement by hand with
  `/place template donotwasteyourlives:abandoned_lab x y z` using y = (Y of the top grass block) - 7, i.e. `~ ~-8 ~` standing on flat ground (normal world, not superflat). No structure set, no biome tag, no loot table.
- "Containers" = the 21 chests (7) and barrels (14) the author counted in the lab notes (15 in the basement, 6 on the ground floor).
  Each was replaced by `air` (y >= 7) or `cave_air` (basement); the cell is kept in the file (a missing cell would keep terrain).
  Still in the lab, empty: 6 brewing stands, 1 furnace, 3 smokers, 1 blast furnace, 5 lecterns (23 bookshelves are decoration).
  If the author wants those removed too, it is the same script with more block names.
- Source file: `abandoned_lab.nbt` in the author's `mc-estruturas` folder, sha256
  `692d93e45a4c775fb6f3303b99db5a9310b806c52ef3e3dfc406ea7f51b8af07` (left untouched). Mod file sha256
  `7b4b05a26189326d1090cc10591867e9b94b0b0f69aab83f155c3d7916a1a65b`. Generated by loading the source with the author's own NBT
  reader, swapping the 21 palette states and pruning the 7 unused palette entries (196 -> 189).
- Removed containers, in file coordinates `(x,y,z) block facing`: (5,2,19) barrel west; (5,2,20) chest east; (5,8,27) barrel up; (8,2,28) barrel west; (11,8,9) chest south; (15,2,20) barrel east; (15,8,30) chest north; (16,8,30) barrel up; (23,2,16) barrel up; (23,2,30) chest east; (23,3,16) barrel west; (24,2,16) barrel east; (25,2,16) chest south; (32,8,26) barrel east; (33,8,26) barrel up; (34,2,16) chest south; (35,2,16) barrel up; (36,2,17) barrel east; (36,2,18) barrel up; (36,2,26) chest west; (36,2,27) barrel up.
- Note: the `mc-estruturas` README says 42x21x36; the real file size is 42x23x36.

## Lab worldgen and chests (2026-12-02, second step)
Author decisions (asked and answered 2026-12-02): keep the other empty "furniture containers" as they are; chests may stand on **any free floor**
(search at generation time, not a fixed list); **both** chests hold a Beating Heart (the author corrected "1 heart in 1 of them"), together with
vanilla-style seeds and food; spacing **40 chunks** ("less rare"); do it now. Assumptions I made (not asked): overworld only (biome tag
`#minecraft:is_overworld`, oceans included at that time; since 2026-12-02 water biomes are excluded, see the section Lab spawn rule and biome terrain), 1 or 2 chests 50/50, frequency 1.
- Data: `worldgen/structure/abandoned_lab.json` (`minecraft:jigsaw`, `single_pool_element` because `legacy_single_pool_element` drops air cells),
  `worldgen/template_pool`, `worldgen/processor_list/abandoned_lab_chests.json`, `worldgen/structure_set/abandoned_lab.json` (`random_spread`
  spacing 40, separation 16, salt 1884520731), `tags/worldgen/biome/has_abandoned_lab.json`, `loot_table/chests/abandoned_lab.json`.
- Java: `ModStructures` (registers the processor type `donotwasteyourlives:lab_chests`), `worldgen/LabChestsProcessor`, `worldgen/LabChestPicker`.
- How it works: the structure is placed chunk by chunk, and `finalizeProcessing` runs for each chunk with the WHOLE block list. The original and
  processed lists are parallel (same index = same block), so the picker works on the originals (file coordinates, unrotated) and writes the chest
  into the processed list at the same index; the placement then rotates the chest with the structure (all 4 rotations tested). The seed is
  `Mth.getSeed(offset) ^ salt` through `XoroshiroRandomSource`, so every chunk agrees. (The legacy `RandomSource.create(seed)` gives almost the same first
  number for similar seeds: the first test run got 2000 of 2000 two-chest labs with seeds 0..1999.)
- Spot rules (all in `LabChestPicker`): floor level y=2 or y=8 (`floor_levels`; a first version allowed any height and picked 24 odd spots on top of iron
  blocks, hay, bookshelves and black concrete pillars), inside x 4-37, z 8-33 (building and basement; the entrance canopy and the quarantine tent are
  outside it), roof within 10 blocks, solid block behind, air in front (2 high) and above, nothing from the tags doors/trapdoors/stairs/climbable/
  fence gates/beds within 1 block (horizontally, 2 high), two chests >= 10 blocks apart in X or Z or >= 4 floors apart (so they never merge into a double chest).
  Result on the real file: 206 spots (108 in the basement, 98 on the ground floor).
- `terrain_adaptation: none` on purpose: `Beardifier` measures from the bottom of the piece box (the basement floor, 7 below the street), so `beard_thin`
  would reshape the ground around the basement level, not the street (read in the code, not tried).
- **Flooded ocean basements (found 2026-12-02, fixed):** the jigsaw default is `liquid_settings: apply_waterlogging`, so in an ocean every waterloggable block
  placed in a water cell (chest, lantern, pane...) became a water source and flooded the basement; the first worldgen run showed the ocean chest standing in
  water (`worldgen_ocean_chest.png`) and I only noticed after the advisor asked for that screenshot. Fix: `"liquid_settings": "ignore_waterlogging"` in
  `worldgen/structure/abandoned_lab.json`. The file itself has no waterlogged block and the whole basement box is recorded (checked). My first water metric
  (13x13 window around the chest) also counted ocean water behind the walls and was wrong; the final one is a flood fill through air/water cells from the chest.
- `start_height -7` with `WORLD_SURFACE_WG`: checked on 5 natural labs, street minus terrain at the centre = 0 in all of them.

## How it works (src/main/java/com/donotwasteyourlives)
- `LivesConfig`: `config/donotwasteyourlives-common.toml` -> `startingLives` (1-10, default 5) and `heartChestChance` (default 0.05).
- `ModAttachments`: lives are stored INSIDE the player (survive death and restarts). The initial value is only created
  on first read, so changing the config does not affect players who already played.
- `lives/LivesManager`: all the rules (count a death, gain a life, force spectator, sync).
- `lives/DeathTier` (pure logic, tested): picks the message tier from remaining lives and the maximum.
- `lives/DeathMessenger`: title + phrase + sound, only for that player. Shown on RESPAWN (the death screen would cover the title).
- `event/ServerEvents`: death (LOWEST priority, not counted if a totem cancelled it), login, respawn, game-mode lock, 1/s check.
- `network` + `client/ClientLivesState` + `client/LivesHud`: the server sends `(lives, max)`; the client draws "♥ xN" at the top left
  (last life = pulsing red number; 0 = gray).
- `lives/LineWrapper` + `network/DeathLinePayload` + `client/DeathLineOverlay` + `client/ClientDeathLine`: see "Phrase line wrapping".
- `event/LootEvents`: injects the Beating Heart into structure chests (list in `STRUCTURE_CHESTS`).
- `item/BeatingHeartItem`, `lives/NiceColor`: the item and the green "Nice." title shown after gaining a life.

## Verified facts in NeoForge 21.1.219 code
- `PlayerChangeGameModeEvent` is cancelable and only fired by `ServerPlayer.setGameMode` (used by `/gamemode`, `/defaultgamemode`, F3+F4).
- **Loophole:** login (`loadGameTypes`) and respawn (`restoreFrom`) set the mode WITHOUT firing the event. Hence the check every 20 ticks
  and re-applying on login/respawn (`LivesManager.enforceSpectator`).
- `PacketDistributor.sendToPlayer` throws if the channel was not negotiated; so `sync` checks `connection.hasChannel`.
- `@EventBusSubscriber(bus=...)` is deprecated: NeoForge detects the bus from the event type.
- The vanilla subtitle is a single line at 2x scale with no wrapping (checked in `Gui.java`).

## Build / test (always with Java 21)
- `JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew build` -> `build/libs/donotwasteyourlives-neoforge-1.21.1-1.0.0.jar`
- `./gradlew test` -> 67 JUnit tests.
- `./gradlew runGameTestServer` -> 57 server tests (see "Verification tools" in `CLAUDE.md`).

## Tested
- 2026-11-26: `./gradlew clean build runGameTestServer` OK; JAR ~32 KB with no test code.
- Config: 15 becomes 10; 0 and -3 become 1; 7, 1 and 10 stay. The generated file shows `Default: 5` and `Range: 1 ~ 10`.
- Real client: 5->0 lives in 5 deaths, spectator at 0, `/gamemode creative|survival` sent by the client did NOT leave spectator.
  Screenshots checked: HUD x5..x0 (x1 red, x0 gray), title and phrase per tier.
- Beating Heart (GameTest): appears in structure chests at the configured chance (simple_dungeon, ancient_city, woodland_mansion;
  4000 openings each, 60%-140% of expected) and does NOT appear in spawn_bonus_chest or village_plains_house. Does not stack (`heartDoesNotStack`).
- Beating Heart (real client): inventory icon with counter; 3 lives + hold ~1.4 s -> 4 lives, 1 heart left, particles and action bar "+1 life (4)";
  at 5 lives (max) -> "Your lives are already full.", stays 5 and the heart is NOT consumed.
- 2026-12-02 (latest full run): 20/20 GameTests, 20/20 JUnit tests, `./gradlew build` OK, JAR 67 KB with `abandoned_lab.nbt` and no test code.
- 2026-12-02 lab file: per-cell diff against the source (by block name and properties, not palette index): same size, same set of 28238
  recorded cells, exactly 21 changed (all chest/barrel -> air/cave_air), no other cell touched. Counter-proof: with the original file
  copied in, `labHasNoContainers` fails ("lab still has 7 x Chest"); file restored and re-verified.
- 2026-12-02 lab chests, GameTests (23/23): loot table rolled 500 times (always exactly 1 heart, at least 2 other stacks, only seeds/food);
  spot selection on the real file: 206 candidates, 2000 seeds gave 1004 labs with 1 chest and 996 with 2, all 206 spots used, same seed = same choice, two chests
  never closer than the limit; placement with the processor taken from the JSON registry, chunk by chunk, 4 rotations x 3 positions: 12 placements,
  19 chests, every chest has a solid block behind, free air in front and above, is a single chest, has the lab loot table and 1 heart.
- 2026-12-02 lab worldgen on the real client (`runSmokeWorldgenClient`, seed 20261203, throwaway world): from 5 search points the game had generated 5 labs on
  its own, 136-411 blocks away: forest (2), ocean, swamp, lukewarm ocean. Street minus terrain = 0 for all 5. Chests: 2, 1, 1, 2, 2; every chest 1 heart plus 2-14 other
  items. `/place structure` in an ocean (1 chest) and on a hill in `meadow` (2 chests, chests at y 93 and 99): 1 heart each. Looked at the screenshots
  `run/smoke/screenshots/worldgen_*`: forest lab among trees (a treetop touches the roof), ocean lab as a small island at the water surface (the lot floats
  on the water), hill lab on a terraced ledge, basement chest against the wall facing the room with the floor intact. Client closed itself.
  After the water fix (same seed, same labs): all 12 chests `waterlogged=false` and 0 water in the room connected to the chest (rooms of 121-6000 cells),
  including the lab 5 (lukewarm ocean) basement and the ocean placement; the previously flooded ocean chest is now dry (screenshot looked at).
- 2026-12-02 lab on the real client (`runSmokeStructureClient`, throwaway world, real `/place template`): scan of the placed box found
  13818 non-air blocks, `chest=0 barrel=0`; only brewing stand x6, furnace x1, smoker x3, blast furnace x1 block entities. Screenshots
  `struct_05` (basement), `struct_06` and `struct_07` (ground floor) looked at: empty floor where the containers stood, rest intact;
  exterior view (`struct_02`) shows the building. The first run took some shots while the camera was still settling (06/07 showed the
  outside); the second run logged eye position = wanted position for all 8 cameras and 06/07 were inside.

## Movable lives counter (2026-12-02)
- Request: custom position for the lives counter, dragged by hand or with presets for all corners, opened by a keyboard shortcut.
  User choices: key `J`; presets = 4 corners + 4 edge middles (8). Design checked with the advisor before coding.
- Design: client config (`HudConfig`, CLIENT type) stores fractions 0..1; `HudLayout` (pure maths, JUnit) turns them into pixels; `LivesHud.drawCounter`
  is shared by the HUD layer and the edit screen (the layer skips while the screen is open, so there is no double draw and no blur on the counter);
  `HudPositionScreen` overrides `renderBackground` (1.21 would blur the HUD under it); `ModKeys` registers the key (IN_GAME context) and opens the screen on tick.
- Width uses "x" + max lives, so "x5" -> "x10" does not move the heart.
- Tested (2026-12-02, `./gradlew runSmokeHudClient`, real client 2560x1440, GUI 427x240): the real `J` key (through `keyboardHandler.keyPress`) opened the screen and a
  second `J` closed it; default = heart at pixel (6, 6), same as before; drag (screen.mouseClicked/Dragged/Released) landed at fx 0.764 / fy 0.271; all 8 presets gave
  the expected pixels (e.g. top right 375,6; bottom 191,216); "x10" at top right fits (heart at 363); `donotwasteyourlives-client.toml` was written. Screens looked at:
  default, edit screen (not blurred), dragged, x10 top right, bottom centre. `./gradlew test runGameTestServer build`: all JUnit and 35/35 GameTests pass.
- Seen on screen: the "Bottom" preset covers the hotbar (heart and "x5" over slots 4-5). Decision (author, 2026-12-02): keep the presets literal at the screen edge
  (no lift above the status bars); dragging stays free. Also not handled: other overlaps (potion icons, boss bars, chat).
- The author tested it by hand on the real client (`runPlayClient`) and approved it on 2026-12-02.
- NOT tested: a real physical mouse drag (the script calls the screen's mouse methods), other resolutions / GUI scales, rebinding the key in Controls and key conflicts with other mods,
  multiplayer (the screen does not pause the game there), the screen with F1 (`hideGui`) on.

## Configurable rarity of the lab and the bunker (2026-12-04)
- Request: change the rarity by hand as "blocks per distance" (e.g. 500 x 500), with the current values shown as comments in the config file.
- Facts checked in the game's code: the structure-set JSON holds `spacing`/`separation` (chunks) in private final fields, so a plain config cannot change them; the vanilla `RandomSpreadStructurePlacement` is not final.
  Decision (author, with options): one number per structure (the square size in blocks; separation derived as 40%, the ratio of today's 16/40 and 24/60), rounded to the nearest chunk, comments show default, chunks and gap.
- Implementation: placement type `donotwasteyourlives:configurable_spread` (`ConfigurableSpreadPlacement` extends the vanilla class, so `/locate` and maps keep working), `SpreadMath` (pure), config `labSpacingBlocks` (default 640) and `bunkerSpacingBlocks` (default 960), range 128-16000.
  The structure sets keep `source`, `salt` and the bunker's `exclusion_zone`. Read when the structure set loads (world opened / server started), not by `/reload`.
- Tests (2026-12-04): JUnit `SpreadMathTest` (defaults give 40/16 and 60/24 exactly; 500 -> 31/12; separation < spacing for every value 128..16000).
  GameTests (40/40 pass): with the default config the lab and bunker placements return the SAME chunk as a vanilla `random_spread` 40/16 (salt 1884520731) and 60/24 (salt 1597730843) for 4386 positions each (3 seeds), so the candidate positions do not shift (but see the correction below: the exclusion zone moved later, so which candidates actually generate did change);
  with `labSpacingBlocks=500`, `bunkerSpacingBlocks=1300` in the server config the loaded placements were 31/12 and 81/32 (config file restored afterwards).
  Real client (`runSmokeWorldgenClient`, lab=500): the nearest-structure search (the code behind `/locate`) found 5 distinct natural labs (208 to 987 blocks from the start points), each with 1-2 chests with 1 Heart; client closed, config restored.
- Consequences noted: in an existing world the grid moves for chunks not yet generated (a new lab can appear near an old one).
- MEASURED (GameTest `measureBunkerSuppressionByLabSpacing`, 3 seeds, about 43,000 bunker spots, bunker 960): the bunker's 4-chunk exclusion zone (checked over a 9x9 chunk window, `hasStructureChunkInRange`) counts lab spots, ocean ones too, so the share of bunker spots lost is
  lab 640 = 5%, 500 = 8%, 400 = 13%, 300 = 23%, 256 = 31%, 200 = 46%, 128 = 92%. At the allowed minimum (128) the bunker, the only source of the Glorified Heart, almost never generates. The range is still 128-16000, to be decided by the author.
- MEASURED alternatives (2026-12-04, GameTests `measureAlternativeBOnlyCountLabsInValidBiomes` and `measureAlternativeCLabsLostNearBunkers`, 3 fixed seeds, 24,300 bunker spots, default-world biome source; the valid biome is read at y=63 in the chunk centre, an approximation of the real start check):
  - B (only lab spots in a valid biome block the bunker): share of bunker spots lost, lab 640/500/400/300/256/200/128 = now 5/8/13/23/31/47/92% -> with B 3/5/8/14/19/28/59%. About 61% of lab spots are in a valid biome. B cuts the loss by roughly 40%, and at 128 the bunker still loses 59%.
  - C (exclusion moved to the lab, so labs near a bunker spot are dropped instead): share of LAB spots lost = 2.1-2.3% for every lab value when the bunker is 960; 8.4-8.6% when the bunker is 500, except lab 500 + bunker 500 = 19.1% (same 31-chunk grid for both, so both spots fall in the same 19x19 area). The bunker would keep exactly its configured rarity (apart from its own biome check).
  - Decision (author, 2026-12-04): implement C; the minimum of both settings stays 128.
- Implemented C (2026-12-04): `exclusion_zone` (4 chunks) moved from `underground_bunker.json` to `abandoned_lab.json` (other_set = the bunker set); no Java change besides the config comment. GameTest `exclusionZoneBelongsToTheLabNotTheBunker` (level seed, `isStructureChunk` with the real generator state):
  2500 bunker spots never blocked, 116 lab spots within 4 chunks blocked, 140 farther lab spots allowed. Mutation check: with the old data files the test fails ("bunker spot [-1477, 846] was blocked"). 44/44 GameTests pass.
  Real client (`runSmokeBunkerClient`, lab=128, bunker 960, the case that lost 92% of bunker spots before): 8 distinct natural bunkers found, each with 1 chest holding 1 Glorified Heart; client exited by itself, config restored.
  CORRECTION (2026-12-04): earlier I told the author that existing worlds do not change at the default settings. That was only true for the candidate positions. Since C, at defaults, about 2.1% of lab spots (those within 4 chunks of a bunker spot) are dropped and the roughly 5% of bunker spots that the old rule blocked now generate.
  Hypothesis, not verified: in a world generated before this change a newly allowed bunker can appear within 4 chunks of an already generated lab; its pieces and terrain pad cannot be placed into chunks that already exist, so it may come out cut off next to the lab.
  Not tested for C: labs next to bunkers in a real world by eye (no screenshot of a lab near a bunker spot), the lab count actually obtained at lab 128, a dedicated server.
- Extra evidence the real client world used lab=500: two labs found there (chunks -215 and -243) are impossible under the old 40/16 grid (offsets 25 and 37, the old maximum is 23) and fit 31/12 (offsets 2 and 5).
- Not tested: editing the config while the game is open (every run edited the file before launching; edit it with the game closed), a real typed `/locate` command (the same search function was exercised), a dedicated server, the bunker at a non-default value in a real world, the density actually obtained at very small values (128), an existing world after changing the value.

## Limit 15, separate start and cap, no repeated phrase (2026-12-04)
- Request: raise the limit to 15, with a study of making the death phrases follow the percentage of remaining lives before implementing.
- Study (numbers computed, not guessed): the tier rule `DeathTier.of(remaining, max)` ALREADY scales with the maximum (the middle deaths are split in 3 equal bands;
  1 life = LAST and 0 = FINAL are fixed). A pure percentage rule (66/33) gives the same result at max 10 but changes the approved default 5 (HUALF -> HUULF, the alarming
  tier disappears). Decision (author): keep the rule. The real issue at 15 is repetition: 6 phrases per tier and 5 consecutive HOPEFUL deaths give a 91% chance that some phrase repeats.
- Decisions (author): `startingLives` and `maxLives` are separate settings, both 1-15, default 5; a start above the cap uses the cap (no crash); keep the tier rule;
  never repeat the last phrase. Advisor point accepted and confirmed by the author: tiers are measured against `startingLives` (with cap 15 and start 5, measuring against the cap
  made the FIRST death alarming); the "Nice." green stays relative to the cap.
- Upgrade note: an existing server that had `startingLives` above 5 (which was also its cap) gets `maxLives = 5` filled in with the default, and the login clamp cuts everyone
  down to 5 until `maxLives` is set too.
- The last phrase key is kept per player in the attachment `last_death_message` (serialized, so it survives restarts, and `copyOnDeath`, because the message is sent after respawn on a new player object).
- Tests (2026-12-04): `./gradlew build test runGameTestServer`: all JUnit pass (new: `LivesMathTest`, 15-life tier sequence, bonus lives above the start count as HOPEFUL, no-repeat pick never returns the last index and can return every other) and 38/38 GameTests pass.
  - `runSmokeClient` with `startingLives=15`, `maxLives=15`: 15 deaths, tiers H H H H H U U U U A A A A L F, phrase keys of consecutive deaths all differ inside each tier (hopeful 6,3,6,4,2; uneasy 4,2,1,6; alarming 2,6,3,4), final lock still SPECTATOR (`/gamemode` cancelled). Screenshots looked at: "14 lives remain" (gray) + "Be better prepared next time"; "LAST LIFE" (dark red) + "This may be your last breath.".
  - `runSmokeClient` with `startingLives=5`, `maxLives=15` (the decided case): starts with 5, death keys hopeful.4, uneasy.3, alarming.5, last.5, final.2, i.e. HUALF with the start as the basis (measuring against the cap would make death 1 alarming); lock SPECTATOR.
  - `runSmokeHudClient` (fake 15/15): "x15" at top right fits, pixel (363, 6), elementWidth 58, heart did not move.
  - The test client hung after `DONE` on shutdown in both death runs and was killed by pid; the smoke config was restored (5/5).
- Not tested: a Heart giving lives above the start (5 -> 6 with cap 15; every GameTest runs at the 5/5 default), the no-repeat memory across a real server restart, the config files on a dedicated server, other resolutions/GUI scales for "x15". The "Nice." colour at 15 is only covered by JUnit.

## Lab spawn rule and biome terrain (2026-12-02)
- Trigger: the author flew over the map in Spectator and found 4 labs, 2 in oceans and 1 on a beach (the tag was `#minecraft:is_overworld`, water included).
  Decisions (author): the lab inherits only the BIOME rule of the bunker (overworld minus ocean, river, beach), NOT its rarity (spacing stays 40/16);
  the terrain around the lab changes with the biome by swapping blocks and vegetation (not by moving terrain); the proposed table was approved as is.
  Consequence (told to the author): a start that lands in water is dropped, so real density is a bit lower than 1 per 640x640.
- Implementation: `LabBiomeProcessor` + palettes in JSON (see CLAUDE.md, "Biome terrain"). The advisor was consulted before the plan.
- BUG FOUND by the real client and fixed: the first version read the biome with `level.getBiome()`; during world generation that throws
  `IllegalStateException: Requested chunk unavailable during world generation` when the lot centre chunk is outside the region of the chunk being generated
  (the worldgen crashed). I had read `LevelReader.getNoiseBiome` ("chunk null -> uncached") and wrongly judged it safe; `WorldGenRegion.getChunk` throws instead of
  returning null. Fixed with `level.getLevel().getUncachedNoiseBiome(...)`. The GameTests cannot catch this (a `ServerLevel` is not a `WorldGenRegion`): only the
  smoke run with natural generation did.
- Tested: `./gradlew test runGameTestServer`: 38/38 (3 new: tag excludes water and allows the land biomes; 31 biome keys pick the expected palette, order pinned,
  e.g. snowy_taiga -> snowy, meadow/plains/forest -> none; every palette changes the lot, leaves the building box identical to the plain template, removes the
  expected block, keeps tall plants whole, and everything it changed can survive where it ended up, 150-700 checks per palette). The template is placed like the
  real jigsaw (`setKnownShape(true)`, flags 18). Mutation check: a deliberately wrong `stony` rule (grass tuft on stone) now FAILS the test
  ("short_grass cannot survive on cobblestone"). WRONG CLAIM RETRACTED: an earlier version of this note and of CLAUDE.md said the game erases unsupported plants
  itself on placement; that only happens with the default `StructurePlaceSettings` (what my first test used). The real path (known shape) leaves them in place, they would
  pop off at the first neighbour update. The advisor flagged it and I confirmed it in `SinglePoolElement` (lines 160-178) and `StructureTemplate`.
  The restored check found one real problem: desert dead bushes on sandstone. Fix = deviation from the table the author approved: the desert ground is sand only (no sandstone).
- Tested on the real client (`runSmokeBiomeLotClient`, seed 20261203, `/place structure` at grid spots where the biome covers +-70 blocks; biome at the lab centre
  confirmed in the log). What the screens PROVE: desert (sand all around the building, no grass in the ring) and the plains control (green lot). Colour
  consistent but NOT decisive: badlands (natural badlands has the same colours; the ring count in the log missed the lot because the surface height was taken at a corner),
  jungle and swamp (lab placed and biome confirmed, but the palette effect cannot be told apart from the natural ground on screen). Crash fix evidence: run 2 used the same
  seed and the same search as the run that crashed (`Requested chunk unavailable`) and finished without the exception. Screenshots `run/smoke/screenshots/biomelot_*`
  looked at: plains, desert (oblique and top), badlands, jungle, swamp (oblique).
- Seen on the screens (not changed): in badlands the lab stood on top of a mesa with its basement block exposed over a canyon, and in swamp the front of the lot
  was over a pond (terrain adaptation is `none` for the lab; the bunker pad is not used here, by the author's choice: possible later step). The roof of the building keeps its moss in a desert.
  Known limit: sand, red sand and gravel at an overhanging lot edge (badlands canyon) can hang there and fall when touched.
- NOT tested on screen: snowy, cherry grove (no big enough area in an 8000x8000 grid), savanna, taiga, stony, mushroom, and the mud/podzol/pink petals blocks
  themselves (only data and the GameTests). Natural generation of many labs after the fix (only the smoke run's chunk loading). A lab at the edge of a biome gets
  the palette of its centre only.

## Tone tiers (2026-11-26, verified on screen)
- HOPEFUL (gray), UNEASY (gold), ALARMING (red), LAST (dark red bold), FINAL (light gray #CFCFCF italic; it was dark gray and vanished in dark scenes).
- The author supplied the current 30 phrases (5 groups -> 5 tiers, 6 each) on 2026-12-02; they are applied as written.
  Typos corrected on 2026-12-02 ("plent" -> "plenty", "die?." -> "die?", "forsaken you,not yet" -> "forsake you, not yet"). See `PHRASES.txt`. Previous phrases: backup `~/backups/donotwasteyourlives-frases-2026-12-02/` (author's machine).

## "Nice." title (2026-11-26)
- After gaining a life, a green "Nice." title appears. Its shade depends on lives AFTER gaining: `lives/NiceColor` (pure, `NiceColorTest`),
  from #1B5900 (few lives) to #4DFF00 (full lives), interpolated between 1 and the config maximum. Colors CHOSEN by the author (the first ones, #1E8A32 to #A6FFA6, were rejected).
  Verified on the real client with 2, 3, 4 and 5 lives: progressively lighter (measured #3FA54E, #61C36B, #82DF87, #A4FCA4; slightly off target because of the animation fade).
  WARNING: #1B5900 is very dark and may be hard to read in dark scenes (cave, night); not tested there.
- The item notices ("+1 life", "Your lives are already full.") use the ACTION BAR. The author asked for DEATH messages on screen only (no action bar);
  it was not decided whether that also applies to the item notices.

## Phrase line wrapping (2026-12-02)
- Author's rule: a phrase over 37 characters is broken into lines; a broken line never ends in a consonant (the last LETTER, ignoring punctuation, must be a vowel).
  Implementation: break only at spaces, at the LAST space within the limit whose preceding text ends in a vowel; if none works, use the last space that fits
  (fallback); with no space, cut at the limit. The final line of a phrase may end in a consonant (e.g. "everlasting."). The author confirmed this reading.
- The vanilla subtitle does not wrap, so the phrase now travels in its own packet (`DeathLinePayload`) and is drawn by `DeathLineOverlay`
  (same position, 2x scale and 10/70/30 tick timing as the subtitle). If the client lacks the channel, it falls back to the vanilla subtitle. The title is still vanilla.
- Pixel guard: the 37-character limit alone was NOT enough. At the automatic GUI scale (427x240 at 2560x1440) a 35-character bold line overflowed the edge.
  `DeathLineOverlay` also wraps by real width (`font.width`, available width = guiWidth/2 - 16). Covered by `LineWrapperTest` (simulated width).
- `LangFilesTest` requires every phrase to fit in at most 2 lines of up to 37 characters, with broken lines ending in vowels.
- Verified on the real client (2560x1440, automatic scale, forced phrases over 37 characters, full uncropped image): all lines fit, 2 centered lines, tier colors OK.
- Regression fix: the death phrase now lives on the client (`ClientDeathLine`), so the empty subtitle sent before "Nice." does not clear it;
  `ClientLivesState.update` clears the phrase when lives go UP. This fix was NOT tested on the real client (`runSmokeItemClient` not re-run afterwards).

## NOT tested
- Sound and the hold animation of the item (screenshots are still images; sound was not heard). Client use was simulated with the right button held + `gameMode.useItem`, not a real mouse.
- Fade timing (10/70/30 ticks) is only seen in still screenshots.
- A physical chest with a Heart in the world (injection was tested via loot tables, not by opening a generated chest).
- Real multiplayer with 2+ players and a dedicated server with a connected client (only the test server loaded the mod).
- F3+F4 and `/defaultgamemode` were tested indirectly (same `ServerPlayer.setGameMode` path), not through the UI.
- Reopening a world already at 0 lives (spectator coming from disk): covered by logic only (1 s check), not by a test.
- Compatibility with other mods that touch game mode or death.
- Config screen: a client connected to a dedicated server (only singleplayer and the main menu were tested); keyboard-only navigation of the pages;
  the Forge 1.20.1 edition has no config screen yet (stage C).

- Lab: the front part (z 0-6) has no basement, so over a cave or a cliff edge it can hang; only one hill, two oceans and forests were looked at (swamp and
  lukewarm ocean were scanned but not looked at). In an ocean the lot floats at the water surface. Labs may overlap villages or other structures
  (no `exclusion_zone` yet). The rate is one lab per about 640x640 blocks and each gives 1-2 hearts: lives become plentiful (the author's choice).
- Lab chests: not tested in multiplayer or on a dedicated server; the in-game chest GUI was not opened (contents read from the block entity); the hearts count
  per lab (1 or 2 chests, each with 1) has not been balanced against `startingLives`.
- Lab: real multiplayer / dedicated server placement not tested. Screenshots 01, 03, 04 and 08 of the structure run were not looked at.

## Pending / warnings
- `runSmokeClient`: in 2 of 3 runs the client hung on exit (black window) AFTER the script finished and the server saved. Reproducible.
  Cause not investigated (suspect: the test tooling / dev client shutdown, not the mod). If it happens: `kill` the java process with `fml.modFolders=donotwasteyourlives`.
- `run/` is test output (git-ignored); it can be deleted.

## Session handoff (2026-12-02) - read this first in a new session (Glorified Heart added later the same day: see its section above)
**State:** the mod is functionally complete and verified (see "Tested"). Latest full run: `./gradlew build runGameTestServer` OK, 23/23 GameTests, 20/20 JUnit. 2026-12-02 (later): the lab template was added without containers and then generated in the world with 1-2 heart chests (see "Lab structure" and "Lab worldgen and chests"). JAR: `build/libs/donotwasteyourlives-1.0.0.jar`. GitHub: `RakkuLyc/DoNotWasteYourLives` (private), branch `main`, 4 commits, in sync with the remote. History was rewritten once on 2026-12-02 with the user's explicit approval (force-push), so older commit hashes no longer exist. Working rules are in `CLAUDE.md` (ask, wait for approval, test on the real client after every change, English docs, RakkuLyc identity, push only approved work, never force-push without explicit approval).

**What was done in this session (chronological):** phrase set replaced by the author's 30 phrases; PT-BR removed (English only); line wrapping for phrases over 37 characters with the vowel rule (`LineWrapper`) plus a pixel-width guard, drawn by a custom overlay because the vanilla subtitle cannot wrap; typos fixed ("plenty", "die?", "forsake you, not yet."); repository created and pushed; docs translated to English; `CLAUDE.md` consolidated (modeled on the AMC repository's).

**Open decisions (ask the author, do not decide alone):**
1. Should the item notices ("+1 life (N)", "Your lives are already full.") leave the action bar? The author asked for DEATH messages on screen only; undecided for the item.
2. Grammar/style left unchanged on purpose: "Your determination is sure everlasting." sounds odd; apostrophes are mixed (curly in `It’s`, `They’ll`, `They don’t`; straight in `shouldn't`, `Don't`).
3. Solo player at 0 lives is stuck in spectator (no admin command by design). Add an operator-only `/lives set`? Not requested.

**Not tested yet (see also "NOT tested"):** the fix that clears the death phrase when lives go up (`ClientLivesState.update`) on the real client (`runSmokeItemClient` not re-run); "Nice." color #1B5900 in dark scenes; sound and fade timing; real multiplayer / dedicated server with a connected client; reopening a world already at 0 lives; a physical chest with a Heart; compatibility with other mods.

**How to test (practical notes):**
- Real client scripts: `./gradlew runSmokeClient`, `runSmokeItemClient`, `runPlayClient`. Screenshots in `run/smoke/screenshots` and `run/play/screenshots` (git-ignored; the author's own screenshots are in `run/play/screenshots`). The smoke client sometimes hangs on exit after the script finishes ("DONE" in the log): close it by killing the java process whose command line has `fml.modFolders=donotwasteyourlives`, and always close test clients when finished.
- The smoke client uses the automatic GUI scale (427x240 at 2560x1440), the same the author plays with; a test at another scale can hide overflow problems. Look at full, uncropped screenshots.
- To test long phrases on screen without editing the lang file: temporarily overwrite the phrase keys in `build/resources/main/assets/donotwasteyourlives/lang/en_us.json` (so every message of a tier is a long phrase), then run `./gradlew runSmokeClient -x processResources`; rebuild (`./gradlew clean build`) afterwards to restore the real file.
- Lang test limits: every phrase must fit in at most 2 lines of 37 characters with broken lines ending in vowels (`LangFilesTest`).

**Next steps (suggested, in order):** answer the open decisions above; re-run `runSmokeItemClient` to check the "Nice." fix; then pick from the "NOT tested" list. Per the rules, do not start a new feature before the author approves the previous step.

### 2026-12-13 — Totem on the NeoForge 1.21.1 client
Temporary copy with an adapted ClientSmokeTest, `JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew --offline runSmokeClient --console=plain`. The first run ended before the world loaded (BUILD FAILED). With onboardAccessibility and pauseOnLostFocus off: survival, 100 fall damage at 20 health. A totem was consumed in each hand separately, health 1 and 5 lives kept after 3 s. Without a totem: death screen and 5 -> 4. Rejected: a life being taken when a totem fires, in this scenario.

## 2026-12-13 — Config changes while the game runs (NeoForge and Forge 1.20.1)

- ConfigurableSpreadPlacement swaps its grid when the spacing changes. This applies to new generation attempts. Old areas keep their structures and /locate uses the new grid. This replaces the earlier note that the value is only read when a world is opened.
- LootEvents reads the chance at every roll (loot condition `donotwasteyourlives:heart_chance`). ServerEvents re-applies the lives cap and sends the counter when maxLives changes. startingLives is still only the value for new players.
- In temporary copies, `./gradlew --offline build runGameTestServer --console=plain` passed in both editions (36 unit tests and 44 server tests per edition). Extra test with `./gradlew --offline runGameTestServer` and the TOML edited during the run in /tmp/dnw-live.BRMRdI/*-probe. The 80 fast cycles did not guarantee the file was re-read (Neo 5 5 40 60 hearts=6, Forge hearts=8). With 2 seconds Neo logged 2 4 20 30 hearts=100. Forge kept the old values even after 15 seconds, so a short delay is ruled out as the cause. The NightConfig 3.6.4 file watcher ignores batched events. Forge now also checks the common file's modification time every 10 cycles (`CommonConfigReload`).
- Structure test with an open world, seed 42, lab 640 -> 320 and bunker 960 -> 480 blocks, compared with the game's positions from x=-100 to 100, z=-x. Forge before: [GRID] 40 60 matched=0. After, both editions logged [GRID] 20 30 matched=201. The terrain and the counter were not inspected visually.

### 2026-12-14 — Committed
The author approved keeping and committing the change above (decision 2026-12-14). Next: the config screen (PROMPT-INTERFACE.md), stage A on NeoForge (Mods menu entry, screen frame, rarity simulator), then stage B (lives, hearts, HUD), then stage C (Forge 1.20.1). Text of the screen: English only (`en_us.json`), decision 2026-12-14.

## 2026-12-14 — Config screen, stage A (NeoForge): Mods menu entry, panel frame, rarity simulator

Decisions (author, 2026-12-14): English only (rule 6 kept; the prompt's pt_br was declined); stages A (frame + Structures) -> B (Lives, Hearts, Interface) -> C (Forge 1.20.1);
square map on the left + control column on the right (stacked on narrow screens) after the first screenshots showed a wide, flat map (29,768 x 8,192 blocks at 1920x1080).

Tests (all on 2026-12-14):
- `./gradlew --offline build runGameTestServer`: BUILD SUCCESSFUL, 41 unit tests 0 failures, "All 45 required tests passed".
- `RaritySimulatorGameTests` (level seed 0): simulator = game (`isStructureChunk` with the real structure sets) for 640/960, 128/128, 500/500, 128/960, 500/960,
  16000/16000, 640/128, 16000/960. Labs dropped by a bunker OUTSIDE the window were found and matched: 31 (128/128), 2 (128/960), 1 (640/128).
  Worst case (112k x 65k blocks, 128/128): 56 ms on the worker thread.
- Finding (not changed, the game behaves the same): with lab and bunker both at 128 blocks NO lab can generate (0 labs, 3,867 dropped): with an 8-chunk square and a
  3-chunk separation both spots fall within 0..4 chunks of the region corner, so every lab is within 4 chunks of the bunker of its region.
- `./gradlew runSmokeConfigClient` twice (window 854x480, own folder run/smoke-config): screen opened through ModListScreen + the Config button; 640/960 loaded;
  2000/3000 typed -> preview changed (labs 158 -> 16 in the 8,192 view) with the config untouched; back to 640/960 -> identical markers (true); slider clicked at 25%
  -> 400 and the field followed; layers hidden/shown; 16000/16000 and 128/128 at the 65,536 view (128/128: 262,144 bunkers grouped; the worker computed it in 45.8 ms; the delay the player sees on screen was not measured, the script waits 8 ticks before checking);
  '12' and '' -> red, Apply off, preview kept; Esc -> "Discard changes?" -> Keep editing kept the empty field; Restore defaults -> 640/960; Cancel -> Discard -> file
  still 640/960; Apply 500/500 -> file 500/500; sizes 854x480 (auto and scale 1), 1280x720 scale 2, 1920x1080 scale 1, 2 and 4 (map 154 to 1014 px, always 8,192 x 8,192 blocks,
  same counts). Second run after a restart: the screen opened with 500/500; defaults applied back. Screenshots: run/smoke-config/screenshots/config_*.png.
- Terrain drawing (render thread, measured by the script): first version up to 113.7 ms (map 1014 px, 1920x1080 at GUI scale 1) and 130.9 ms after a zoom click,
  a visible hitch. Fix: the terrain texture is at most 320 x 320 texels, drawn enlarged. After the fix: 14.0 ms at 1014 px, 15.2 ms after a zoom click, 3.5-14.1 ms elsewhere.
  `same distribution as at the start: true` again after the change.
- `./gradlew runSmokeServer` (dedicated server, run/smoke-server): "Done (3.453s)", no error from the mod (the client entry point is not loaded).

Not tested / pending: the slider was clicked, not dragged; keyboard-only navigation and tooltips by keyboard were not exercised by the script; the screen was not opened from inside a world (see the correction of 2026-12-15); Forge 1.20.1 not started (stage C). Lives, Hearts and Interface categories: stage B.

## 2026-12-15 — Investigation: keep the lab instead of dropping it near a bunker

Request (author, 2026-12-14): stop a lab from being lost just because a bunker spot is within 4 chunks, without hurting either structure. The red warning on the
Structures page was dropped at the author's request (never committed).
- Confirmed in the code: since decision C (2026-12-04) the bunker always wins; the LAB spot is dropped (`exclusion_zone` in `abandoned_lab.json`).
- Why the zone is needed (read in `JigsawPlacement.addPieces` / `JigsawStructure.findGenerationPoint`, 1.21.1): the single piece is placed at the start chunk's
  corner and rotated around that corner, so the lab (42x36) can reach up to 41 blocks on either side of it; the bunker (20x26) plus its pad margin 2 and blend 12 reaches
  about 39. 4 chunks = 64 blocks of corner gap is ~80 blocks between the far edges in the worst case: the zone is about the minimum that avoids overlap. Rejected: simply
  shrinking the zone.
- Hypothesis tested: move a lab spot that is near a bunker to the nearest free chunk of its OWN region, inside the normal offsets (0 .. spacing-separation-1, so the minimum
  gap between labs still holds), searching rings 1..16 around the original spot. Done in `getPotentialStructureChunk`, so `/locate` would stay consistent.
- Experiment: GameTest `LabRelocationGameTests.measureLabRelocation` (measurement only, not used by the mod), `./gradlew --offline runGameTestServer`, 3 seeds.
  Result (lab/bunker: lab spots lost now -> with relocation, mean/max shift):
  640/960 2.1% -> 0.00%, 35/112 blocks; 500/960 2.2% -> 0.00%; 500/500 19.1% -> 0.00%, 37/144; 256/256 47.7% -> 0.00%; 960/640 5.0% -> 0.00%; 16000/960 2.5% -> 0.00%;
  640/128 92.4% -> 0.33%, 79/351; 128/960 2.2% -> 0.63%; 128/128 100% -> 100% (impossible inside the allowed offsets: both spots always fall within 0..4 chunks of the
  region corner). Every relocated lab is at least 5 chunks from every bunker spot; the minimum gap between labs stayed >= the separation in every case.
  Cost: 34 ns per call plain, 140 ns with relocation (200,000 calls). Bunkers are not touched (their positions and rarity stay exactly the same).
- Decision (author, 2026-12-15): implement it; accept that lab 128 + bunker 128 generates no lab.
- Implemented (2026-12-15): `worldgen/LabRelocation` (shared by `ConfigurableSpreadPlacement` and `RaritySimulator`); the search only visits cells inside the
  region and checks them against the region's nearby bunker spots computed once (first version: worst preview case 128/128 at the 65,536 view took 4,199 ms on the
  worker thread; after limiting the search to the region 1,486 ms; after computing the bunker spots once 366 ms; results identical in all three). Cost per call in the
  game: 35 ns plain, 155 ns with relocation. `exclusion_zone` kept as a safety net.
- Tests (2026-12-15): `./gradlew --offline build runGameTestServer`: BUILD SUCCESSFUL, 41 unit tests, "All 46 required tests passed".
  `RaritySimulatorGameTests` still equal to the game for the 8 pairs (640/960 now 155 labs, 0 dropped; 128/128 still 0 labs). `SpreadGameTests`: 6400 bunker spots
  never blocked, 6400 lab spots all accepted by the game, 140 moved; with the defaults the lab equals the old 40/16 vanilla spot in 4386 positions except 148 moved ones,
  which equal the relocation. `LabRelocationGameTests` now fails if a lab ends within 4 chunks of a bunker or two labs come closer than the separation.
- Real client (`./gradlew runSmokeRelocationClient`, seed 20261215, defaults 640/960): 76 moved lab spots in 60 x 60 lab regions; the 8 nearest to 0,0 were generated:
  lab and bunker both present in 4 (bamboo jungle, flower forest, jungle, savanna), 0 overlaps (gap between the whole structure boxes, bunker terrain pad included:
  24, 65, 65 and 30 blocks), the nearest-structure search (/locate) from the old spot returned the moved lab in all 5 cases where the lab generated. Not generated:
  cases 1 and 5 (lab and bunker in deep ocean), case 4 (lab in a river; bunker present), case 6 (bunker missing in savanna; a river 12-24 blocks from its corner,
  where the centre of the rotated building can fall: hypothesis biome check, not proven; the bunker is never affected by the lab). Screenshots run/smoke/screenshots/relocate_pair*.png
  (the first run's pictures were covered by the pause menu: pauseOnLostFocus is now off in the script).
- CORRECTION (2026-12-15): the stage A notes say NeoForge has no Mods button in the pause menu. Wrong: the relocation script's first screenshot shows a "Mods" button
  in the Game Menu. Opening the config screen from inside a world was tested in stage B (see the stage B entry of 2026-12-15).
- Not done: the Forge 1.20.1 edition still drops labs (stage C). Existing worlds: hypothesis, not tested: labs already generated stay; labs that were dropped before can
  now appear in chunks not generated yet.


## 2026-12-15 — Config screen, stage B (NeoForge): Lives, Hearts and Interface pages

- Refactor: `ConfigScreen` now holds four `ConfigPage`s (`StructuresPage`, `LivesPage`, `HeartsPage`, `InterfacePage`); every value is a `ValueControl`
  (slider + field + detail line). Done in two steps: first Structures + Lives only, and the stage A smoke script (unchanged) gave the same results as before
  (same counts, same distribution on return, Esc/Cancel/Apply/restart) — then Hearts and Interface were added.
- Wording and design beyond the one-line spec of each page were chosen by Claude and are easy to change: the item icons (filled map, totem, Heart,
  painting), the faded hearts, the amber warning with two fix buttons, the 20-chest row, the quadratic heart slider, "In the file" / "Apply will save", the copy of
  the screen with sky, ground, hotbar and crosshair, positions in percent with one decimal, the amber/red dot on a category with edits.
- Texts that still described a dropped lab after the relocation were updated ("dropped" now means no free chunk away from a bunker); the counts line was
  shortened to "(N dropped)" because the longer text was cut at 1280x720.
- Bugs found on screen and fixed: faded hearts were drawn solid (blend off; `RenderSystem.enableBlend`); the Interface copy pushed the vertical control out of
  view (now leaves room for both controls); the Hearts detail line said "0.054" for a file holding 0.0537 (Apply on another page overwrote the remembered file
  value; now only a written value changes it).
- Tests (2026-12-15): `./gradlew --offline build runGameTestServer`: BUILD SUCCESSFUL, 45 unit tests 0 failures (4 new in `ConfigValuesTest`),
  "All 46 required tests passed". `runSmokeServer`: "Done (1.034s)" (the server process stayed after the Gradle timeout and was killed by hand).
  `runSmokeConfigClient` twice (run/smoke-config):
  - phase 1 starts from a hand-edited file (startingLives=7, maxLives=5, heartChestChance=0.0537); Apply of 500/500 on Structures left `startingLives=7` and
    `heartChestChance=0.0537` untouched in the file;
  - Lives: start 7 > max 5 shows the amber text, effective 5 and both buttons; "Start = 5" fixes it; 8/15 = 8 bright + 7 faded hearts; "0" = invalid, Apply off,
    Esc asks "Discard changes?";
  - Hearts: file 0.0537 shown as 5.4 ("In the file: 0.0537", about 1 in 19); 5 = "1 in every 20"; 0 = never; 100 = every chest; 101 = invalid; "33,3" with a
    comma = valid, about 1 in 3; slider clicked in the middle = 25;
  - Interface: the file held hudX=0.48372, hudY=0.1 (a raw fraction as the J-key screen stores it), shown as 48.4 / 10; after changing ONLY the vertical
    value to 20 and Apply, the file must keep hudX=0.48372 (fixed after the advisor's review: before, Apply rewrote both keys rounded); a drag in the copy gave 68.2 / 98.2; typed 50 / 100 = bottom middle, on the hotbar;
  - Apply of all pages wrote startingLives=3, maxLives=15, heartChestChance=0.333, 500/500 and hudX=0.5, hudY=1.0; phase 2 (after a restart) loaded all of them,
    Restore defaults on every page + Apply wrote 5/5, 0.05, 640/960, 0/0;
  - in a new survival world: pause menu has a "Mods" button, the config screen opened from it; Apply of maxLives 3 cut the player from 5 to 3 lives on the server
    and on the HUD within 3 seconds. Screenshots: run/smoke-config/screenshots/config_19..29 and config_p2_01..04.
- Not tested: the new pages on a client connected to a dedicated server; keyboard-only navigation of the new pages; the Forge 1.20.1 edition (stage C).
- Decision (author, 2026-12-15): approved all the design choices above; option (b): confirm before lowering the maximum lives while a world is open.
- Implemented (2026-12-15): `ConfigScreen.requestApply` shows "Lower the maximum lives?" ("Lower to N" / "Keep editing") when the Lives page lowers `maxLives` and
  this computer runs the world (`getSingleplayerServer() != null`). Smoke phase 2 in a new world: Apply of max 3 -> ConfirmScreen (screenshot config_p2_03b);
  Keep editing -> still unsaved, file max 5, player still 5 lives; Apply again + "Lower to 3" -> saved, player 3 lives on the server and on the HUD.
  Not tested: a client on a dedicated server (by design it is not asked).


## 2026-12-15 — Config screen: presets on the Structures page

- Request (author): on Structures, choose between ready-made presets or manual adjustment; presets above the manual controls. Values given: Rare (default) lab 640 /
  bunker 960, Common 320 / 480, Very rare 1280 / 1920.
- Decisions (author, asked 2026-12-15): (1) the manual controls stay always editable (a preset click only fills them; touching one switches the choice to Manual);
  (2) button order Common, Rare (default), Very rare, Manual; no new config key, the choice is worked out from the values (640/960 = Rare, 320/480 = Common,
  1280/1920 = Very rare, any other pair = Manual) and Restore defaults = Rare. Chosen by Claude, easy to change: the red tint + frame on the chosen button, the
  2x2 grid when four buttons do not fit one row, the sentence under the row, the headings "Presets" / "Manual adjustment", the tooltips.
- Code: `worldgen/RarityPreset` (pure enum + `match`), `StructuresPage` (buttons, `choose`/`chooseManual`, `changed` override, layout), 11 new keys in `en_us.json`,
  `RarityPresetTest` (6 tests: the chosen numbers, `isDefault` only for Rare, every value allowed / multiple of 16 / unchanged by `SpacingScale.fromSlider(toSlider(v))` /
  already whole chunks, ordering, `match`).
- Tests (2026-12-15): `./gradlew --offline test runGameTestServer`: BUILD SUCCESSFUL, 51 unit tests 0 failures, "All 46 required tests passed".
  `runSmokeConfigClient` twice (run/smoke-config, new steps 39-51 of phase 1 + a check in phase 2): the page opens as Manual with 500/500; Common -> 320/480, Very rare ->
  1280/1920, Rare -> 640/960 (each with the preview updated and "Unsaved changes"); lab typed 700 -> Manual; typed 640 again -> Rare; Manual clicked with 640/960 -> Manual,
  values kept, and still Manual after a resize to 854x480; Common + Apply -> file has `labSpacingBlocks=320`, `bunkerSpacingBlocks=480` and the other keys untouched;
  phase 2 after a restart: file 500/500 -> Manual, Restore defaults -> Rare. Screenshots config_30..38 (1280x720 scale 2: 2x2 grid, red frame on the chosen one; 854x480:
  the second row of buttons is below the fold, the column scrolls). Both smoke clients ended by themselves; no leftover process.
- Not tested: a client connected to a dedicated server; keyboard-only navigation of the preset buttons; the Forge 1.20.1 edition (stage C now also includes this feature).
- Author feedback after testing (2026-12-15, "semi-approved"): the "Manual" button is not needed (the controls are always editable) and the sentence under the buttons is
  redundant (the sliders already show the values). Both removed: three buttons, highlight only while the values match a preset, no highlight for custom values; keys
  `preset.manual`, `preset.manual.tooltip`, `preset.detail`, `preset.custom` deleted. Three buttons fit one row at 1280x720 scale 2 (widths 50/86/68 in a 214 px column);
  the two-row fallback (2 + 1 full-width) is in the code but was not seen on screen (at 854x480 they also fit one row). Now the bunker slider is fully visible at 1280x720.
  Retested 2026-12-15: `test runGameTestServer` (51 unit tests, 46 game tests pass), `runSmokeConfigClient` twice (steps 39-50: no preset at 500/500, clicks, typed 700 = none,
  typed 640 = Rare, 854x480 resize keeps Rare, scroll to the end, Common + Apply = 320/480 in the file; phase 2: 500/500 = none, Restore defaults = Rare).
  Screenshots config_30..38. The earlier "Manual" wording and the 2x2 grid in the entry above are superseded by this one.

## 2026-12-15 — Config screen: technical notes removed

- Request (author): the long, too technical explanation texts break the immersion and hand the player information they already know or do not need. Remove them on
  Lives, Hearts and Interface; on Structures keep only a brief explanation of how the spacing between labs and bunkers works.
- Done: the `notes` paragraph at the bottom of the Lives, Hearts and Interface pages is gone (keys `lives.notes`, `hearts.notes`, `hud.notes` deleted, layout height
  recalculated). On Structures the long note (demo seed, biomes, lab relocation, only new chunks, server decides) is replaced by one sentence (wording by Claude, easy to
  change): "The world is cut into squares of this size, and each square holds at most one structure. The bigger the square, the rarer the structure." The unused
  `LootEvents.eligibleChestCount()` (it only fed the Hearts note) was deleted.
- Second round (author answered a multiple-choice list, 2026-12-15; all of Claude's recommendations were accepted): also removed on Structures the "Effective 496 blocks
  (31 chunks), min. gap 192" line under each slider, "(0 dropped)" in the counts and the "Dropped lab spot" legend entry, and the long slider/field tooltips (now "Drag towards
  Rare to spread the structures out." and "Type a number of blocks from 128 to 16000."); on Lives the sentence "A new player starts with N lives. Hearts give lives back up to M.";
  on Hearts the "In the file: 0.0537" / "Apply will save 0.05" line and the line "N eligible chests hold X Hearts on average:" (it also had the "1 Hearts" grammar slip).
  The Structures sentence was shortened to "Each square of this size holds at most one structure. Bigger squares, rarer structures." so it no longer needs a scroll at 1280x720.
  Keys deleted: `effective`, `effective.short`, `legend.dropped`, `lives.summary`, `hearts.in_file`, `hearts.will_save`, `hearts.preview`; `info.counts` lost its dropped argument.
  Kept (the author chose to keep them): the short detail lines "Only for players who join for the first time" and "Hearts give lives up to this number", the Lives legend,
  the Hearts sentence and its legend, the amber warning, the "Lower the maximum lives?" question, the map hover texts. The red error still uses the line under each control.
  Consequence to know: the dropped lab spots still show on the map as a red outline, but nothing on screen explains them except the hover text.
- Tests (2026-12-15, after the second round): `./gradlew --offline test runGameTestServer build`: BUILD SUCCESSFUL, 51 unit tests, 46 game tests pass; `runSmokeConfigClient` twice:
  PHASE 1 DONE and PHASE 2 DONE (only the known Narrator/flite message in the logs). Screenshots checked: Structures at 1280x720 (everything fits, sentence fully visible, no scroll)
  and 854x480 scrolled to the end, Lives (also the amber warning and the red error), Hearts, Interface. Jar 205,945 bytes. Not tested: Forge 1.20.1 edition (its stage C will inherit this).

## 2026-12-15 — Config screen: size and opacity of the lives counter

- Request (author): add the option to adjust the opacity and the zoom of the lives counter on the config screen.
- Decisions (author, asked 2026-12-15): size 50% to 300% in steps of 25, default 100%; opacity 0% to 100% (the author chose to allow 0%, against Claude's recommendation of
  20%; consequence: the counter can be made invisible, so the J screen always draws it solid with a frame and the config preview keeps a faint frame under 25%);
  the J-key screen gets no new controls (it uses the saved size, drawn solid); labels "Size" (Small -> Large) and "Opacity" (Faint -> Solid), no detail line.
  Chosen by Claude, easy to change: the steps of 5% for opacity and its field taking any whole number (the Size field takes only steps of 25, like its slider: advisor's review, since the author chose steps of 25);
  the two new controls sit two by two next to the position controls (otherwise the preview shrinks to 80 px at 1280x720); the faint frame under 25%.
- Code: `HudConfig` (`hudScale` 0.5-3.0, `hudOpacity` 0-1, `setScale`/`setOpacity` in memory, saved by `saveFile()`), `HudLayout` (scaled `elementWidth`/`elementHeight`, rounded up),
  `LivesHud.drawCounter` (one function for the HUD, the J screen and the preview; skips drawing below alpha 4: Font draws such a colour solid), `HudPositionScreen` (saved size,
  solid), `InterfacePage` (two `ValueControl`s, two-column layout, `apply` writes only edited keys), 12 new keys in `en_us.json`, 4 new `HudLayoutTest` tests (55 in total).
- Tests (2026-12-15): `./gradlew --offline test runGameTestServer build`: 55 unit tests, 46 game tests pass. `runSmokeConfigClient` twice: a client toml WITHOUT the new keys loaded with no
  error and got `hudScale=1.0 hudOpacity=1.0`; Apply with only the vertical position changed left `hudScale`/`hudOpacity` untouched; typed 200 / 50 + Apply wrote `hudScale=2.0`,
  `hudOpacity=0.5` with `hudX`/`hudY` kept; after a restart the page showed 200 / 50; opacity 0 and size 50 accepted; size 30 and opacity 150 red with Apply off; size 130 red (not a step of 25) and opacity 37 accepted; Restore defaults + Apply
  wrote 1.0 / 1.0; in a world the HUD at 200% / 50% was translucent (screenshot config_p2_04). 854x480: the page scrolls to the last control without cutting it (config_39, config_40).
  `runSmokeHudClient`: at 300% / 60% the counter at "Top right" sits at x=247 with width 174 (= 427 - 6, inside the margin), solid on the J screen with a snug frame, translucent on the real HUD.
  The J key at 100% still opens the screen, drags (clickedCounter=true) and the 8 presets still land on the edges (375/191/6 and 216/111/6).
- Fixed after the advisor's review: on the last life the pulsing text alpha could fall under 4 and hide the whole counter with it; now only the text is skipped (the heart is a sprite and has
  no such rule). The rule itself was checked in the bytecode of `net.minecraft.client.gui.Font.adjustColor` (`(colour & 0xFC000000) == 0` -> `| 0xFF000000`).
- Found while testing: `runSmokeHudClient` pressed J and got the pause menu, because the window had no focus and the game pauses on focus loss; the test now sets
  `pauseOnLostFocus = false` like the config smoke does (a test fix, not a mod change).
- Not tested: a client on a dedicated server; keyboard-only use of the new controls; the Forge 1.20.1 edition (stage C now also includes `hudScale`/`hudOpacity`); non-integer GUI scales together
  with 125% / 175% sizes on a real monitor (only the screenshots above were looked at: the pixel art is nearest-neighbour scaled and looked even at 200% and 300%).
- Pixel art at the in-between sizes (looked at 2026-12-15, `runSmokeHudClient`, 2560x1440, GUI scale 6, shots `hud_06b_size_75`, `hud_06c_size_125`, `hud_06d_size_175` in `run/smoke/screenshots`):
  100%, 200% and 300% are clean (every texel the same width). 75%, 125% and 175% are visibly uneven: some pixels of the heart and of the "x5" are wider than their neighbours and at 75% the "x5"
  looks smudged. This is the nearest-neighbour scaling of a texel that is a fraction of a screen pixel (it gets worse on a lower GUI scale, where a GUI pixel is fewer screen pixels; only GUI scale 6 was
  seen). The author chose steps of 25 knowing this risk; open choice for later: keep 25, or only 100 / 200 / 300 (clean) or steps of 50.

## 2026-12-15 — Config screen: mouse wheel over the counter changes its size

- Request (author, after approving size and opacity): on the Interface page, adjust the zoom with the mouse wheel over the lives counter.
- Done: `InterfacePage.mouseScrolled`: over the counter's box in the copy of the screen, one notch = one step of 25% (up = bigger), clamped to 50-300; from a value between two steps (a
  hand-edited file) it goes to the next step; anywhere else the wheel scrolls the page as before. Chosen by Claude, easy to change: one notch = one step; the counter grows from its top-left
  corner (the position fractions stay, so it can move under the mouse); no on-screen hint (the author prefers little text), the Size slider's tooltip says "Drag to resize the counter, or
  scroll the mouse wheel over it." Only the config screen; the J screen has no wheel zoom.
- Tests (2026-12-15): `./gradlew --offline test runGameTestServer build`: 55 unit tests, 46 game tests pass, jar 209,002 bytes. `runSmokeConfigClient` twice (steps 57-59): wheel up over the counter
  200 -> 225 (handled), three wheel downs -> 150, four more -> 50 (the minimum), fourteen ups -> 300 (the maximum), a wheel over the sky of the copy -> not handled, size unchanged; typed back to
  200 -> no unsaved changes; phase 2 unchanged (PHASE 1 DONE, PHASE 2 DONE). Screenshot config_45 (225% on the page). Not re-run: `runSmokeHudClient` (the drawing code did not change in this step).
  Not tested: a real physical wheel (the smoke calls `mouseScrolled` with +1 / -1 as the game does), a touchpad's fine scroll values (any positive/negative value counts as one step), the Forge 1.20.1 edition.

## 2026-12-15 — Cleanup stage (branch `cleanup/2026-12`), commit 1: dead code

- Source: `PROMPT-CLEANUP.md` (audit then cleanup, zero behaviour change). The audit is in `CLEANUP-REPORT.md` (Phase 1, read-only). Gate A answers (author, 2026-12-15):
  dead code: 4 unused items + 2 unused lang keys + test-only unscaled `HudLayout` overloads (not the unused imports of tests/smokes); duplication: config clamps/parsers and
  config-screen constants (not the smoke helpers, not the worldgen merge); optimization: measure only the lab processors; readability: stale Javadoc and imports/FQNs; comments:
  all of `src/main`, `src/test`, `src/gametest`, `build.gradle` and the `.toml` comment; verification: bytecode identity for comment/import commits, golden snapshot only for executable
  changes in the 8 protected worldgen classes (none selected, so `RaritySimulator.Result` fields stay).
- Baselines taken on `5f1fc4c` before the first edit, kept in `~/backups/cleanup-2026-12/` (outside `run/`): `javap-before.txt` (hash of `javap -c -p -constants` for 118 classes of
  main/test/gametest, script `javap-hash.sh`) and the config screenshots of 3 runs of `runSmokeConfigClient`. Noise measured: run 1 vs run 2 identical except the 5 in-world `p2_*`
  shots; run 3 differs from run 2 only in the header LED (8x8 px at GUI scale 2, bigger at scale 4) and, in `config_10_esc_confirm`, by 3-4 colour levels over the whole screen (fade
  of the darkening). "Identical" below means identical outside those.
- Removed (all with 0 uses anywhere, checked by grep): `HudLayout.MIN_SCALE`, `LivesPage.raiseMaxButton()`, `LineWrapper.wrap(String, int)`, a dead store in `LivesPage.render`
  (`py += ...`), the lang keys `config.legend.lab` and `config.legend.bunker` (never shown), and the unscaled overloads `HudLayout.elementHeight()` / `elementWidth(int)` (only
  `HudLayoutTest` used them; its 4 lines now use the scaled overloads at 1.0, and the assertion `elementHeight() == elementHeight(1.0)` became `46 == EW` / `18 == EH`).
- Tests (2026-12-15): `./gradlew --offline test runGameTestServer build`: 55 unit tests, 46 game tests pass, jar **208,843 bytes** (was 209,002). Bytecode: exactly 4 classes changed
  (`LivesPage`, `HudLayout`, `LineWrapper`, `HudLayoutTest`), the other 114 are identical.
  `runSmokeConfigClient` twice (PHASE 1/2 DONE): 46 of 46 non-in-world screenshots identical to the baseline outside the noise above (looked at `config_19_lives_incompatible`: normal).
  `runSmokeHudClient`: DONE, sizes 75/125/175% and the presets as before. `runSmokeClient`: all 5 deaths and the lock result as before (lives 4,3,2,1,0, SPECTATOR locked); the
  screenshot `d5_after_respawn` shows "NO LIVES LEFT" and "Game over for you.".
- Known and not caused by this commit: after `DONE` the `runSmokeClient` window hung on exit (black window; already in the notes of 2026-12-12: 2 of 3 runs) and was killed by pid; this
  time there was also a gap of about 5 minutes between death 2 and death 3 in the log (13:20:37 -> 13:25:40), cause not investigated.
- Not run yet (area untouched by this commit; all of them run before the final report of the stage): `runSmokeItemClient`, `runSmokeStructureClient`, `runSmokeWorldgenClient`,
  `runSmokeBiomeLotClient`, `runSmokeBunkerClient`, `runSmokeRelocationClient`, `runSmokeServer`.
- Pending: commit 2 (duplication), 3 (readability), 4 (comment translation), then the lab-processor measurement; stage-C memory to refresh at the end.

## 2026-12-15 — Cleanup stage, commit 2: duplication (branch `cleanup/2026-12`)

- Merged (Gate A: config clamps/parsers and config-screen constants; not the smoke helpers, not the worldgen merges U9):
  - `LivesConfig` and `HudConfig`: one private `clamp` / `clamp01` instead of 13 copies of `Math.max(lo, Math.min(hi, v))`; `setSpacingInMemory` calls `setLabSpacing` +
    `setBunkerSpacing`; `HudConfig.save(x, y)` is `set(x, y)` + `saveFile()`. The `heartChestChance` clamp stays as it was (a double 0..1, one copy).
  - `SpacingScale.parse` delegates to `ConfigValues.parseInt`; `SpacingScale.MIN/MAX` are `LivesConfig.MIN_SPACING/MAX_SPACING` (compile-time constants, so the class still loads
    without NeoForge in JUnit and the `defineInRange` arguments did not change).
  - Counter size limits live in `HudConfig.MIN_SCALE/MAX_SCALE` (0.5 / 3.0, used by the spec range and `setScale`); `InterfacePage` derives 50 / 300 from them and names the step
    (`SIZE_STEP = 25`) used by the slider, the field and the wheel; `HudLayout.MAX_SCALE` is gone (`HudLayoutTest` reads `HudConfig.MAX_SCALE`). Direction chosen so that no
    common class imports a client class.
  - `ConfigValues.roundPercent` and `percentToFraction` replace the two private copies of `round` / `fraction` in `HeartsPage` and `InterfacePage` (+2 unit tests).
  - `ConfigPage` owns `MAX_COL` (460), `clampScroll()` (4 copies) and the key prefix `K`; `ConfigScreen.K` and the six literal prefixes in `RarityMap` use it (constant-folded, same strings).
  - One heart sprite id: `LivesPage` uses `LivesHud.HEART_SPRITE` (now public) instead of its own copy.
- Tests (2026-12-15): `./gradlew --offline test runGameTestServer build`: **57 unit tests** (55 + 2 new), 46 game tests pass, jar **208,412 bytes** (commit 1: 208,843).
  Bytecode: 13 main classes and `HudLayoutTest` changed, all expected; none of the 8 protected worldgen classes changed, so no golden snapshot was needed.
  `runSmokeConfigClient` twice (PHASE 1 DONE, PHASE 2 DONE, no FAIL): 46 of 46 non-in-world screenshots identical to the baseline outside the header LED and the 3-4 level fade of
  `config_10` (looked at `config_44_interface_size_130_opacity_37`: red "130", "Enter 50 to 300, in steps of 25", Apply disabled). The file values survive as before
  (`hudScale=2.0 hudOpacity=0.5` read at start; defaults applied -> 1.0 / 1.0). `runSmokeHudClient`: DONE, drag and the presets as before (375/191/6 ...). No client hung this time.
- Not run yet (all run before the final report of the stage): `runSmokeClient`, `runSmokeItemClient`, `runSmokeStructureClient`, `runSmokeWorldgenClient`, `runSmokeBiomeLotClient`,
  `runSmokeBunkerClient`, `runSmokeRelocationClient`, `runSmokeServer` (this commit touched `HudConfig`/`LivesConfig`, which the dedicated server loads: `runSmokeServer` matters).
- Pending: commit 3 (Javadoc, imports, FQNs), 4 (comment translation), lab-processor measurement.

## 2026-12-15 — Cleanup stage, commit 3: readability (branch `cleanup/2026-12`)

- Gate A: stale Javadoc and imports/FQNs (declaration order and magic numbers were not selected and stay as they are).
  - Javadoc: in `ModAttachments` the comment of `LIVES` sat on `LAST_DEATH_MESSAGE` (moved, the declaration order is untouched because it is the registration order);
    `LivesConfig.setSpacing` no longer claims the config screen uses it (only GameTests do); `LivesManager` and `LootEvents` say "Heart" instead of the old Portuguese item name.
    The generated TOML text ("Beating Heart" in `heartChestChance`) was NOT changed: it is player-visible documentation (behaviour list B1 of `CLEANUP-REPORT.md`).
  - Imports: 9 main files had inline fully-qualified names (13 places) and now import them; 4 more files only had their imports put in order (ASCII order of the name, one block, like
    the files that were already right). Test sources were not touched (their 4 inline names and the unused import of `LangFilesTest` were not selected).
- Proof (this is the "comments/imports only" kind of commit, so the check of the report, section 9.1, applies): all 118 classes of main/test/gametest have the same
  `javap -c -p -constants` hash as the parent commit (only `ConfigValuesTest` differs, because its 2 new tests came after that snapshot), and the diff of the commit without comment and
  import lines is exactly the 13 name shortenings. That includes 4 of the 8 protected worldgen classes (`ConfigurableSpreadPlacement`, `LabBiomeProcessor`, `LabChestsProcessor`,
  `RaritySimulator`), so no golden snapshot was needed. The jar is 3 bytes bigger (208,415) only because of the line-number tables.
- Tests (2026-12-15): `./gradlew --offline test runGameTestServer build`: 57 unit tests, 46 game tests pass, jar 208,415 bytes. No client was run for this commit: the bytecode is
  identical, so the runs of commit 2 still describe the behaviour.
- Pending: commit 4 (comment translation), the lab-processor measurement, and ALL smoke clients (`runSmokeClient`, `Item`, `Structure`, `Worldgen`, `BiomeLot`, `Bunker`,
  `Relocation`, `Server`) before the final report.

## 2026-12-15 — Cleanup stage, commit 4: comments in English (branch `cleanup/2026-12`)

- Gate A: translate the Portuguese comments of `src/main`, `src/test`, `src/gametest`, the 8 comment lines of `build.gradle` and line 12 of `neoforge.mods.toml`; comments only.
  56 files, 314 lines, one line replaced by one line (line numbers did not move). Where a comment shared a line with code, only the comment part was replaced.
- NOT touched on purpose (they are data, not comments): `LineWrapper.VOWELS`, the Portuguese test phrase in `LineWrapperTest`, the 3 Portuguese messages in GameTests, the generated TOML
  `.comment(...)` texts of `LivesConfig`/`HudConfig` (player-visible, behaviour list B1). Where a comment used the old Portuguese item name it now says "Hearts".
- How it was done: a small lexer that knows strings and text blocks picks out the comment spans, and the script only accepts a line that the lexer reports as a comment (it
  stops otherwise). Scans for leftovers: 3 passes (Portuguese words/accents, then the reverse: every comment with no common English word, then the same without the ambiguous
  "a/no/as"); the reverse scan found 7 more that the first missed, all fixed. The remaining hits of the last scan are English (section markers, "Run: ./gradlew ...", magic strings).
- Proof: (1) for all 56 changed files the source with comments removed is identical to the parent commit, and so is the number of lines; (2) the `javap -c -p -constants` hash of all
  118 classes (main 73, test 10, gametest 35) is identical to commit 3 (no class differs, not even a test class). The protected worldgen classes are therefore unchanged in behaviour.
- Tests (2026-12-15): `./gradlew --offline test runGameTestServer build`: 57 unit tests, 46 game tests pass, jar 208,418 bytes (+3: the toml comment is 3 characters longer).
  No client was run for this commit alone because the bytecode is identical; the stage-wide client runs are listed below.

## 2026-12-15 — Cleanup stage: stage-wide verification and the lab-processor measurement (branch `cleanup/2026-12`, after commit 4)

- Real client and server runs on the final state of the branch (a1d8f86): `runSmokeClient` (lives 4,3,2,1,0; `LOCK RESULT: ... mode=SPECTATOR lives=0`), `runSmokeItemClient`, `runSmokeStructureClient`,
  `runSmokeWorldgenClient` (5 distinct natural labs), `runSmokeBiomeLotClient`, `runSmokeBunkerClient` (8 natural bunkers, each 1 chest with 1 Glorified Heart), `runSmokeRelocationClient`
  (8 cases, overlaps 0, `/locate` found the moved lab in 5) all reached their `DONE` line; `runSmokeServer` (dedicated server): mod loaded, `Done (0.996s)!`, no client-class error in the log; stopped by pid.
  Config (twice) and HUD clients were run after commit 2 (see its section). Earlier commits changed nothing in worldgen bytecode, so these were NOT compared with a pre-cleanup run of the same script.
- Known and unrelated: every client prints `Error while loading the narrator` (no `libflite.so` on this machine); `runSmokeClient` stayed on a black window after `DONE` again (3 of 4 runs now), the java process was
  killed by pid. In the biome-lot run no spot of `snowy_plains` and `cherry_grove` was found inside the 8000x8000 scan (depends on the world seed; there is no earlier record of this script's result for them to compare).
- Measurement (Gate A, "lab generation"; throw-away GameTest, deleted, never committed): the real lab placed chunk by chunk like world generation, same position, median of 20 placements after 5 warm-ups, 3 rounds:
  no processors ~11 ms per lab; + `LabBiomeProcessor` ~12 ms (+1 ms); + `LabChestsProcessor` ~27 ms (+16 ms); both ~28 ms. The chest processor redoes its search for spots in every chunk piece (by design: all pieces must agree).
  Decision: NOT optimised. A lab is generated once per about 640x640 blocks, so ~16 ms once is invisible, and caching would change executable code of two of the 8 protected worldgen classes (it would need the golden snapshot and a re-proof of identical output) for no gain a player can feel.
- Correction (2026-12-15): commit 2 added 2 unit tests (`ConfigValues.roundPercent`, `percentToFraction`) but `CLAUDE.md` still said 55 tests and the commits said "CLAUDE.md not changed". `CLAUDE.md` now says 57
  and names the two helpers in its test list (rule 7 should have made this part of commit 2). `README.md` needs nothing: no behaviour, number, item, command or option changed in the whole cleanup.

## 2026-12-15 — Lab redesign, step 1: new `.nbt` and spot list extracted from the author's test world (branch `cleanup/2026-12`)

- Decisions of the author (2026-12-15): the lab chests will no longer come from a search over every floor spot (`LabChestPicker`) but from PREDEFINED spots; each lab draws **7 to 25** of them (the earlier "2 to 3" was dropped);
  the Heart rule stays "1 or 2 Hearts in total per lab" (how they are split among up to 25 chests: to be confirmed). Ore markers: iron, gold and diamond ore with weights **100 / 50 / 25** (each level half of the last: 57.1% / 28.6% / 14.3% per marker);
  every marker is assumed to always become an ore (to be confirmed). The leftover iron blocks of the old template are to go (the author broke them).
- How: `./gradlew runPlayLabClient` (new, development only) opened a creative world with the bare lab (origin 2 58 10, rotation none); the author placed chests and diamond blocks by hand and changed doors, buttons, pressure plates and
  other blocks. The saved world (`run/play/saves/lab-chests1797356287025`, backup `~/backups/lab-chests-2026-12-15`) was read from its region files (`.mca`) with a small NBT reader/editor written for this (scratch, not in the repo).
  The 8 iron blocks that were left were removed from that world with the game closed (only those 8 cells changed; checked by reading back and against the backup).
- World found: 61 chests (all single, all empty; file y 2: 13, 5: 7, 8: 20, 9: 1, 10: 12, 11: 8; facing north 22, west 15, east 13, south 11) and 10 diamond blocks (file z=17, x 15-20, y 2-3).
  The old code only considers floors y=2 and y=8, so 28 of the 61 spots are on floors it never used.
- `lab-redesign/abandoned_lab.nbt` (NOT yet the active template; the old one stays in `src/main/resources` until the new processor exists, so the tests and the jar do not change) and `lab-redesign/spots.json` (61 chests with file position and facing, 10 ore markers).
  The new file records the same 28,238 cells as the old one (air and `cave_air` included; no block entities, like the old one), DataVersion 3955, size 42x23x36, palette 193 entries.
  Rules used for each cell: the author's changes are kept as saved (doors with their open/closed state, buttons, pressure plates, panes, walls, lanterns, concrete, copper, smooth stone, hay; 87 cells differ from the old file);
  the 61 chest cells and the 10 ore cells go back to the old block (vine, moss carpet, air, cave_air), or to air/`cave_air` where the old block was an iron block (6 cells); noise made by the game in the test world was undone:
  27 `grass_block` that became dirt under blocks, 7 `cave_air` that became `air`, 3 vines that got `up=true` and 32 NEW vines (growth; 25 of the 32 touch an old vine). If the vines were deliberate, re-extract with `--keep-new-vines`.
- Result: `iron_block` 28 -> 0, `chest` 0, `diamond_block` 0 in the new file; iron doors 34 -> 36, pressure plates 0 -> 5, buttons 0 -> 7. Door halves are consistent (every lower half has its upper half with the same facing/hinge/open).
- Tests (2026-12-15): the new file was read back and equals the rule result cell by cell; a throw-away GameTest (deleted) loaded it with the game's own `StructureTemplate.load`, placed it and compared all 28,238 cells with the expected block states: 0 mismatches.
  Not tested: the new template in a real client (nobody looked at it), a natural world, and the processor itself (does not exist yet).
- Pending: the new processor (draw 7-25 of the 61, Hearts split, ore weights), replacing the active template, the GameTests that assume the old rules (`LabChestGameTests`, `StructureGameTests`: the old iron-block/`chest` assumptions), CLAUDE.md/README for the new behaviour.
- Author's note (2026-12-15): the loot of the chests that do not hold a Heart will be widened with more vanilla items in general (not only seeds and food). Which items and how many per chest: to be decided with the author before the loot table is changed.
- Dev tool (2026-12-15): `./gradlew runPlayLabClient -PlabNbt=<file>` places the template read from that file (flags 18, like real generation) instead of the mod's own, to look at a candidate `.nbt` without replacing the active one.
  Used on `lab-redesign/abandoned_lab.nbt` (world `run/play/saves/lab-chests1797359797188`, origin 192 56 -113): the game loaded it and placed it without errors.

## 2026-12-15 — Lab redesign, step 2: decisions for loot, Hearts and ore (no code yet)

- The author approved the new template after looking at it in the client (`lab-redesign/abandoned_lab.nbt`).
- Loot of the chests without a Heart: an own list with a laboratory theme (vanilla items chosen by theme with weights, approved by the author before it is written), 2 to 4 stacks per chest as today.
  No references to vanilla loot tables. Nothing the author did not approve (no enchanted golden apple, no armour, no enchantments).
- Hearts: the generator picks 1 or 2 of the drawn chests (50/50, as today) to hold 1 Heart each, besides the normal loot; the other chests only have the wide loot. The total stays 1 or 2 per lab.
- Ore: every one of the 10 markers always becomes an ore (iron 100, gold 50, diamond 25).
- Draft of the list was shown to the author for approval (see the conversation; the final list is written here once approved).

## 2026-12-15 — Lab redesign, step 3: the wide loot is written (branch `cleanup/2026-12`)

- Data: `loot_table/chests/abandoned_lab.json` is now the table of a chest WITHOUT a Heart: 2-4 stacks by weight (total 206) from the approved list (old seeds/food 65, alchemy 40, potions 12, paper and books 26, tools 36, metals and gems 21, rare 6)
  plus a second pool, a separate roll with `minecraft:random_chance` 0.005 (0.5% per chest) for 1 enchanted golden apple, the rarest item (the author asked for it as the rarest, 2026-12-15; a weight could not do it because the lightest weight is 1 of 206, about 1.5% per chest over its ~3 stacks).
  New `loot_table/chests/abandoned_lab_heart.json`: 1 Heart + one roll of the wide table (by reference, so the list lives in one place; the rare apple can therefore also come out of a Heart chest).
  `worldgen/processor_list/abandoned_lab_chests.json` now points the current processor to `abandoned_lab_heart`, so until the processor is rewritten a lab still has 1 or 2 chests with 1 Heart each, now with the wide loot. The bunker's table is unchanged.
- Tests (2026-12-15): `LabChestGameTests`: the old "1 Heart and only food or seeds" test now checks the Heart table (1 Heart + 2-4 other stacks from the approved list, at most 1 rare apple); new `labLootHasNoHeartAndOnlyApprovedItems`
  (6000 rolls: no Heart, 2-4 stacks, only approved items, every one of the 47 items and all 5 potions come up, apples between 10 and 60 in 6000 chests: measured 31/32, expected 30). `./gradlew --offline test runGameTestServer build`: 57 unit tests, **47** game tests pass
  (46 - 1 + 2), jar 209,336 bytes.
- Real client (`runSmokeWorldgenClient`, DONE, no loot error in the log): natural labs with 1-2 chests, every chest `hearts=1` and 2-17 other items (counts of items, not stacks); the contents were read from the block entities, nobody opened the chest screen.
  Not looked at: the item names inside a chest in the GUI, potion tooltips, the lab in other biomes.
- Docs: `CLAUDE.md` (loot spec, 47 server tests) and `README.md` (one sentence) updated.

## 2026-12-15 — Lab redesign, step 4: predefined chest spots and ores (branch `cleanup/2026-12`)

- What: the lab no longer searches for chest spots. New processor `donotwasteyourlives:lab_spots` (`worldgen/LabSpotsProcessor`, pure draw in `worldgen/LabSpotPicker`) replaces `lab_chests` in the list `abandoned_lab_chests`
  (the bunker keeps `lab_chests`/`LabChestPicker`; their bytecode hashes, `BunkerGameTests` and `underground_bunker_chests.json` are unchanged, checked with javap). The 61 chest spots, the 10 ore markers and the ore weights are data in the processor's JSON
  (generated from the author's world, then `lab-redesign/spots.json` was deleted). The new template (`structure/abandoned_lab.nbt`, extracted from the author's world in step 1) is now the active one.
- Rules (author decisions, 2026-12-15): 7 to 25 chests per lab on different spots; 1 or 2 of them (50/50) hold the Heart; every marker becomes an ore, iron 100 / gold 50 / diamond 25. Correction (2026-12-15, the author): the markers become BLOCKS of iron, gold and diamond (`iron_block`, `gold_block`, `diamond_block`), not stone ores; my first reading (plain `iron_ore` etc.) was wrong, seen by the author in the real lab. Tests and docs now say blocks.
- Tests: `LabSpotPickerTest` (JUnit, 4 new: counts 7..25 all occur, spots distinct, hearts 1-2, split ~50/50, weights). `LabChestGameTests` rewritten: `labSpotDataMatchesTheTemplate` (61 spots and 10 markers inside the template, none listed twice, no spot inside a solid block, none with a solid
  block above: 0 of 61 are blocked; 6 have a solid block in front, logged, not an error), `labPlacementFollowsThePlanInEveryRotation` (24 placements, 4 rotations, chunk by chunk: chests, rotated facing, loot table, Hearts, ore blocks equal the plan; exactly 10 ore blocks; 372 chests, 37 Heart chests),
  `labPlansHaveTheWantedDistribution` (4000 labs: all counts 7..25, all 61 spots used, 2055 labs with 1 Heart, ore shares 56.9 / 28.6 / 14.5%). Result: 61 JUnit, 48 GameTests pass; jar 223,218 bytes.
- Real client (2026-12-15): `runSmokeWorldgenClient` DONE: 5 natural labs, e.g. 8 chests/2 Hearts, 16/1, 22/1, 7/1; (this run was with stone ores; with blocks the smoke prints `oreBlocks` instead of the leftover count). `runSmokeStructureClient` DONE: the bare template has 0 chests and 0 barrels; the containers left are 1 blast furnace, 6 brewing stands,
  1 furnace and 3 smokers (as before). I looked at the exterior picture of the new template in a taiga. Not run, on purpose (the change does not touch them): Bunker, Relocation and BiomeLot smokes (the biome palettes are covered by the GameTest). The BiomeLot and Bunker runs of the queue had already finished with DONE before I stopped it; Relocation was stopped.
- New dev option: `./gradlew runPlayLabClient -PlabReal=true` generates the real lab (`/place structure`: chests and ores) on natural terrain, to look at it in the client.
- Pictures: `worldgen_natural1_chest` (two chests side by side under a lamp) and `worldgen_natural2_chest` (one chest in a corner, an iron ore in the wall above) show real generated chests. `-PlabReal=true` was written but NOT run yet.
- Not verified: the ores seen by eye in a whole lab, the item names inside a chest in the GUI.
- Pending: the 32 vines that grew in the author's world are not in the template; Totem of Undying is not in the loot.
- After the correction to ore BLOCKS (same day): `./gradlew --offline build runGameTestServer`: 61 JUnit and 48 GameTests pass, ore shares 56.9 / 28.6 / 14.5%, jar 223,218 bytes (checked: the JSON inside the jar lists `iron_block`, `gold_block`, `diamond_block`). `runPlayLabClient -PlabReal=true` ran: the game confirmed "Generated structure ... abandoned_lab"; the author looked at it.

## 2026-12-15 — Underground bunker v2, step A (template, 36 chest spots, draw, provisional loot) — NeoForge only
Delivered by the structure-kit session in `../Pendente` (`underground_bunker.nbt` v2 + `pontos_baus_bunker.json`); integrated in rounds of questions with the author.
- Author decisions (2026-12-15): (1) the 36 chest markers stay in the file; the processor draws and turns the undrawn markers into cave air (the file is NOT edited);
  (2) **4 to 15 chests** per bunker; (3) exactly **1 Glorified Heart**, in a drawn chest on either floor; (4) the loot of the other chests will be a NEW table
  (step B, below): the lab table with a higher share of rare items and new ones (totem of undying, netherite...); (5) NeoForge 1.21.1 only for now; the Forge 1.20.1 edition is pending;
  (6) step order: A (this), B (loot table), C (relocation radius).
- Done: template copied byte for byte (sha256 `0e496e5b...`, checked in the file and inside the jar); `start_height` -9 -> -19 and `ground_layer` 9 -> 19; processor list switched from `lab_chests`
  to `lab_spots` (36 spots, 4-15 chests, 1-1 Glorified, no ores) with a new optional field `unchosen_become` (the lab's data does not use it, so the lab is unchanged); loot split into
  `chests/underground_bunker` (common: the old seeds and food, provisional) and `chests/underground_bunker_glorified` (1 Glorified Heart + the common table by reference; names chosen by me, say if you prefer others).
- Checked in the `.nbt` (python reader): 36 chests, all single chests, positions and facings equal to the JSON, no block entities, no trapped chest, ender chest, barrel or entity; adjacent markers do not form double chests.
- Tests: `./gradlew test` passes; `./gradlew runGameTestServer` **49/49** (was 48): `BunkerGameTests` now checks size 32x27x44, the 36 markers = the data (position and facing), the two loot tables, the placement in 4 rotations
  chunk by chunk (16 placements, 179 chests: exactly the plan, 1 Glorified chest each, every undrawn marker is cave air with no block entity) and the draw over 6000 positions (counts 4..15 all used, ~450-530 each; every spot used).
- Real client `runSmokeBunkerClient` (run twice; seed 20261203, 8 natural bunkers + mountain and river probes): every bunker had 4 to 15 chests (4, 5, 8, 11, 12, 15...) and exactly 1 Glorified Heart, 0 plain Hearts; the lower hall room is dry in
  every chest check. Screenshots in `run/smoke/screenshots/bunker_b*_*.png` looked at: entrance (bunker 3: trench with iron fence and mossy walls, on a levelled terraced pad), exterior, the Glorified chest of bunker 3 (file y offset 12: the upper floor, not the hall).
- Measured, NOT a regression proven or ruled out: water blocks in the box: bunkers 5, 6 and the river probe had 116, 601 and 98 (v1: 0 to 3). Diagnostic added to the test: 0 of them touch air (sealed pockets, probably underground water now that the box is 19 blocks deep);
  the rooms of the drawn chests are dry (measured); the rest of the hall and rooms is HYPOTHESIS (not checked cell by cell). Cliff at the region edge: 30 (bunker 2), 33 (7), 21 (mountain probe) blocks; v1 had up to 29 (the pad is bigger now). The bunker-7 picture shows a pit with a high wall; the river-probe picture shows lava exposed on a hillside at the left edge of the levelled area (natural lava, seen, not measured).
- Measured and NOT explained (v1 numbers in brackets): exposed roof columns 11 (bunker 1), 5 (4), 4 (5), 38 (mountain probe), 1 in the others [1 in each]; biggest 1-column jump on the approach 9 (bunker 1), 4 (5), 6 (river probe) [max 1-2].
  Hypothesis, not checked: the jumps are tree trunks (`MOTION_BLOCKING_NO_LEAVES` counts logs) and the roof columns are the vents/antenna cells. The mountain-probe picture `bunker_b100_entrance.png` shows the hall cut open under the levelled platform with cave and ravine terrain around it
  (a `/place structure` probe on existing terrain, not natural generation). `bunker_b8_entrance.png` is useless (the camera is inside tall grass).
- Checked in the `.nbt`: the block above each of the 36 markers: 33 cave air, 1 chain, 2 stone buttons (at (13,12,34) and (13,12,39)); none is a redstone conductor, so no chest is blocked from opening.
- Old worlds: HYPOTHESIS, not tested: a bunker started but not finished (edge of explored land) in a world saved before this change could finish as a v2 bunker placed 10 blocks too high (the saved origin is ground - 9, the template now expects 19). Test in new worlds.
- NOT tested: the Forge 1.20.1 edition; opening a chest in the GUI; walking the ramp, the iron doors, levers and buttons by hand; whether the chest marker at (2, 2, 17) can be reached (it sits inside the middle cage:
  iron bars N and E, a skeleton skull S, a bone block W, a chain above; the Glorified Heart can land there); time passing; multiplayer.
- Pending: step B (loot table). Agreed list: the lab table (206) with raised weights golden apple 1->4, bottle o' enchanting 1->4, emerald 1->4, gold ingot 2->5, iron ingot 5->8, golden carrot 3->4, name tag 1->2 and new entries
  diamond 4, enchanted book 4, ender pearl 3, netherite scrap 2, netherite ingot 1, totem of undying 1 (total 238), plus a separate 2% per chest roll of an enchanted golden apple. Per bunker (4-15 chests, mean 9.5): diamond / book / golden apple 37%, pearl 30%, scrap 21%,
  netherite ingot 11%, totem 11%, enchanted golden apple ~17%. Design note: a totem cancels a death and the mod then charges no life, so it acts as an extra life.
- Pending: step C (relocation). HYPOTHESIS, not measured: the rule of 4 chunks between a lab and a bunker spot was derived with a bunker reaching ~39 blocks; the v2 box is 32x44 plus pad 2 and blend 12, so it can reach about 58 blocks from the corner; lab 41 + bunker 58 is more than the 80 blocks of 5 chunks, so a lab and a bunker can overlap now.

## 2026-12-15 — Bunker v2, step C: lab/bunker exclusion zone 4 -> 6 chunks (author asked for C before B)
- Problem (confirmed by a test, not only by estimate): GameTest `exclusionZoneCoversTheRealReachOfLabAndBunker` (new, in `BunkerGameTests`) reads the two template files and the bunker's pad values:
  lab reach 41 blocks, bunker reach 57 (43 + pad margin 2 + blend 12). With the old 4 chunks the guaranteed corner gap is 80 < 98: the test FAILED ("OVERLAP POSSIBLE"). With 6 chunks the gap is 112 > 98: it passes.
  The test fails again if a template or the pad grows, so the rule cannot go stale silently. `AdaptedJigsawStructure` got two getters (`padMargin()`, `blend()`) for it.
- Changed: `RaritySimulator.EXCLUSION_CHUNKS` 4 -> 6 and `chunk_count` in `structure_set/abandoned_lab.json` 4 -> 6 (a unit test keeps them equal); the tests that had a hardcoded 4 now use the constant
  (`RaritySimulatorGameTests`, `SpreadGameTests`, `LabRelocationGameTests`, `ClientRelocationSmokeTest` - the last one crashed with a NullPointerException on the first run because of the old 4 and was fixed; two measurement loops in `SpreadGameTests` were missed at first and fixed in a follow-up: before that fix
  `[SPREAD-MEASURE]` still printed the old 2026-12-04 numbers under a "6 chunks" label); texts in `LivesConfig` comments, README, CLAUDE.md.
- Results: `./gradlew test runGameTestServer` all pass, 50/50 GameTests. Labs lost (lab/bunker blocks, 3 seeds): 640/960 0% (before relocation 4.5%), 500/960 0%, 500/500 0%, 960/640 0%, 16000/960 0%, **256/256 15.75%** (was 0%), **128/960 2.26%** (was 0.63%),
  **640/128 100%** (was 0.33%), 128/128 100% (as before). Shift at 640/960: mean 47, max 176 blocks (before 35/112). Cost 175 ns per call (before 140). The bunker is never moved or dropped.
- Real client `runSmokeRelocationClient` (seed 20261215, 8 moved lab spots): lab and bunker both generated in 5 cases, **0 overlaps**, box gaps of 56 to 97 blocks (66, 97, 97, 56, 97); `/locate` returned the moved lab in 6 cases;
  in the other 3 the lab or bunker was in an ocean and did not generate (expected). The top-down pictures are not useful (trees hide the buildings), the numbers are the evidence.
- Presets and small bunker squares (added after review, 3 seeds, labs lost after relocation): Common 320/480 **0.58%**, Rare (default) 640/960 0%, Very rare 1280/1920 0%; lab 640 with bunker 384 0%, 256 0.02%, 192 1.91%, 128 100%.
  After the follow-up fix `[SPREAD-MEASURE]` (bunkers blocked by labs, historic measure, not used by the mod) reads 640->10% ... 128->100% and `[SPREAD-MEASURE-C]` reads 4.5% at 640/960 (was 2.1%), equal to the `[RELOCATE]` "before relocation" column.
- Side effect for the author to decide: a bunker square of 128 blocks now leaves no free chunk for a lab with a 640 square (100% lost), and 256/256 loses ~16% of the labs. Options: accept (default settings are unaffected), or shrink the bunker's reach
  (e.g. a smaller `blend`), which changes the terrain around it. Not done.
- Not fixed, out of scope (HYPOTHESIS, not measured): two bunkers (or two labs) can overlap each other when their square is very small (the minimum gap is 40% of the square: at 128 it is 3 chunks = 48 blocks, below the 57-block reach); the defaults are far from that.

## 2026-12-15 — Check: is the new bunker size really the cause of the lab losses at 256/256?
Author's question after step C (256/256 lost ~16% of the labs; with the v1 bunker it was 0%). Experiment: the same `LabRelocationGameTests.measureLabRelocation` (3 seeds, `./gradlew runGameTestServer`), with the v2 bunker, changing only
`RaritySimulator.EXCLUSION_CHUNKS` (temporarily; restored with git, the committed value is 6). Labs lost after relocation (lab/bunker blocks):
| zone | 256/256 | 640/128 | 128/960 | 320/480 | 640/192 | 640/960 | 500/500 |
| 4 chunks (the v1 rule) | 0% | 0.33% | 0.63% | 0% | 0% | 0% | 0% |
| 5 chunks | 3.98% | 50.24% | 1.34% | 0% | 0% | 0% | 0% |
| 6 chunks (committed) | 15.75% | 100% | 2.26% | 0.58% | 1.91% | 0% | 0% |
- Confirmed: the loss comes from the radius, and the radius comes from the bigger bunker (reach 39 -> 57 blocks). With 4 chunks the numbers are exactly the v1 ones (256/256 0%, 640/128 0.33%).
  Why one chunk matters so much at 256/256: a lab spot can only be in a 10 x 10 chunk window of its 16 x 16 square; the forbidden area around a bunker spot is 9 x 9 (4), 11 x 11 (5) or 13 x 13 (6) chunks.
- Finding: the rule is conservative (worst case: both buildings rotated toward each other). Reach by part: lab 41, bunker box 43, + pad margin 2, + blend 12. The BUILDINGS alone (41 + 43 = 84) are kept apart by 5 chunks (corner gap 96, 12 blocks to spare); with the old 4 chunks the gap was 80, so the
  buildings themselves could touch by up to 4 blocks (so 4 really was too little). What 5 chunks does not guarantee is only the outermost 2 blocks of the 12-block terrain blend ring (57 + 41 = 98 > 96): that ring changes the terrain there only if the natural ground differs by more than ~10 blocks
  from the ground level, and only at the lab's far corner in the worst rotation. HYPOTHESIS, not tested in a real world: such a graze would be hard to see.
- Options for the author (not done): (a) keep 6 (no graze possible, more labs lost with small squares); (b) 5 chunks and accept the possible 2-block graze of the blend ring; (c) 5 chunks and `blend` 12 -> 9 in `underground_bunker.json` (then 41 + 45 + 9 = 95 < 96 and the reach test passes with 5), which makes the slope around the bunker steeper over a shorter distance.

## 2026-12-15 — Worst case "what if the zone were 4 chunks": a lab and a bunker side by side, built for real
Author's request after the 4-chunk question. New dev tool `./gradlew runSmokeOverlapClient` (`ClientOverlapSmokeTest`, in `src/gametest`, not in the JAR; independent of `EXCLUSION_CHUNKS`): finds, with the game's own `Structure.generate`, a bunker start chunk and a lab start chunk 5 chunks to its west
(exactly what a 4-chunk zone allows) whose rotations push the buildings toward each other (lab NONE, bunker CLOCKWISE_90), places both chunk by chunk (`placeInChunk`), and compares three snapshots of the first structure's box (before, after the first, after the second). Two sites, one per placement order. Seed 20261216, plains.
- Geometry confirmed in the real engine: the BUILDING boxes overlap by 5 blocks in x (the whole 32 in z); the lab's box and the bunker's terrain region overlap by 19 in x and 36 in z. The 5-block strip is the lab's outer edge: the lab's building core ends 4 blocks inside its box (`keep_max` x 37 of 41), so the strip is the lot (fence, rubble, grass) plus at most the outermost wall column.
- Lab placed first, bunker second: the lab placed 9,741 blocks; the bunker then changed 123 of them (1.3%), 56 of those into air (mostly `polished_andesite`/`smooth_stone`/`cave_air` -> air, some -> concrete).
- Bunker first, lab second: the bunker placed 24,722 blocks; the lab then changed 579 (237 inside the bunker's building box, 1%), 86 of those into air (the lab's lot filling cells the bunker's pad had cut; `grass_block` -> `cave_air`, `air` -> `smooth_stone`).
- Pictures (`run/smoke/screenshots/overlap_*.png`, looked at): in both sites the lab looks intact from outside; the bunker's levelled platform ends at the lab's fence. No building wall was visibly cut. The placement order of the real game between two structures of the same step is NOT verified (ASSUMPTION: registry order, lab before bunker), hence both orders were run.
- Limits: ONE site per order, on flat plains next to a coast. On a hillside the pad's blend could cut deeper into the lab; not tested. The first run of this tool counted water and terrain as "lab blocks" and was thrown away; the numbers above come from the three-snapshot version.
- Reading: the worst case at 4 chunks is small damage at the lab's outer edge (about 1% of the blocks in each order, lot and fence), not a building on top of a building. Its frequency (calculated, not measured in a world): 0.11% of labs at 640/960, 2.2% at 256/256 (buildings only; 11% counting the terrain pad).

## 2026-12-15 — Decision (author): exclusion zone back to 4 chunks
After seeing the worst case built for real ("the worst case is quite mild") the author chose 4 chunks over 5 (option b), 5 with `blend` 9 (c) and 6 (a). Done: `EXCLUSION_CHUNKS` 6 -> 4, `chunk_count` 6 -> 4, texts (README, `LivesConfig` comments, CLAUDE.md) back to 4 with the accepted worst case written down.
The GameTest `exclusionZoneCoversTheRealReachOfLabAndBunker` (which fails at 4 by design) was replaced by `worstCaseTouchOfLabAndBunkerStaysWithinTheAcceptedAmount`: it logs the reach numbers and fails only if the worst-case overlap grows beyond the accepted 4 blocks (boxes) / 18 (with the terrain pad).
Results (`./gradlew test runGameTestServer`, 50/50): labs lost after relocation 0% at 640/960, 500/960, 500/500, 256/256, 960/640, 16000/960, 320/480, 1280/1920, 640/192, 640/256, 640/384; 0.33% at 640/128; 0.63% at 128/960; 100% at 128/128 (the same numbers as before the v2 bunker). Shift at 640/960 mean 35, max 112. Cost 154 ns per call.
Real client run of this exact state: NOT done. `runSmokeRelocationClient` was started with 4 chunks and closed at once at the author's request ("no need to run the same test again"); its only real-client run in this session was with 6 chunks (0 overlaps, 5 pairs). The 4-chunk behaviour rests on the GameTests and on `runSmokeOverlapClient`.

## 2026-12-15 — Step B: bunker loot table (author-approved list)
- Done: `chests/underground_bunker` (common table, every chest) = the lab table with raised weights (golden apple 4, bottle o' enchanting 4, emerald 4, gold ingot 5, iron ingot 8, golden carrot 4, name tag 2) and new entries (diamond 4 (1-2), enchanted book 4
  (book + `enchant_with_levels` 20-30 `#minecraft:on_random_loot`), ender pearl 3 (1-2), netherite scrap 2, netherite ingot 1, totem of undying 1): total weight 238; separate roll of 2% per chest for an enchanted golden apple. `chests/underground_bunker_glorified` is unchanged (1 Glorified Heart + one roll of the common table).
  My picks, not asked: count 1-2 for diamond and ender pearl, 1 for the rest; enchanted book as `enchant_with_levels` 20-30 (the vanilla library way) and not `enchant_randomly`.
- Tests: `./gradlew test runGameTestServer` 51/51 (the new `bunkerLootOddsMatchTheApprovedWeights` rolls 20,000 chests / 60,117 draws and fails if any new or raised item is farther than 4.5 standard deviations from its weight; measured: diamond 985 (expected 1010), enchanted book 1061 (1010), ender pearl 773 (758),
  netherite scrap 477 (505), netherite ingot 271 (253), totem 233 (253), golden apple 997 (1010), experience bottle 983 (1010), emerald 963 (1010), gold ingot 1216 (1263), iron ingot 1967 (2021), golden carrot 1022 (1010), name tag 504 (505), enchanted golden apple 366 of 20,000 chests (expected ~400); every enchanted book had an enchantment).
  The loot tests also check: only approved items, never a Heart of any kind in the common table, 2-4 stacks, exactly 1 Glorified Heart in the Glorified table. (While editing I deleted the biome-tag test by mistake and restored it from git before running; the count went 50 -> 51 with the odds test.)
- Real client: `runSmokeBunkerClient` was started to look at the chests and stopped at the author's request ("why open the client to test loot?"; a `pkill` by the author). Not a complete run. The 28 chests it had logged before being stopped (names in `run/smoke/logs`, `chest contents`) came from real generation and contained the new items
  (2 diamond, 3 emerald, 2 enchanted book, 1 ender pearl, 1 netherite scrap, 2 golden apple, 2 bottle o' enchanting, 4 Glorified Hearts in 4 bunkers). No totem or netherite ingot appeared in those 28 chests (expected: about 11% of bunkers).
  The test's chest log now prints the item names (`ClientBunkerSmokeTest`).
- Not tested: the items inside a chest opened in the GUI by hand; the Forge 1.20.1 edition (pending, together with the lab port).

## 2026-12-15 — Decision (author): open the real client only when really necessary
Project rule 3 in `CLAUDE.md` rewritten. `./gradlew test runGameTestServer` always; the real client only for what can only be judged by looking at the running game (screen, key, how a building sits in the terrain, real world generation). Loot tables, weights, numbers, configuration and placement maths are covered by the server tests and do not need it. Never repeat a passed test in the client; ask first if in doubt.
The author also approved steps B and C of the bunker v2 integration (same day).

## 2026-12-15 — Lab ore wall: 8 markers, 4 to 8 drawn from the bottom up (author request, in the play-lab world)
The author rebuilt the ore spots in `runPlayLabClient` (world `run/play/saves/lab-chests1797379400446`, lab origin 18,93,16) with iron blocks as placeholders: a wall of 8 blocks, 4 wide and 2 high, at file x 16-19, y 2-3, z 17 (the old data had 10 markers at x 15-20). I read the saved chunks
(a small NBT reader in the scratchpad, read-only) and compared the whole lab box with `abandoned_lab.nbt`: besides the 8 iron blocks, the blast furnace and the furnace moved from (16,2,18) and (19,2,18) to (15,2,17) and (20,2,17), the ends of the wall (the second one replaced a moss carpet).
Other differences seen and NOT taken: 23 `grass_block` -> `dirt` at the lot's edge (y=7; looks like the test world, not an edit) and 2 vines at (38,13,16) and (38,13,23).
Decisions (author, answers to two questions): (1) "Bottom row always full": count uniform 4..8, bottom row always there, the top row gets 0 to 4 random blocks, never floating; (2) the furnaces go into the template too.
Done: `LabSpotPicker.pickStacked` (pure), `LabSpotsProcessor` options `min_ores`/`max_ores` (optional; absent = every marker, as before; the codec checks `min <= max <= markers`), `Plan.ores` is now a list of `Optional<Block>`; data: 8 markers, `min_ores` 4, `max_ores` 8;
`abandoned_lab.nbt`: only 4 block states changed (read and rewritten with a typed NBT writer that reproduces the original uncompressed content exactly before the edit; backup of the original in `~/backups/lab-nbt-2026-12-15/`; the sha256 of the file is now `fa87309d9666...`, before `7b327f2e0596...`).
Tests: `./gradlew test runGameTestServer`: 64 JUnit (3 new: bottom row always full and nothing floats over 5000 seeds, counts 4..8 uniform within 1.5 points over 20,000 runs, no limits = every marker), 51 GameTests (the placement test now checks that a marker that was not drawn stays air and that the number of ore blocks in the world is the planned 4 to 8, in the 4 rotations;
the distribution test over 4000 labs: counts {4=792, 5=802, 6=788, 7=873, 8=745}, shares iron 56.8% / gold 28.7% / diamond 14.5%). The real client was not used for this (data and logic covered by the server tests).
Not tested: the look of the wall and the furnaces in a real generated lab (not looked at in the game); the ore wall is not in `runSmokeWorldgenClient`'s checks (it counts chests and Hearts).
Pending from the author: the iron blocks are placeholders, the real blocks are drawn by weight (iron/gold/diamond); say if the wall should be something else. The old marker list had `(15,3,17)` and `(20,3,17)` as cave air above the old ends; now `(15,2,17)` and `(20,2,17)` hold the furnaces.

## 2026-12-15 — Pushed; dev tool `runPlayBunkerClient`
The branch `cleanup/2026-12` was pushed to GitHub (12 commits, `0dc24ee..62ab7bc`) after the author approved the ore wall (and steps A, B, C).
New dev tool `./gradlew runPlayBunkerClient` (`ClientPlayWorld` with `-Ddnwyl.play.bunker=true`, task `playBunkerClient` in `build.gradle`; not in the JAR): creative world `bunker-play<time>` in `run/play`, terrain levelled with the ground at the template's ground layer (file y 19), the bare bunker placed with `/place template` (36 empty chest markers), the player in front of the entrance trench (file x 15, z -4).
First run: the log printed `ground y=66, ORIGIN = 4 47 17` (world = origin + file cell). Opened for the author to edit the bunker; changes to be read from the saved world like the lab's ore wall. Not part of any test.

## 2026-12-15 — Bunker: ore wall of 10 (always) and skull edits, from the author's play world
The author built in `runPlayBunkerClient` (world `run/play/saves/bunker-play1797380345797`, origin 4,47,17) and told me two things: a wall of 10 iron blocks (placeholders) and "removed and replaced some wither skeleton skulls". Read from the saved chunks (read-only) and compared with `underground_bunker.nbt`
(names and block-state properties; the whole 32x27x44 box):
- Wall: 10 iron blocks, file x 26-30, y 2-3, z 11 (two rows of 5). The author said "second floor"; the file's y 2-3 is the LOWER hall (floor y=1; the upper floor's floor is y=11): same place as the placeholders, so the coordinates were used. Two of the ten replaced emerald blocks of the decoration pillar at (30,2..3,11); the pillar was moved to (30,2..3,12).
- Skulls: (10,4,16) wither -> plain skeleton skull and rotation 14 -> 6; (18,3,25) wither -> skeleton skull (same rotation); (22,4,42) and (24,4,42) removed (they stood on soul sand; the cells are now `cave_air`, like their neighbours).
- Rule (author): ALWAYS all 10 blocks; the draw is of the ore KIND only, by weight. Weights: first the laboratory's (iron 100, gold 50, diamond 25, author's answer), then "invert the rarity of iron and gold, only that" -> **iron 50, gold 100, diamond 25** in the BUNKER (the laboratory keeps 100/50/25; the author's message did not name a structure, I took the bunker because it was the one being discussed: say if the lab should change too).
Done: `ore_markers` (10) and `ores` in `underground_bunker_chests.json` (no `min_ores`/`max_ores`: the processor's default is every marker); `underground_bunker.nbt`: 4 skull states, the 10 wall cells set to cave air, the 2 emerald cells at z=12, one palette entry added (skeleton skull rotation 6).
sha256: `0e496e5b...` -> `f4535b5f...` (backup of the original in `~/backups/bunker-nbt-2026-12-15/`; the typed NBT writer reproduced the original exactly before the edit).
Tests: `./gradlew test runGameTestServer`: 64 JUnit, 51 GameTests. Bunker tests extended: 10 ore markers, none a chest spot, free cells in the file; in the 4 rotations placed chunk by chunk every marker holds the planned block and the plan always has 10 ores;
over 6000 plans the shares are iron 28.6%, gold 57.2%, diamond 14.2% (limit 2 points around 28.6 / 57.1 / 14.3).
Check against the world: after the edit the template and the author's world differ only in terrain filled around the box (stone, grass), the 10 wall cells (iron placeholders), 5 `crimson_nylium` -> `netherrack` in the hall floor (y=1: (7,1,18), (24,1,31), (24,1,32), (26,1,25), (26,1,27); looks like the nylium decaying in the test world, NOT carried over)
and 5 vines in the entrance trench ((14,15..17,9), (17,16,4), (17,17,5); not carried over). Both are open questions to the author.
Not tested: how the wall, the moved emerald pillar and the skulls look in a generated bunker (the real client was not used; rule 3). Forge 1.20.1: the port backlog grows with the stacked draw and these edits.

## 2026-12-15 — Lab: iron and gold weights inverted; dead code removed; merge to main (author requests)
- Author: "invert the rarity of iron and gold in the laboratory too": lab ores now **iron 50, gold 100, diamond 25** (28.6% / 57.1% / 14.3%), the same as the bunker. Measured over 4000 labs: iron 28.5%, gold 57.1%, diamond 14.5%. README: "gold most often".
- Author: "remove the dead code". Deleted `worldgen/LabChestPicker.java`, `worldgen/LabChestsProcessor.java` and the registration of the processor type `donotwasteyourlives:lab_chests` (`ModStructures.LAB_CHESTS`). Nothing used them (no JSON, no test; checked with grep before and after). Recoverable from git (commit before this one).
  Side effect: a data pack of someone else that named the type `lab_chests` would no longer load (none exists in this repo).
- Tests after both changes: `./gradlew test runGameTestServer`: 64 JUnit, 51 GameTests, all pass.

## 2026-12-15 — Bunker terrain: no cut outside the pad, flat fill up to the ground level (author decision)
Author's request: "around the bunker, instead of levelling the terrain, fill blocks to keep the same ground level". Two questions answered: (1) terrain HIGHER than the bunker's ground level outside the 2-block pad: **do not cut anything** (recommended); (2) terrain LOWER: **flat platform up to the bunker's ground level** over the whole `blend` ring of 12 blocks (recommended).
Before: inside the pad (box + 2) exactly the ground level; outside it the natural terrain clamped to ground +- distance (1:1 slopes, up to 12 blocks): cut where higher, filled where lower.
Now (`TerrainPadPiece.targetSurface`): inside the pad exactly the ground level (cut and fill, so the trench, ramp and roof work on hillsides too); outside it `max(natural, level)`: higher terrain untouched, lower terrain filled flat to the level. Water outside the pad is still left alone. `blend` (12) is now only how far the flat fill goes; the region size and the lab/bunker overlap maths do not change.
Expected consequence (hypothesis, to be looked at): on a hillside the uncut hill stands against the pad as a steep wall; in a valley the flat fill ends at the region edge in a wall as tall as the hole is deep.
Tests: `./gradlew test runGameTestServer` 64 JUnit, 51 GameTests pass (the pad test was rewritten: exact inside; outside, distances 1 to 12: natural 80 stays 80, 50 becomes 64, 66 stays 66, 64 stays 64).

### Result in the real game (`runSmokeBunkerClient`, 2026-12-15, seed 20261203, 8 natural bunkers + mountain and river probes; client closed)
- Still true: 4 to 15 chests and exactly 1 Glorified Heart in every bunker (also the probes); exposed roof columns 11/1/1/5/4/1/1/1 (probe 38) and the sealed water pockets (116, 601, 98 blocks, none touching air) are the same as before: the rule change does not touch the inside of the pad.
- Hills (bunkers 7 and 8, mountain probe): deepest cut 34, 29 and 12; looked at `bunker_b7_exterior.png` and `bunker_b8_entrance.png`: the bunker sits in a rectangular pit with sheer stone walls (about 34 and 29 blocks), as predicted.
  **Problem found:** the terrain in front of the door is no longer cut beyond the 2-block margin. Surface minus ground level along the approach (file z 0 down to -14): bunker 7: `0 0 0 4 4 5 5 5 5 8 13`; bunker 8: `0 0 0 5 5 5 5`; bunker 2: `0 0 0 3 3 3 3 3 3`; mountain probe `0 0 0 7`; bunker 4 `1`; bunker 5 `1` (one column 6); the others 0 or 1. That is a wall of 3 to 13 blocks 3 blocks from the door mouth: on foot the entrance is reachable only by digging or building a stair. Before, the 1:1 slope gave a walkable (steep) ramp of up to 12 blocks.
- Valleys (bunkers 1, 3, 4, mountain probe): highest flat fill 26, 26, 21 and 33 blocks, ending in a wall of 8, 21, 17 and 33 blocks at the region's edge (`bunker_b3_exterior.png`: the fill hides among trees; `bunker_b100_exterior.png`: a raised flat plateau with its dirt faces visible). Flat bunkers (2, 5, 6) are unchanged.
- Not measured: whether any trees hang over the cut or filled columns; the walls on the sides and back of the pad (only the front was measured numerically).
- Pending decision (asked to the author): the entrance on hillsides, options (a) keep it, (b) keep a cut approach corridor in front of the door (a 1:1 ramp up to the natural terrain, only there), (c) widen the cut margin only on the entrance side.

## 2026-12-15 — Bunker: 16-block front yard and floating vegetation (author request: "option c" and "I saw floating grass and tree canopies")
- Decisions (author): front margin **16 blocks** (`front_margin` in `underground_bunker.json`, optional codec field, default = `pad_margin`); NO ramp, margin only.
- Code: `AdaptedJigsawStructure` builds the pad with `front_margin` on the side of the entrance (`main.getRotation().rotate(NORTH)`). `TerrainPadPiece`: clears everything above the new surface (40 blocks) and `removeFloating` (leaves/logs/vines with no 26-neighbour path to the ground around cut trunks; leaves-and-logs groups with leaves and no log, not touching the search box edge, i.e. canopies lying on the ground).
- Baseline (before): floating blocks over the pad / ring: bunker 1: 5/2, 3: 4/2, 7: 65/0, 8: 241/279, probe 100: 0/13, probe 101: 63/0. After (before the lying-canopy step): 0/0, 0/0, 3/5 (vines), 0/0, 0/13 (birch logs), 0/0.
- My errors: the first check counted only 6 face-neighbours, so healthy acacias looked floating (447 blocks at bunker 8) and my first cleaner would have cut them; fixed with 26 neighbours in both. The lying-canopy step was added after seeing bare tree heads on the ground in `bunker_b101_exterior.png`.
- Tests: `./gradlew test runGameTestServer`: 64 JUnit, 51 GameTests pass (final code). The worst-case lab/bunker overlap bound with the terrain pad went 18 -> 32 blocks (consequence of the margin; ACCEPTED by the author, 2026-12-15).
- Not tested in the real game: the lying-canopy step; hills: the wall at the end of the yard; bunker 1's +8 at 12 blocks from the door (maybe a tree); 8 vines (bunker 7) and 13 birch logs (probe 100) left; all rotations of the front margin on slopes.
- Author decisions (2026-12-15, after the push of 6938b77): accepts the 32-block worst-case overlap with the terrain pad; keeps the lying-canopy step (it has only run in the server tests, not in the real game).

## 2026-12-15 — Mod icon (author request)

- `src/main/resources/logo.png`: 128x128, the sprite of the lives counter (`textures/gui/sprites/hud/life_heart.png`, 9x9) enlarged 12x with nearest-neighbour (108 px) on a grey background `#8B8B8B`, centred. Generated with Pillow; no new asset was drawn.
- History of the choice (same day): first the Heart item on black, then the author compared black / grey / white with the counter heart and the Glorified Heart and picked the counter heart on grey, enlarged to cover more of the background (the counter heart on black almost disappears: its outline is dark).
- `neoforge.mods.toml`: `logoFile="logo.png"` inside `[[mods]]` (it is a per-mod key, not a top-level one).
- Tested: `./gradlew build test runGameTestServer` passed; the jar holds `logo.png` (same sha256 as the source file) and the `logoFile` line. NOT tested: how the icon looks in the in-game Mods menu (the real client was not opened).

## 2026-12-22 — Release preparation: gameplay bugs found by the code audit
Author decisions: fix the gameplay bugs in both editions; hardcore is NOT supported (documented, no code); the Forge 1.20.1 port was committed as it was before any change (branch `release-prep/2026-12`).

Each bug was first reproduced by a new test that failed, then fixed:
- Revived with the Glorified Heart while on the death screen (after waiting one second or more): got 1 life but respawned locked in spectator. Cause: the 20-tick safety net had already switched the dead player to spectator and `revive` did not set the mode of dead players. Now `revive` sets the mode also for dead players.
- XP duplication: the same safety net made the last death carry the XP over (vanilla keeps the XP of a spectator), on top of the orbs dropped. Now `enforceSpectator` ignores dead players.
- Fake player (machines of other mods) using a Heart crashed with a `NullPointerException` in `sync`. Now nothing is sent to fake players. Open design question: a machine can also use the Glorified Heart, and revived players are teleported to it.
- Trial chambers (NeoForge only): the Heart pool was added to the reward tables AND to the sub-tables they pull in, so one vault rolled it up to 3 times (56 of 20,000 openings gave 2 or more). Now only `reward` and `reward_ominous`.

The old GameTest `lastDeathLeavesZeroAndForcesSpectator` posted the respawn event on the dead player object; it now gives it health first, as the real respawn hands over a living player. No older test covered these cases (the vanilla mock player they use also fakes `isSpectator()`).
A player revived on the death screen still gets the "LAST LIFE" message on respawn (true: they have 1 life).

Tests: NeoForge `test` 64 JUnit, `runGameTestServer` 57; Forge 64 JUnit, 56 GameTests. All pass. Not tested in the real client (server logic only).

## 2026-12-22 — Forge 1.20.1: a config reload could cut players' lives
Reproduced on Forge 47.4.22 with `maxLives=10`: while the file was rewritten over and over (one-byte edits of `heartChestChance` 15 to 35 ms apart, server at 20 TPS), real players were cut to 5 lives (3 cuts in 3,927 edits). With edits 100 to 150 ms apart there was no cut, so a single hand edit is unlikely to trigger it, but not ruled out.
Cause: a reload empties Forge's config and refills it; `ConfigValue.get()` in between returns the default 5 and caches it, and `ServerEvents.onServerTick` then cuts for good. `CommonConfigReload` also always loaded a second time (`parsed.equals(file)` never matches).
Fix: starting and maximum lives are an immutable snapshot published only from a complete, valid file (and by the setters); the values are compared with `valueMap()`; the file is decoded leniently like NightConfig does (a non-UTF-8 byte in a comment no longer hides an edit). After the fix, the same stress: 0 cuts in 3,464 edits. Tests: `ConfigReloadGameTests` (6); Forge 64 JUnit and 62 GameTests pass, three runs.
Left open: `heartChestChance` can still read its default during a reload (one loot roll); if Forge's own watcher reads a half-written file it may reset the file to defaults (from reading the bytecode, not reproduced); the Apply button of the settings screen was not tested in the real client. NeoForge 21.1 swaps in a new config object on reload instead of refilling the old one (bytecode reading, not tested), so it was not changed.
The lab and bunker placement tests (both editions) now clear their area first: stray vanilla dungeon chests made the Forge ones fail now and then.

## 2026-12-22 — Everything in the repository is in English (author request, before release)
Translated: the Portuguese comments left in both editions (mostly the Forge port), `forge-1.20.1/NOTES.md`, the accented-vowel test phrase in `LineWrapperTest` and a few quotes in the documents. No behaviour change: the NeoForge jar is entry-by-entry identical to the one built before, the Forge jar differs only in the comment of `META-INF/mods.toml`. The accented vowels in `LineWrapper.VOWELS` are code and stay.

## 2026-12-22 — Author decisions on the open points
- Machines of other mods (fake players) cannot use the Glorified Heart, in both editions; the use fails and the item is kept. The Heart stays usable by them.
- A player revived on the death screen keeps getting the "LAST LIFE" message.
Tests: `fakePlayerCannotUseTheGlorifiedHeart` failed before the change; after it, NeoForge 58 and Forge 63 GameTests, 64 JUnit each.


## 2026-12-22 — History rewritten so that the repository is entirely in English (author decision)
The first 38 commits were merged into one and the remaining Portuguese was translated in every later version; the old Forge 1.0.0 files are not in the new history (the port enters as 1.1.0). Commit ids cited above belong to the old history, kept in a local backup.

## 2026-12-22 — Release preparation: client and interface bugs (both editions)
Each of the pure-logic bugs got a test that failed first (3 new JUnit tests, 67 in total).
- The last-life pulse froze after about 9.5 h of world time (float precision): now computed in double (`HudLayout.lastLifePulse`).
- A death phrase received with the HUD hidden (F1) played when the HUD came back: its clock now starts on the client tick, not on the first drawing.
- The Hearts page said "about 1 in every 1" from about 66.7%: above 50% it now says "Most eligible chests contain a Heart (75%)" (author's wording).
- "Fix the red value to save" was not drawn at GUI width 427: the status may take two lines; the Apply tooltip says it too when it is invalid.
- Arrow keys did nothing on most sliders (one pixel was less than one value step): one press now goes to the next value.
Checked in the real client, both editions, with a throw-away script in a copy of the project (not committed): arrows on all 9 sliders, the 75% sentence, the footer at 1280x720, 854x480 and 640x480, F1 for longer than the phrase (nothing appears) and for 40 ticks (the rest shows), and the pulse changing at game time 1,000,000,000.
Known limit: at GUI width 320 the invalid status does not fit in the footer; the field's red error and the Apply tooltip remain (tooltip text checked on NeoForge only).
Tests: NeoForge 67 JUnit and 58 GameTests, Forge 67 JUnit and 63 GameTests, all pass.

## 2026-12-22 — Release preparation: world generation, carved columns under the bunker (both editions)
A column whose surface a cave or ravine had opened was skipped by `TerrainPadPiece` (the block at the generator's height was air).
Measured before the fix on 16 natural bunkers (seed 20261203, NeoForge dedicated server): solid pillars left in the yard in 2 bunkers (up to 18 blocks), open holes
inside the pad in 4 (up to 24 deep) and in the flat fill in 9 (up to 39 deep).
Author decision: cap the holes at ground level (not fill them to the bottom, not leave them). New GameTest `terrainPadCapsCarvedColumns` failed first.

## 2026-12-22 — Release preparation: Forge structures generated in water were waterlogged
Minecraft 1.20.1 keeps the water of the place by default and has no `liquid_settings` in the data: generated under water, all 602 waterloggable blocks of the
laboratory came out waterlogged (NeoForge: 0). The Forge edition now uses its own pool element, `dry_single_pool_element`, which only turns that off.
New GameTest `structuresGeneratedInWaterAreNotWaterlogged` in both editions (failed first on Forge; NeoForge is the control).
Also fixed there: the config reload tests left `maxLives = 13` in the test config file, so the following run failed the login clamp test.
Structures already generated in a world do not change.

## 2026-12-22 — Tree claims corrected (no behaviour change)
The code and `CLAUDE.md` said a healthy tree is never cut and that the result does not depend on chunk order. Not true for the columns the pad itself clears: a canopy
from an already decorated neighbouring chunk can be cut flat at the border. Author decision: only correct the text.

## 2026-12-22 — Carved columns: check on real terrain (NeoForge, the same 16 bunkers, seed 20261203, old code and new)
Columns of the yard with nothing solid at the level: old 182 in 4 bunkers, new 12 in 1 (village farmland, paths and plants placed afterwards).
Blocks left above the level in the yard: bunker 2 and bunker 14 now 0; what remains elsewhere is decoration placed after the structure (huge mushrooms, melons,
bamboo, cactus) and 2 columns of dirt in each of bunkers 1 and 7 (not investigated). Gaps still seen in the flat fill, sampled in bunkers 2, 7, 10, 12, 13 and 14: water or ice
around (left on purpose), buried caves under a hill, villages and plants. Screenshots of bunker 2, old against new: the pieces of hill left in the yard are gone.
Time spent in the terrain piece, summed over the worldgen threads: 390 s -> 194 s for the 16 bunkers (about 24 s -> 12 s each), from asking for the floor under water only in wet columns.
Not measured: the rarity map's draw calls (S11, client).
Open, older than this stage (same with the old code): in bunker 2, flowing water comes out of the cut wall and spreads over part of the yard. Cause not checked.

## 2026-12-22 — Release preparation: metadata and texts
Author decisions: version 1.0.0 in both editions (the Forge port was 1.1.0); require NeoForge 21.1.219, the only version built and tested.
Both jars now carry `LICENSE`; the mod description says that a Glorified Heart brings a player back; the `heartChestChance` comment says "Heart" and "eligible vanilla structure chest";
"1 lives" in the config screen is now "1 life" (the new singular strings were not looked at in the game).

## 2026-12-22 — Release preparation: cleanup and documents
Removed (author decision): the one-off client scripts for overlap, lab relocation and the bare structure, and the 3 spread tests that only printed measurements
(NeoForge 60 -> 57 server tests, Forge 65 -> 62). Also an unused method, the unused "off" state of the status light and unused imports. Not done: the GameTest-only
`withSimulationSpacing` still ships in the Forge jar; duplicated test helpers stay. README and CLAUDE.md now cover the Forge edition; the stale 57/18 block reach
numbers in CLAUDE.md are now 71/32.

## 2026-12-23 — Release check of the final jars (both editions)
The NeoForge jar is now named like the Forge one: `donotwasteyourlives-neoforge-1.21.1-1.0.0.jar`.

Jars checked (SHA-256): NeoForge `3eee18761552a13cc6b2ca87daf0028e96025fd139df40df305b833a77be1430`, Forge `869f10c510bbaa4fade46ed2ce15ddd82e922ebaf57b7538b0503657dc13fcba`.
Setup: dedicated servers and clients made by the official installers in temporary folders (offline names, localhost only), NeoForge 21.1.219 and Forge 47.4.22.
The clients also loaded a throwaway mod that pressed the keys and buttons for the tests; the servers ran the release jar alone.

Passed in both editions:
- Both structures are found by `/locate`, generate naturally and with `/place structure`, and their chests carry the loot tables (8 and 18 laboratory chests with 2 Heart chests each; 5 and 14 bunker chests with 1 Glorified Heart chest each).
- Two players: death, respawn, counter, title and phrase, F1; XP not duplicated; Glorified Heart (restores, is kept when nobody needs it, revives a player on the death screen);
  lock at 0 lives (`/gamemode` refused, still locked after reconnect and after a server restart, revived and teleported to the user).
- Heart: +1 life, kept at full lives. `heartChestChance` 1.0 / 0.0 changes what a vanilla chest table drops; the two special tables drop exactly one of their item.
- `maxLives` edited in the server file applies without a restart. Config screen: the four pages open, a change is written to the file and is still there after a restart;
  in singleplayer lowering the maximum asks first ("1 life" reads correctly).
- Both jars also start and pass death and respawn on the newest loaders used by the author (NeoForge 21.1.268, Forge 47.4.28).
- No error from the mod in any server or client log (Forge's "is not correct. Correcting" lines appear only when a config file is first created).

Not checked on the release jars: the config screen opened by clicking Mods -> Config (the test mod opened it through the registered entry), the `J` screen,
pressing "Lower to 1", the look of the generated buildings, an existing world first played with an older build.
