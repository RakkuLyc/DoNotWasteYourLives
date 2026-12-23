# Working rules of this project (mandatory)

1. **Ask along the way**: whenever something is unclear or there is a doubt, ask. Do not decide design, behavior,
   priorities, wording or style alone. When there is more than one solution, present the options with a recommendation
   and ask.
2. **Wait for the user's approval** before moving on. Do not start the next feature, and do not make a relevant
   change the user did not ask for, until the user has tested and approved the current step.
3. **Test every change, and open the real game client ONLY when it is REALLY necessary** (author decision, 2026-12-15). Always run `./gradlew test runGameTestServer`
   and say what they showed. Open the client (`./gradlew runSmokeClient` (death/lock/HUD), `runSmokeItemClient` (Heart and Glorified Heart), `runPlayClient` (manual play) or
   the structure/world scripts) only when the change affects something that can only be judged by looking at the running game (what is drawn on screen, a screen or key, how a
   building looks or sits in the terrain, real world generation) and the server tests cannot show it. Data and logic that the server tests already cover (loot tables, weights, numbers,
   configuration, placement maths) do NOT need the client. Never open it just to repeat a test that already passed, and ask first if in doubt. When the client is used, look at the
   result (screenshots) and say what was actually seen. If something could not be tested, say so explicitly; never say "it should work". **Close the test client when finished**
   (a hung window is a bug of the session: `kill` the java process whose command line has `fml.modFolders=donotwasteyourlives`).
4. **Build a `.jar` after every small or medium change** (`./gradlew build` → `build/libs/`). Always say when the jar
   is ready and exactly what changed in it. Do not pile up big changes.
5. **Iterative**: small, testable steps. At the end of each stage: a summary of what was done, what changed in the jar,
   what was not tested and the recommended next step.
6. **Documents are always in English** (README, NOTES, phrase lists, any new `.md`/`.txt`, this file), and so is all
   text of the mod (`en_us.json` only). Chat with the user stays in Portuguese.
7. **Documentation always up to date**: with every change to behavior, numbers, items, commands, configuration,
   architecture or tests, update in the **same commit**: `CLAUDE.md` (the specification below: how the mod is now, no
   history), `NOTES.md` (decisions with dates, tests and results, pending items) and `README.md` (the page for
   players). Values come from the code and the tests, never from memory. In the summary of the stage, say which
   documents were updated.
8. **GitHub** (`RakkuLyc/DoNotWasteYourLives`, private): frequent commits with clear messages, a clean history; after a
   jar the user has tested and approved, push with `gh`/`git`. Rewriting history (`--force`, amend of a pushed commit)
   always needs the user's explicit approval each time.
9. **Identity**: the author is **RakkuLyc** everywhere (mod authors, license, commits, package). Never put a real
   name or a personal e-mail in files or commits; commit with `352690197+RakkuLyc@users.noreply.github.com`
   (repository-local git config).
10. **Never delete the player's world**, and never add world-deletion code (user decision, 2026-11-26).

## Project

Do Not Waste Your Lives (mod id `donotwasteyourlives`, package `com.donotwasteyourlives`), by RakkuLyc, MIT
(`LICENSE`). NeoForge 21.1.219 / Minecraft 1.21.1, Java 21, Gradle with ModDevGradle. Limited lives per player; the
idea of a lives system was inspired by the CRYPTID datapack, but no code or text was copied. Required on both client and
server (`neoforge.mods.toml`). Mod icon: `src/main/resources/logo.png` (the lives-counter heart sprite enlarged 12x on grey `#8B8B8B`, `logoFile` in `neoforge.mods.toml`). Decisions, test results and pending items: `NOTES.md`. The page for players: `README.md`.
Build: `JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew build`.

**Forge 1.20.1 edition** (`forge-1.20.1/`, Forge 47.4.22, Java 17, ForgeGradle): same mod id, version (1.0.0 in both, author decision 2026-12-22) and behaviour as the
specification below; build with a Java 17 `JAVA_HOME` inside that folder. Differences: no trial chambers in 1.20.1; the bunker's enchanted book is never a treasure enchantment (no Mending), unlike NeoForge; a datapack or mod that replaces a vanilla chest table gets no Heart there; its own pool element so structures do not take up
water (see Structures); `CommonConfigReload` publishes the lives values only from a complete config file. Its server tests are separate (62); history in `forge-1.20.1/NOTES.md`.
Every change to behaviour is made in both editions.

## Specification (current)

### Lives
- Every player has their own lives, stored inside the player (data attachment, survives death and restarts).
  Config `config/donotwasteyourlives-common.toml`: `startingLives` (1–15, default 5: what a NEW player starts with), `maxLives`
  (1–15, default 5: the cap, the most anyone can hold) and `heartChestChance` (default 0.05). The two are separate: a Heart gives lives up to
  `maxLives`, so with start 5 and cap 15 hearts give bonus lives above the start. If `startingLives` is above `maxLives` the game uses `maxLives`
  (`LivesConfig.startingLives()` = `LivesMath.effectiveStart`; no error). `startingLives` only affects NEW players (the attachment default); players
  who already have more than `maxLives` are cut down to it on login, or at once if `maxLives` is lowered while the server runs (`ServerEvents.onServerTick`
  watches the value).
- A death costs 1 life (not counted if a totem cancelled it; a double-death guard prevents counting twice).
- At 0 lives the player is forced into Spectator and locked there, also in singleplayer: `/gamemode`, `/defaultgamemode`
  and F3+F4 are cancelled; login and respawn re-apply it (they set the mode without firing the event) and a check every
  20 ticks is a safety net. The world is never deleted. `enforceSpectator` never acts on a dead player: the game
  decides on respawn whether to carry the XP over by the dead player's mode, so switching to spectator on the death
  screen would keep XP that was already dropped.
- **Hardcore worlds are not supported** (author decision, 2026-12-22): vanilla puts the player in spectator after any
  respawn there, so the first death already locks them whatever the number of lives.
- Only the Glorified Heart can bring a player back from 0 (see below). Known consequence: a solo player at 0 lives is still stuck in
  spectator in that world (a spectator cannot use items and nobody else is online; no admin command exists on purpose).

### Heart (`beating_heart`)
Display name "Heart" (lang value only); the id stays `beating_heart`.
- +1 life with a single right-click (instant; no holding, no use animation; decided in `use()` on the server). Does not stack (`stacksTo(1)`), rarity RARE.
- Not consumed and not usable at max lives ("Your lives are already full."); cannot revive a player at 0 lives (only the Glorified Heart does).
- No recipe. Found in vanilla structure chests (list `STRUCTURE_CHESTS` in `LootEvents`) with chance `heartChestChance` (a loot condition
  `donotwasteyourlives:heart_chance` reads the config at every roll, so an edited value applies to the next chest opened), and guaranteed
  (exactly 1 per chest) in the chests of the Abandoned Laboratory (see Structures). Trial chambers: only the tables
  `trial_chambers/reward` and `reward_ominous`; the `_common`/`_rare`/`_unique` sub-tables are pulled in by them, so one
  vault rolls the Heart once.
- On gaining a life: action bar "+1 life (N)" and a green "Nice." title. Its color goes from #1B5900 (few lives) to
  #4DFF00 (full lives), interpolated between 1 and the cap `maxLives` (`NiceColor`; lightest only at the cap).

### Glorified Heart (`glorified_heart`)
- Group item for multiplayer: a single right-click (instant); EVERY online player (any dimension, any distance) below the maximum gets
  +1 life, and every player at 0 lives is revived with 1 life. Players at the maximum are unchanged. Does not stack, rarity EPIC.
- The decision is made only on the server (`GlorifiedHeartItem.use` -> `LivesManager.restoreGroup`); the client does not check anything
  and just swings, because it only knows its own lives (a full user must be able to save the others). If nobody gains or is revived:
  action bar "Nobody needs a life right now." and the item is NOT consumed; otherwise it is consumed (not in creative).
  If the user's own lives did not change (already full) but others were restored, the user sees "Restored N players" ("Restored 1 player" for one);
  a user who gained a life only sees the usual "+1 life (N)".
- Revive (`LivesManager.revive`): lives set to 1 first (a locked player's mode change is cancelled), then the player is teleported to the
  user (spectators can be inside walls, in the void or in another dimension), fall distance reset, and the mode set to the server's default
  game type (survival if that is spectator). A player on the death screen gets the lives and the mode changed (respawn
  copies both) but is not teleported.
- A fake player (a machine of another mod) can use the Heart (no packet is sent to it, `LivesManager.sync`) but NOT the
  Glorified Heart: the use fails and nothing is consumed (author decision, 2026-12-22).
- Every beneficiary gets the same feedback as the Heart (`LifeGainEffects`: sound, particles, "+1 life (N)", "Nice.").
- No recipe. Found in the chest of the Underground Bunker (see Structures), guaranteed; also creative (Tools & Utilities tab) or `/give`.

### Messages and HUD
- On respawn, only to the player who died: a title (`N lives remain` / `LAST LIFE` / `NO LIVES LEFT`) and a phrase under
  it, plus a sound. No chat, no action bar for death messages.
- 5 tiers by remaining lives (`DeathTier`): HOPEFUL (gray), UNEASY (gold), ALARMING (red), LAST (1 life, dark red bold),
  FINAL (0 lives, light gray #CFCFCF italic, pure lament). 6 phrases per tier, English only, in `lang/en_us.json`
  (`PHRASES.txt` has the list).
  The tier is measured against `startingLives` (not the cap), so a player who starts with 5 gets the same HUALF sequence even with cap 15; lives
  above the start count as HOPEFUL. With start 15 the sequence is HHHHHUUUUAAAALF. The phrase is never the same as the one shown at the player's
  previous death of the same tier (`DeathTier.pickIndex`; the last key is stored in the player attachment `last_death_message`, which survives death and restarts).
- The phrase is drawn by the mod (`DeathLineOverlay`), not by the vanilla subtitle: 2x scale, timing 10/70/30 ticks
  (fade in/stay/fade out); the clock starts on the first client tick after the phrase arrives, drawn or not: its time keeps running while the HUD is hidden (F1), so only what is left shows when the HUD comes back (nothing after 110 ticks). A phrase over 37 characters, or wider than the screen allows (`guiWidth/2 - 16`), is broken
  into lines (`LineWrapper`): at the last space whose preceding text ends in a vowel (punctuation ignored); if none, the
  last space that fits; a broken line never ends in a consonant, the final line may.
- HUD: "♥ xN" (last life = pulsing red number, `HudLayout.lastLifePulse` computed in double so it keeps moving in old worlds; 0 = gray), by default at the top left (heart at 6,6).
- Movable counter (client only): the key "Move lives counter" (default `J`, category "Do Not Waste Your Lives", configurable in Controls,
  only in game, not while a screen is open) opens `HudPositionScreen`. Drag the counter with the mouse, or click one of 8 presets (4 corners and
  4 edge middles: Top left, Top, Top right, Left, Right, Bottom left, Bottom, Bottom right); the centre button "Reset" returns to the top left.
  `J` again, Esc or "Done" closes it. The screen does not blur the background (only darkens it) and draws the counter itself, inside a frame, at the saved
  size but always solid (so a faint or even invisible counter can still be found). It has no size or opacity controls (those are on the config screen's Interface
  page). It saves on mouse release, on a preset click and on close.
- The position, size and opacity are stored in `config/donotwasteyourlives-client.toml` (`HudConfig`, type CLIENT): `hudX` and `hudY`, fractions 0..1 of the free
  screen space (0 = left/top, 1 = right/bottom), so it survives a change of resolution or GUI scale; `hudScale` (0.5 to 3.0, default 1.0 = the original drawing) and
  `hudOpacity` (0.0 to 1.0, default 1.0 = solid; 0.0 is allowed and draws nothing). The maths (`client/HudLayout`): margin 6;
  element width = (heart 18 + gap 4 + text width x2) x scale, height = 18 x scale, both rounded up and used by the position maths (a big counter never leaves the screen),
  measured with the widest text ("x" + max lives) so the heart does not move when lives gain a digit. One function draws it for the real HUD, the J screen and the
  config preview (`LivesHud.drawCounter(g, font, x, y, text, color, scale, opacity)`): the pose is scaled around the top-left corner, the heart sprite gets the opacity
  through `setColor` with blending on, the text gets it in its colour alpha (the last-life pulse multiplies with it); the text is skipped when its alpha is under 4 (the
  game's `Font.adjustColor` draws such a colour fully opaque: `(colour & 0xFC000000) == 0` gets `| 0xFF000000`, checked in the bytecode), the heart is not (a sprite has no such rule);
  opacity 0 draws nothing.
  Presets are literally at the screen edge with the margin: "Bottom" sits ON TOP of the hotbar and "Top right" over the status-effect icons.

### Structures
- `abandoned_lab`: an abandoned biological laboratory (vanilla structure template
  `src/main/resources/data/donotwasteyourlives/structure/abandoned_lab.nbt`, 42x23x36, DataVersion 3955, front towards -Z,
  ground layer at y=7 of the file, cells below the ground outside the basement box are not recorded). The file has NO chests,
  NO barrels, NO iron blocks and NO ore markers (the chest spots and ore markers are data of the processor, see below); brewing stands, furnaces, smokers and lecterns remain, empty
  (the file records no block entities). The author built this version by hand in a test world (doors, buttons, pressure plates, panes, lanterns... as he left them).
- It generates naturally: structure `donotwasteyourlives:abandoned_lab` (`minecraft:jigsaw`, one `single_pool_element`, rigid, random
  rotation, `terrain_adaptation: none`, `liquid_settings: ignore_waterlogging`, so neither structure takes up the water it is placed in (the Forge 1.20.1 edition has no such option and uses its own pool element `donotwasteyourlives:dry_single_pool_element`, `worldgen/DrySinglePoolElement`), `step: surface_structures`), structure set with `donotwasteyourlives:configurable_spread` (`source: lab`; default square 640 blocks = 40 chunks, separation 16, about one lab per 640x640 blocks, frequency 1; see Rarity setting below), biome tag `donotwasteyourlives:has_abandoned_lab` = `#minecraft:is_overworld`
  minus ocean, river and beach (tag `remove`; the same rule as the bunker, so a lab never generates in those biomes; a start that lands in one is dropped, not moved).
  Start: `project_start_to_heightmap WORLD_SURFACE_WG`, `start_height` -7.
  It is data (`data/donotwasteyourlives/worldgen/...`, `tags/worldgen/biome/`): biomes are changed there; the rarity (square size) is the config `labSpacingBlocks`.
- Biome terrain (`worldgen/LabBiomeProcessor`, type `donotwasteyourlives:lab_biome`, first processor of the list `abandoned_lab_chests`, which keeps that
  name although it now holds two processors): the lot AROUND the building (every block outside the file box x 4-37, y 0-22, z 8-33; the building keeps its
  look, moss and vines included) is swapped for blocks of the biome the lab spawns in. The biome is read ONCE per placement at the lot centre (file 21,7,20),
  through `ServerLevel.getUncachedNoiseBiome` (never `level.getBiome`: it throws "Requested chunk unavailable during world generation" when the centre chunk is
  outside the region being generated), so every chunk of the lab agrees. The table is data: `palettes` in `worldgen/processor_list/abandoned_lab_chests.json`;
  the first palette whose `biomes` contain the biome wins, no match = the lot stays as in the file (plains, forest, birch, dark forest, meadow...).
  Rules are `from` (a `RuleTest`, e.g. `block_match`, or `blockstate_match` for the halves of tall plants) to weighted block states; the random pick uses the
  block's world position. Order: snowy (`#c:is_snowy`: snowy plains/taiga/slopes, grove, peaks, ice spikes -> snow blocks, snow layers), badlands (red sand,
  terracottas), desert (sand only, dead bushes; sandstone was dropped because a dead bush cannot stand on it), cherry grove (pink petals), mushroom (mycelium, mushrooms), swamp (mud), jungle (moss), savanna (coarse
  dirt; dry grass does not exist in 1.21.1), taiga (podzol, no vines), stony (`stony_peaks`, windswept hills/gravelly hills/forest -> stone, gravel,
  cobblestone). The real jigsaw placement (`SinglePoolElement`: known shape + flags 18) does NOT erase a plant left without support, so a GameTest
  (`everyPaletteLeavesAValidLot`, placed the same way) checks that everything a palette puts in the lot can survive where it ends up.
- Chests and ore blocks: the processor `donotwasteyourlives:lab_spots` (`worldgen/LabSpotsProcessor`, second processor of the list `abandoned_lab_chests`, after `lab_biome`) puts them on spots the author
  placed by hand. All of it is data in the processor's JSON, in the template file's coordinates: 61 chest spots (`chests`: `pos` and `facing`, 13 in the basement y=2, 7 at y=5, 20 on the ground floor y=8,
  1 at y=9, 12 at y=10, 8 at y=11; three of them, `(31,8,2..4)`, are outside the building box), 8 ore markers (`ore_markers`: a wall in the basement, file z=17, x 16-19, y 2-3: 4 wide, 2 high; `min_ores` 4, `max_ores` 8) and the `ores` with weights.
  Each lab draws a number of chests uniform in `min_chests`..`max_chests` (**7 to 25**) on that many different spots (partial shuffle), then **1 or 2** (`min_hearts`..`max_hearts`, 50/50) of the chosen chests
  hold the Heart (`heartChestChance` does not apply): so a lab has 1 or 2 Hearts in total, as before. The ore wall is drawn from the bottom up (`LabSpotPicker.pickStacked`, author decision 2026-12-15): a count uniform in 4..8, the bottom row (4 blocks) is always full and the top row gets the rest (0 to 4 blocks, random places), and a marker is only drawn when the one under it is drawn, so no block floats. Every drawn marker becomes a BLOCK by weight: iron block 50, gold block 100, diamond block 25 (28.6% / 57.1% / 14.3%; gold is the common one, by the author's choice of 2026-12-15; solid blocks of the metal, not stone ores; the kind of each marker is drawn whether or not it is used, so it does not depend on the others). A marker that is not drawn keeps the template's `cave_air`. Without `min_ores`/`max_ores` every marker becomes an ore (the old behaviour). The blast furnace and the furnace stand at the two ends of the wall, file (15,2,17) and (20,2,17) (both facing south).
  Spots that are not drawn keep the block of the template (air, `cave_air`, moss carpet or vine). The draw is `worldgen/LabSpotPicker` (pure, JUnit-tested); every draw uses a seed taken only from the
  placement position (Xoroshiro, `Mth.getSeed(offset)` with a salt per use), so every chunk of the lab agrees. The chest facing is in file coordinates; the game rotates it with the structure.
  The codec checks that facings are horizontal, `min <= max <= spots` and `max_hearts <= min_chests`. A GameTest confirms that none of the 61 chests has a solid block above it (all can be opened).
- Lab loot (two tables): a chest that holds a Heart uses `donotwasteyourlives:chests/abandoned_lab_heart` (exactly **1 Heart** plus one roll of the wide table below, by reference); every other chest uses
  `donotwasteyourlives:chests/abandoned_lab`, the wide loot: 2-4 stacks drawn by weight (total 206) from: the old seeds and food (65: wheat/beetroot/melon/pumpkin seeds,
  bread, apple, carrot, baked potato, cooked chicken, dried kelp), alchemy (40: glass bottle, redstone, glowstone dust, gunpowder, sugar, spider eye, nether wart, slime ball, fermented spider eye,
  blaze powder), potions (12: regeneration, healing, night vision, water breathing, swiftness), paper and books (26: paper, book, ink sac, feather, book and quill, compass, clock),
  tools and supplies (36: torch, iron nugget, coal, bone meal, string, arrow, leather, shears, flint and steel, bucket), metals and gems (21: copper ingot, iron ingot, gold nugget, lapis lazuli,
  gold ingot, emerald) and rare (6: golden carrot, golden apple, name tag, bottle o' enchanting); plus a separate roll of **0.5% per chest** for one enchanted golden apple (the rarest item,
  so it can also come out of a Heart chest). The bunker has its own tables (see Underground Bunker).
- `/place template donotwasteyourlives:abandoned_lab x y z` places only the bare building (no chests, no processor); use
  `/place structure donotwasteyourlives:abandoned_lab` to get the real thing. With `/place template` the y is the Y of the top
  grass block minus 7 (`~ ~-8 ~` on flat ground) and the point is the north-west corner of the lot.

### Underground Bunker (`underground_bunker`)
- A conserved two-floor military/sci-fi bunker (vanilla structure template `data/donotwasteyourlives/structure/underground_bunker.nbt`, 32x27x44,
  DataVersion 3955, front towards -Z, file layer 19 = world ground level; sha256 `f4535b5f...`: the structure kit's file `0e496e5b...` with the author's edits of 2026-12-15, see below).
  Entrance: a trench and a ramp (file z 0..9) to an armoured door; the bunker body is z 10..43. Lower hall (floor y=1, a dark macabre hall) and upper floor (floor y=11, rooms),
  concrete slab y=17; above it nothing is recorded (the terrain covers it; 6 vents and the antenna mast come up to 1 block over the ground). Iron doors are closed (lever
  in the corridor, button in the room). Gold, emerald, diamond and amethyst blocks in the hall are decoration, not markers (the emerald pillar at file x 30, y 2-3 stands at z=12). No chest or barrel is part of the design:
  the 36 chests in the file are MARKERS (below); furnaces, smokers, a dropper, brewing stands and a decorated pot remain as decoration.
- Natural generation: structure `donotwasteyourlives:underground_bunker` of type `donotwasteyourlives:adapted_jigsaw` (`worldgen/AdaptedJigsawStructure`):
  it wraps an inline `minecraft:jigsaw` (`delegate`: one `single_pool_element`, rigid, random rotation, `project_start_to_heightmap WORLD_SURFACE_WG`,
  `start_height` -19, `liquid_settings: ignore_waterlogging`, `terrain_adaptation: none`) and adds a `TerrainPadPiece` BEFORE the bunker's piece (`ground_layer` 19).
  Structure set `donotwasteyourlives:configurable_spread` (`source: bunker`; default square 960 blocks = 60 chunks, separation 24, about one bunker per 960x960 blocks), no exclusion zone of its own (the 4-chunk exclusion zone is the LAB's, around bunker spots; see Rarity setting).
  Biome tag `donotwasteyourlives:has_underground_bunker` = `#minecraft:is_overworld` minus ocean, river and beach (tag `remove`).
- Terrain adaptation (`TerrainPadPiece`): inside the pad the surface is exactly the ground level (origin y + `ground_layer` 19), cut and filled. The pad is the bunker's box + `pad_margin` 2 on the sides and back, and
  `front_margin` 16 on the side of the entrance (a flat yard in front of the door, author decision 2026-12-15; the front is the piece's rotation of file -Z). Outside the pad (up to `blend` 12 blocks) NOTHING IS CUT: terrain higher than the
  ground level stays as it is, terrain lower than it is filled flat up to the ground level (`TerrainPadPiece.targetSurface`, author decision 2026-12-15). Water columns inside the pad become dry land (water outside the pad, rivers and coast
  included, is left untouched, except inside the cap of a carved column, next). Where a cave or ravine opens at the surface (the generator's height says ground, the world has air there) the column is still shaped: inside the pad what stands above the level is cut, and in the pad and in the flat fill the hole gets a solid cap 3 blocks thick at the level (from the old surface up when that is lower), (water or lava inside the cap is replaced too), with the surface block of the nearest whole column of the chunk (grass if none) and a non-falling block under it; the cave below the cap stays, and outside the pad nothing is cut (author decision, 2026-12-22). Caves that do not open at the surface are left alone. The region is the pad plus `blend` (60x86 columns). Heights come from the generator's `WORLD_SURFACE_WG` / `OCEAN_FLOOR_WG`.
- Walls: on a hillside the uncut hill stands as a steep wall at the edge of the pad (at the end of the 16-block yard in front, 2 blocks from the box elsewhere), as tall as the hill is high over the level; in a valley the flat fill ends at the region's edge in a wall as tall as the hole is deep.
  Measured with a 2-block front margin (`runSmokeBunkerClient`, 2026-12-15, seed 20261203): hills have pits with walls up to 34 blocks (deepest cut 34 and 29) and the door was walled by 3 to 13 blocks; valleys fill up to 26, 21 and 33 blocks. With the 16-block yard the
  approach heights of bunkers 3, 7, 8, 100 and 101 are 0 for 15 blocks; bunker 1 shows +8 at 12 blocks and -1 at 13-14 (inside the pad: NOT explained).
- Floating plants: in every column it processes the piece clears everything left above the new surface (`CLEAR_ABOVE` 40 blocks). Around each tree trunk it cut or buried, `removeFloating` removes leaves, logs and vines with no path to the ground
  (touching at a face, edge or corner; the search box is bigger than the cleared one, so this step keeps what is still held), and canopies that lie on the ground without any log. Known limit, only visual (author decision, 2026-12-22: leave it): the shaped columns are cleared of everything above the level, so a canopy that an already decorated neighbouring chunk put over them can be left cut flat at the chunk border, and how it looks depends on the order the chunks were generated in. Measured before the last (lying-canopy) step: floating blocks over the pad / in the ring
  were 0/0 in bunkers 1, 3, 8 and probe 101; bunker 7 left 8 vines and probe 100 13 birch logs (maybe an artefact of the check's box). The lying-canopy step ran only in the server tests (they place no trees), NOT in the real game.
- Chests: the same processor as the lab's chests (`donotwasteyourlives:lab_spots`, list `underground_bunker_chests`), no ores. The 36 spots the author marked by hand are in the processor's JSON
  (file coordinates: 15 in the lower hall, 21 on the upper floor; the same 36 chest markers are in the `.nbt`, all single chests). Each bunker draws a number of chests uniform in **4 to 15**
  on that many different spots; exactly **1** of the chosen chests holds the Glorified Heart. The option `unchosen_become` (`minecraft:cave_air`) replaces every marker that was NOT drawn by cave air
  (with no block entity); without that option (the lab) undrawn spots keep what the template has. The draw uses a seed taken only from the placement position, so every chunk of the bunker agrees.
- Bunker loot (two tables): a chest that holds the Glorified Heart uses `donotwasteyourlives:chests/underground_bunker_glorified` (exactly **1 Glorified Heart** plus one roll of the common table, by reference);
  every other chest uses `donotwasteyourlives:chests/underground_bunker` (the common table, approved by the author 2026-12-15): the laboratory's table (2-4 stacks by weight) with higher weights for the rare items and new items, total weight **238**. Raised from the lab: golden apple 4 (lab 1), bottle o' enchanting 4 (1), emerald 4 (1), gold ingot 5 (2), iron ingot 8 (5), golden carrot 4 (3), name tag 2 (1). New: diamond 4 (1-2), enchanted book 4 (a book with `enchant_with_levels` 20-30, `#minecraft:on_random_loot`), ender pearl 3 (1-2), netherite scrap 2, netherite ingot 1, **totem of undying 1**. Plus a separate roll of **2% per chest** for one enchanted golden apple (the lab has 0.5%). Per bunker (4-15 chests, mean 9.5) the chance of at least one is about: diamond, enchanted book, golden apple 37%, ender pearl 30%, netherite scrap 21%, netherite ingot 11%, totem 11%, enchanted golden apple 17% (calculated). A totem cancels a death and the mod then charges no life, so it works as an extra life (author knows, accepted).
- Ore wall: the same processor also holds 10 ore markers (`ore_markers`: lower hall, file x 26-30, y 2-3, z 11; two rows of 5; the cells are cave air in the file) and `ores`, and **all 10 are always placed** (no `min_ores`/`max_ores`, author decision 2026-12-15). Each becomes a block by weight, **iron 50, gold 100, diamond 25** (28.6% / 57.1% / 14.3%, the same as the laboratory; measured over 6000 plans: 28.6 / 57.2 / 14.2).
- Template edits by the author (2026-12-15, in the play world): the wither skeleton skulls at (22,4,42) and (24,4,42) were removed, those at (10,4,16) and (18,3,25) became plain skeleton skulls (the first also turned, rotation 14 -> 6), and the emerald pillar moved back one block to make room for the wall.
- `/place structure donotwasteyourlives:underground_bunker` places the real thing (with terrain pad and chests); `/place template` places the bare building with the 36 empty chest markers.

### Rarity setting (`configurable_spread`)
- `labSpacingBlocks` (default 640) and `bunkerSpacingBlocks` (default 960), both 128 to 16000, in `config/donotwasteyourlives-common.toml`, with the defaults and the maths in the file's comments.
  The world is cut into squares of that many blocks per side; each square gets at most one structure at a random spot; the minimum gap between two is 40% of the square.
  Bigger = rarer. Blocks are rounded to the nearest chunk (`worldgen/SpreadMath`: 500 -> 31 chunks, separation 12); the defaults give exactly the old 40/16 and 60/24.
- `worldgen/ConfigurableSpreadPlacement` extends the vanilla `RandomSpreadStructurePlacement` (same position maths, so `/locate` and maps work); its type `donotwasteyourlives:configurable_spread`
  is registered in `ModStructures.PLACEMENTS`; the structure sets keep only `source` (`lab` or `bunker`, an enum), `salt` and, for the lab only, `exclusion_zone` (4 chunks around the bunker spots; `RaritySimulator.EXCLUSION_CHUNKS`).
- The value is read live: `ConfigurableSpreadPlacement` overrides `spacing()`, `separation()` and `getPotentialStructureChunk` and swaps its internal vanilla grid when the
  config changes, so generation and `/locate` follow an edited file without a restart. Chunks already generated keep their structures; chunks not yet generated follow the new grid
  (a new lab can appear near an old one). Labs and bunkers are kept apart (a worst-case touch of a few blocks at the lab's outer edge is accepted, see below), and neither is lost for it (since 2026-12-15): a lab whose normal spot has a bunker spot within 4 chunks (Chebyshev,
  any bunker spot, even in an ocean) MOVES to the nearest free chunk of its own region (`worldgen/LabRelocation`, called from `ConfigurableSpreadPlacement.getPotentialStructureChunk`,
  so `/locate` finds it there): rings 1..16 around the normal spot, only the normal offsets (0 .. spacing - separation - 1, so two labs stay at least the separation apart),
  nearest by straight distance. Bunkers are never moved or dropped. The lab's 4-chunk `exclusion_zone` stays as a safety net and only drops a lab that found no free chunk.
  Measured with the 4-chunk zone (GameTest `LabRelocationGameTests`, 3 seeds, 2026-12-15, with the v2 bunker): labs lost 0% at 640/960, 500/960, 500/500, 256/256, 960/640, 16000/960, 320/480, 1280/1920 and 640/192..384
  (before relocation: 2.1%, 2.2%, 19.1%, 47.7%, 5.0%, 2.5%, 9.0%, 0.5%, 54.5%..14.3%); 0.33% at 640/128 (before 92.4%); 0.63% at 128/960; 100% at 128/128 (no free chunk is possible: accepted by the author, 2026-12-15).
  Shift: mean 29-79 blocks, max 351 (at 640/960: mean 35, max 112). Cost: 154 ns per call with relocation (34 plain).
  Why 4 chunks (author decision, 2026-12-15, over 5 and 6): each building is placed at its start chunk's corner and rotated around it, so it reaches up to its biggest horizontal side from that corner: the lab 41 blocks, the bunker box 43 (71 with the front margin 16 and blend 12).
  Start chunks more than 4 apart have corners at least 5 x 16 = 80 blocks apart, so in the worst case (both rotated toward each other) the boxes overlap by 4 blocks and the bunker's terrain region by 32. This is ACCEPTED: measured on 2026-12-15 with an overlap script since removed (both placement orders, flat plains) the second
  structure changes about 1% of the blocks of the first, at the lab's outer lot and fence; no wall was visibly cut. Calculated frequency (not measured in a world): 0.11% of the labs at 640/960, 2.2% at 256/256 (buildings only). Not tested: a hillside, where the terrain blend could cut deeper.
  GameTest `worstCaseTouchOfLabAndBunkerStaysWithinTheAcceptedAmount` reads the template files and the pad values and fails if the worst-case overlap grows beyond 4 (boxes) / 32 (with the terrain pad: the front margin 16 makes it 41 + (43 + 16 + 12) - 80; was 18 with margin 2; 32 accepted by the author, 2026-12-15), so a bigger template or pad forces a new decision.
  A 5- or 6-chunk zone would remove the touch but lose labs with small squares (256/256: 3.98% / 15.75%); option (c) was 5 chunks with `blend` 9 (not done).

### Config screen (Structures, Lives, Hearts, Interface)
- Mods menu -> Do Not Waste Your Lives -> Config opens `client/config/ConfigScreen` (registered by the client-only entry point `client/DoNotWasteYourLivesClient`,
  `@Mod(dist = CLIENT)`, through `IConfigScreenFactory`; works without a world; the dedicated server never loads it). Text in `en_us.json` only (`screen.donotwasteyourlives.config.*`).
- Look (`PanelStyle`): graphite background, metal plates with bevel, rivets and worn pixels, dark red lines, pulsing red light in the header, Minecraft font.
  Header on top (title, and "<page> - decided by the server in multiplayer" or "- this computer only"), categories on the left with an item icon (tabs on top
  when the GUI width is under 430; a tab too narrow for its name shows only the icon), content on the right, footer with Restore defaults, Cancel/Back, a status
  ("Unsaved changes", "Fix the red value to save", "Saved") and Apply (the footer never scrolls). The status takes up to two lines; if even that does not fit (seen with the invalid status at GUI width 320) it is left out, and the Apply tooltip says why Apply is disabled. A category with unsaved edits has a small amber dot (red if invalid).
- Each category is a `ConfigPage` created once with the screen; it keeps its saved and edited values, so edits survive a category switch, a resize and the
  "Discard changes?" question. Every value is a `ValueControl`: name, two captions over the ends of a slider, the slider and a number field kept in sync, and a
  detail line under them (the error in red when the field is invalid; the last valid value stays in the preview and Apply is disabled). With a slider focused, one press of the left or right arrow moves to the next value in that direction (`ConfigValues.stepSlider`), however coarse the value steps are.
- Apply writes every page at once, and only the keys whose value changed (`LivesConfig.setStartingLives`/`setMaxLives`/`setHeartChestChance`/`setLabSpacing`/
  `setBunkerSpacing`, then one `LivesConfig.save()`; `HudConfig.set` then `HudConfig.saveFile()` for the client file). Untouched keys keep exactly what the file has
  (e.g. `startingLives` above `maxLives`, or `heartChestChance = 0.0537`). Restore defaults acts on the current page only and only fills the preview.
  Leaving (Cancel/Back or Esc) with unsaved or invalid edits on ANY page asks "Discard changes?" (Discard / Keep editing).
- The screen also opens in a world (pause menu -> Mods -> the mod -> Config). The common options then act at once in singleplayer: lowering `maxLives` cuts
  the player's lives within a second (measured: 5 -> 3) and raising it again does not give them back. So Apply asks first ("Lower the maximum lives?",
  buttons "Lower to N" / "Keep editing"; `ConfigScreen.requestApply`) when the Lives page lowers `maxLives` AND this computer runs the world
  (`getSingleplayerServer() != null`: singleplayer or a LAN world it hosts). Keep editing saves nothing. A client connected to another server is not asked: it only
  changes its own file; the server's file decides.
- Structures category: a square top-down map (`RarityMap`) on the left using the full height, the controls in a column on the right that scrolls when it does not fit;
  if the column would be under 190 px or the map under 140 px, the map goes on top and everything below scrolls. The map: illustrative terrain from fixed noise
  (demo seed `20261214`, drawn once per zoom/size into a texture of at most 320 x 320 texels, shown enlarged), grid, scale bar, "SIMULATION" badge, red lab markers (light centre dot), green bunker markers (dark
  hollow centre), red outline = lab spot dropped near a bunker (no legend entry; the hover explains it), bigger marker with a white rim = several grouped (spots closer than 6 px). Hover = position or group size.
  Layers Labs/Bunkers can be hidden (the simulation does not change). Zoom (buttons or wheel over the map): view of 2,048 / 4,096 / 8,192 (default) / 16,384 / 32,768 /
  65,536 blocks per side, centre always block 0,0. Shown: visible area, estimated counts in view ("Estimated in view: 266 labs, 269 bunkers"; dropped lab spots are not counted or named on screen), the legend
  entry for grouped markers, and one short sentence under the controls ("Each square of this size holds at most one structure. Bigger squares, rarer structures."). The
  controls have no detail line (only the red error); the tooltips of the sliders and fields are one short line. No technical notes or explanations on any page (author
  decision, 2026-12-15): the details (biomes, only new chunks, server decides in multiplayer, lab relocation, rounding to chunks) are in the README and NOTES, not on screen.
- Presets (above the manual controls, under the counts): three buttons Common (labs 320 / bunkers 480), Rare (default) (640 / 960) and Very rare (1280 / 1920)
  (`worldgen/RarityPreset`; the numbers live only there; `RARE` takes them from `LivesConfig.DEFAULT_*`); a tooltip on each shows its two values. One row when the three
  names fit (each button as wide as its name plus an equal share of the spare room), otherwise two rows (two buttons, then one full-width). The matching one has a red tint
  and frame (a vanilla button has no selected look); with custom values none is highlighted. There is no "Manual" button and no sentence under the row: the manual controls
  are always editable and already show the values. A preset click fills BOTH manual controls at once (preview updates, nothing saved until Apply). The highlight is never
  stored: it follows the values (`StructuresPage.changed`): any edit highlights the preset with exactly those two values, if any; the page opens on the preset the saved
  values match (500/500 = none); Restore defaults = Rare (default). Under the row a heading "Manual adjustment" and the two controls.
- Per structure: a slider Frequent (128) -> Rare (16000), logarithmic, steps of 16 blocks (`worldgen/SpacingScale`), and a number field, kept in sync. The preview
  updates at once, before Apply. An invalid field (empty, under 128, over 16000) turns red, shows the error, keeps the last valid preview and disables Apply.
- The positions come from `worldgen/RaritySimulator`: the game's `RandomSpreadStructurePlacement` with the salts of the structure sets, plus the lab relocation (`LabRelocation`)
  and the exclusion zone for the labs that cannot move (also when the bunker is outside the view). It runs on a background thread (latest request wins), so the screen never freezes.
- Lives (`LivesPage`): `startingLives` and `maxLives`, 1-15, slider and field each. The field shows the file's `startingLives` as it is (not capped).
  Preview: a row of 15 places, bright hearts = what a new player starts with (`min(start, max)`), faded hearts = what Hearts can add up to the maximum, dots
  above the maximum, and the legend "Bright = starts with, faded = can be gained with Hearts" (no summary sentence). A start above the maximum is allowed (the mod uses the
  maximum): an amber text explains it and two buttons fix it in one click ("Start = M", "Maximum = N").
- Hearts (`HeartsPage`): `heartChestChance` as a percentage 0-100 with at most one decimal (a comma is accepted); the file keeps a fraction 0-1, converted
  without binary noise (33.3% -> 0.333). Slider quadratic (steps of 0.1% below 10%, 1% above; the middle of the slider is 25%). No detail line (the field may round
  what the file holds, e.g. 0.0537 shows 5.4; Apply writes only a key that was edited). Sentence (`ConfigValues.chance`): 0% "No eligible chest will contain a Heart",
  100% "Every eligible chest contains a Heart", over 50% "Most eligible chests contain a Heart (75%)" (author decision, 2026-12-22), exact "On average, 1 in every 20 eligible chests contains a Heart" (5%), otherwise "about 1 in every N".
  Preview: 20 chests with the average number of Hearts on top (rounded), spread over the row, and the legend "An example, not a prediction: every chest rolls on its own." (no text line above the chests).
- Interface (`InterfacePage`, client file): a copy of the game screen at this window's proportions (sky, ground, the vanilla hotbar and crosshair) with the
  counter drawn by the same maths as the HUD (`HudLayout`, width from "x" + the Lives page's maximum). Click or drag in the copy to move the counter (click
  elsewhere centres it on the mouse), at the edited size and opacity (the same `LivesHud.drawCounter` as the real HUD); with an opacity under 25% the preview keeps a
  faint frame around it so it can be found. Four controls, two by two under the copy (one column when the page is under 340 px wide): horizontal Left -> Right and
  vertical Top -> Bottom, percentage of the free space with one decimal (= `hudX`/`hudY` x 100); Size Small -> Large (50 to 300% in steps of 25, in the slider AND the field: another number, e.g. 130, is red;
  = `hudScale` x 100) and Opacity Faint -> Solid (0 to 100%, slider in steps of 5, the field takes any whole number; = `hudOpacity` x 100).
  The mouse wheel over the counter in the copy changes the size by one step of 25% (up = bigger, clamped to 50-300; from a value between two steps it goes to the next step); anywhere else the
  wheel scrolls the page as before. No detail lines, one-line tooltips (the Size slider's tooltip mentions the wheel). Apply writes only the keys that changed. Restore defaults = top left, 100%, 100%.

## Verification tools
- `./gradlew test`: 67 JUnit tests (the scaled counter size and its position maths (`HudLayout`), the Structures presets (`RarityPreset`: numbers, representable by the slider, match), the config screen's typed numbers, percentages (rounded to 0.1 and converted to the file's fraction without binary noise) and chance sentence (`ConfigValues`), the lab's chest and ore draw (`LabSpotPicker`), tiers up to 15 lives, no-repeat phrase pick, start vs cap, spread maths (`SpreadMath`), the config slider and typed values (`SpacingScale`), simulator salts = structure set JSON, language file and line wrapping, "Nice." colors, HUD position maths and its texts).
- `./gradlew runGameTestServer`: 57 server tests (mock players; real death screen, respawn and fake player in `RealPlayerGameTests`), the rarity simulator against the game's own placement (`RaritySimulatorGameTests`, 8 spacing pairs), the lab relocation (`LabRelocationGameTests`, `SpreadGameTests.labsMoveAwayFromBunkersAndBunkersStay`), the lab structure file, the spread settings (identical to the old vanilla placement at the defaults; values come from the config), the lab chest system and the lab biome palettes (the code is in `src/gametest`, not in the JAR).
- `./gradlew runSmokeClient`, `runSmokeItemClient`, `runSmokeWorldgenClient` (natural labs, chests, hearts, ocean and mountain), `runSmokeBiomeLotClient` (lab placed in plains, desert, badlands, snowy, jungle, cherry grove and swamp spots: palette counts and screenshots), `runSmokeBunkerClient` (natural bunkers: biome, levelling, entrance approach, roof, water, chest, floating vegetation; `-PbunkerOnly=1,3,7,8,100,101` runs only those bunkers/probes), `runSmokeHudClient` (real J key, drag, the 8 presets, x15 at 300% size and 60% opacity at the edge, full-size shots at 75/125/175%, config file; the test turns off pause-on-lost-focus, without window focus the game pauses and ignores J), `runSmokeConfigClient` (config screen through the Mods menu, every page, own folder `run/smoke-config`; run it twice: the 2nd run checks the values after a restart, then opens the screen from the pause menu in a new world and lowers `maxLives`), `runPlayLabClient` (development: a creative world with the bare lab to build in; `-PlabNbt=<file>` places a candidate template; `-PlabReal=true` generates the real lab with chests and ores, not yet tried), `runPlayBunkerClient` (development: a creative world with the bare bunker, 36 empty chest markers, to build in; origin printed in the log as `[PLAY-LAB] underground_bunker`), `runSmokeServer` (dedicated server in `run/smoke-server`; stop it by hand), `runPlayClient`: real client scripts; screenshots in `run/smoke` and
  `run/play` (git-ignored). Details and results are in `NOTES.md`.
