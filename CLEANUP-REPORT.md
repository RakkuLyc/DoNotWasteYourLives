# Cleanup report — Phase 1 audit (2026-12-15)

Read-only audit of the NeoForge 1.21.1 code in the repository root, requested by `PROMPT-CLEANUP.md`. **No tracked file and nothing in `src/` was edited.**
This file is the only new file; all scripts, logs and reports of the tools are in the session scratchpad (not in the repository).
Scope: `src/main` (50 files, 5,036 lines) in full; `src/test` (10 files, 671 lines) in full; `src/gametest` (19 files, 4,746 lines) only for simple duplicated helpers.
`forge-1.20.1/`, `applications/`, `claude/`, `kitty/` and `run/` were excluded from every scan (they hold near-copies that would count as false "uses").

## 0. Summary

| Category | Findings | Worth doing |
|---|---|---|
| Dead code (zero uses anywhere) | 5 symbols/lines in `src/main`, 2 lang keys | all low risk, ~15 lines |
| Test-only code | 1 group worth removing (unscaled `HudLayout` overloads); the rest is live (smoke accessors) or best left | 4 JUnit lines change |
| Duplication | 9 patterns in `src/main`, 6 exact-copy helpers in `src/gametest` | 2 low-risk merges, rest "leave" |
| Optimization | 8 candidates analysed; **none shows a gain on paper**, 2 are worth one measurement | measure first, apply nothing without a number |
| Readability / structure | stale Javadoc (4), import order (6 files), inline FQNs (13 lines), declaration order (5 classes) | Javadoc + imports; leave the rest |
| Comments | 53 of 79 files have Portuguese comments (matches the prompt), +9 lines in `build.gradle`/`neoforge.mods.toml` | separate commit |

Main conclusion: the code base is already clean. `javac -Xlint:all` and PMD found **no unused private method or field in `src/main`**; the real dead code is small. Most of the value of this stage is the comment translation and a handful of tidy-ups.

## 1. Baseline and tools (what was actually run)

Baseline on `main` at `5f1fc4c`, `JAVA_HOME=/usr/lib/jvm/java-21-openjdk`, `./gradlew --offline test runGameTestServer build`:

- **Confirmed:** BUILD SUCCESSFUL; **55 JUnit tests, 0 failures** (summed from `build/test-results`); **"All 46 required tests passed"**; jar `build/libs/donotwasteyourlives-1.0.0.jar` = **209,002 bytes**. These equal the numbers in the prompt and in `CLAUDE.md`.
- The jar task was up to date (no source changed since the last build), so the size is the one of the current commit.
- Note: `RaritySimulator` does **not** log its own time. The `[SIM]` / `[RELOCATE-COST]` lines come from the GameTests (`RaritySimulatorGameTests`, `LabRelocationGameTests`) through `Result.nanos()`.

| Tool | Result |
|---|---|
| `javac -Xlint:all` (init script, `compileJava`, `compileTestJava`, `compileGametestJava`, `--rerun`) | main 6 warnings, test 1, gametest 3. All are vanilla/NeoForge deprecations (`Mth.getSeed` x2, `StructurePlacement.ExclusionZone`, `BlockStateBase.blocksMotion` x3), `[this-escape]` in `ConfigScreen` (lines 53, 60) and one "class file for `Mod` not found" classpath note. **None points at dead code.** |
| PMD **7.13.0** (cached version; resolved offline, no install) with UnusedPrivateField, UnusedPrivateMethod, UnusedLocalVariable, UnusedFormalParameter, UnusedAssignment, UnnecessaryImport, UnnecessaryFullyQualifiedName, EmptyCatchBlock, UselessParentheses | `src/main`: 11 findings (see D5, §3, §6). `src/test`: 1. `src/gametest`: 28. No unused private field/method anywhere. |
| Scripted cross-reference (every method/field/constant of `src/main` counted in main / JUnit / gametest / resources + `build.gradle`; `@Override` and `@SubscribeEvent` methods excluded) | 16 symbols with 0 main uses (§2, §3). Generic names (`x()`, `set`...) can hide dead code, so every suspect was re-checked with a qualified grep. |
| Lang keys vs code (keys rebuilt from string literals, because most keys are built at run time as `K + key + ".tooltip"`) | 166 keys; only 2 cannot be reached (D6). No literal key is missing from the file. |
| JaCoCo **0.8.13** (cached; resolved offline) attached to `test` and `runGameTestServer` through an init script | Works, no "execution data does not match" message. Used for the server side only. Result in §2.4. |
| `javap -c -p -constants` of all classes of the three source sets (73 main + 10 test + 35 gametest), hashed | Deterministic (two runs, same hash). Proposed, together with a comment-stripped source diff, as the check for the comment-only and import-only commits (§9.1). |

JaCoCo caveat: the "Method too large" messages printed while the agent runs are for vanilla classes (`Blocks.<clinit>`) and are harmless. Client code and anything covered only by the smoke clients shows as 0% and is **not** evidence of dead code (the smoke clients run in separate JVMs and were not instrumented).

## 2. Dead code

### 2.1 Truly dead: zero uses in main, JUnit, gametest and resources

| ID | Where | Evidence | Risk | Recommendation |
|---|---|---|---|---|
| D1 | `client/HudLayout.java:13` `MIN_SCALE` | `grep MIN_SCALE src` -> only the declaration. `HudConfig.java:24` (`0.5, 3.0`), `:49`, and `InterfacePage.java:261` (`50, 300`) repeat the numbers as literals. | low | **Remove** `HudLayout.MIN_SCALE`/`MAX_SCALE` and keep the limits in one place, `HudConfig` (see U6). |
| D2 | `client/config/LivesPage.java:72` `raiseMaxButton()` | 0 references (its twin `lowerStartButton()` is used 3x by `ClientConfigSmokeTest`). | low | **Remove** (4 lines). |
| D3 | `lives/LineWrapper.java:23` `wrap(String, int)` | The only callers use `wrap(String)` (tests, `LangFilesTest`) or the 4-argument overload (`DeathLineOverlay`, one test). JaCoCo agrees: `wrap` had an overload never run. | low | **Remove** (4 lines). |
| D4 | `worldgen/RaritySimulator.java:26` record components `labSpacingChunks`, `bunkerSpacingChunks` | Built once in `simulate` (`ls`, `bs`), read nowhere (`grep` of both accessors: 0). | low, **but `RaritySimulator` is one of the 8 classes of hard constraint 2** (executable change) | **Optional, not recommended**: the gain is two unused fields and it would need the spread golden snapshot (§9.2, item 1). Take it only if the author wants it and accepts the snapshot. |
| D5 | `client/config/LivesPage.java:202` `py += warning.isEmpty() ? 0 : 26;` | PMD UnusedAssignment: the value is never read after it. | none | **Remove** the line. |
| D6 | `en_us.json`: `screen.donotwasteyourlives.config.legend.lab`, `...legend.bunker` | Not reachable from any literal or run-time concatenation. They date from stage A (`e28350b`); the legend now has only `legend.grouped`. | low, but it is the text file | **Remove, but ask**: constraint 4 says do not change user-visible text. These two are never shown. |

False positives ruled out (kept): `LivesHud.render(graphics, deltaTracker)` (PMD UnusedFormalParameter: the layer callback requires that signature); every `@SubscribeEvent` handler, codec lambda and `DeferredRegister` supplier (JaCoCo "never run" on the server, but they are entry points: `ModBusEvents.onBuildCreativeTab`, `ModNetwork` handlers, `LabChestsProcessor.getType`, `AdaptedJigsawStructure.findGenerationPoint`...).

### 2.2 Test-only: used by JUnit but not by the mod

| ID | Where | Uses | Recommendation |
|---|---|---|---|
| T1 | `HudLayout.elementHeight()` and `HudLayout.elementWidth(int)` (the unscaled overloads) | main 0; `HudLayoutTest` lines 17, 22, 28, 55 | **Remove** and change those 4 JUnit lines to the scaled overloads with `1.0` (the numbers asserted do not change). The assert on line 55 (`elementHeight() == elementHeight(1.0)`) becomes meaningless and goes. Ask at Gate A (touches a test file). |
| T2 | `HudLayout.MAX_SCALE` | only `HudLayoutTest:73` | Follows U6: the test would read `HudConfig.MAX_SCALE`. Otherwise **keep**. |
| T3 | `SpacingScale.effectiveBlocks`, `minimumGapBlocks` | only `SpacingScaleTest:54-56` | **Leave**: they document the rounding quoted in the TOML comments ("500 becomes 496", "256 blocks minimum gap"). |
| T4 | `LivesConfig.setSpacing(int, int)` and `setSpacingInMemory(int, int)` | `setSpacing`: 1 use, `ClientConfigSmokeTest:213`; `setSpacingInMemory`: its own `setSpacing` + 2 uses in `RaritySimulatorGameTests` (lines 43, 74). Word-boundary grep (an earlier substring grep wrongly merged the two names). The Javadoc of `setSpacing` says "Used by the config screen's Apply", which is **stale**: Apply uses `setLabSpacing`/`setBunkerSpacing`. | **Leave the code**, fix the Javadoc (R1). Removing them means editing 3 GameTest call sites (1 + 2) for little gain. |
| T5 | `LabBiomeProcessor.withForcedPalette`, `forcedPalette` field, `palettes()`, `paletteFor` | GameTests only; the class already says it is for tests only | **Leave** (a test hook inside a worldgen class: moving it is not worth the risk). |

### 2.3 Live accessors that exist for the smoke scripts (keep, as the prompt says)

`ConfigScreen.mapWidth/mapHeight/labBox/bunkerBox/labSlider/applyButton/defaultsButton/cancelButton/pendingLab/pendingBunker/zoom/map/setZoom/setLayers`, `InterfacePage.counterBox/x/y/size/opacity`, `LivesPage.lowerStartButton/start/max/incompatible/effectiveStart/pendingMax/savedMax`, `StructuresPage.presetButton/selectedPreset/choose/lab/bunker`, `HeartsPage.sentence/chance`, `RarityMap.compute/lastTerrainNanos`, `RaritySimulator.grid/Result.nanos/droppedLabCount`, `LabChestPicker.MIN_DISTANCE`, `TerrainPadPiece.pad/surface`, `HudConfig.save(x, y)`.
Two of them look redundant but are not: `HudConfig.save(x, y)` is called by `HudPositionScreen` (the J screen) and 4 times by smoke scripts (it equals `set` + `saveFile`, see U5).

### 2.4 JaCoCo, server side (JUnit + GameTests)

Methods never executed by those two suites: `appendHoverText` of both items (client tooltip), `ModBusEvents.onBuildCreativeTab`, `ModNetwork` handlers, payload `type()`, `LivesConfig` setters and `HudConfig` accessors (used by the config screens, client side), `AdaptedJigsawStructure.findGenerationPoint`, `TerrainPadPiece.postProcess/outside` (bunker generation is exercised by `runSmokeBunkerClient`, not by the GameTests), `LabChestsProcessor.getType`, `LabBiomeProcessor.getType`, `ConfigurableSpreadPlacement.type`, codec lambdas.
All of them are entry points or covered by a smoke client. **JaCoCo adds no dead-code finding** beyond `wrap(String, int)` (D3, which it only hints at).

## 3. Duplication

| ID | What | Evidence | Risk | Recommendation |
|---|---|---|---|---|
| U1 | The clamp `Math.max(lo, Math.min(hi, v))` | 34 occurrences in `src/main`; 13 of them in `LivesConfig` (7) and `HudConfig` (6), one per setter, and `setSpacingInMemory` repeats the clamps of `setLabSpacing` + `setBunkerSpacing`. | low | **Merge** inside `LivesConfig` and `HudConfig` only (a private `clamp` helper; `setSpacingInMemory` calls the two setters). Leave the 21 others (UI scroll clamps etc.): one line each. |
| U2 | `SpacingScale.parse(text)` is `ConfigValues.parseInt(text, MIN, MAX)` | Same body: trim, empty, length > 6, all digits, range. | low | **Merge** (`parse` delegates). Behaviour identical, JUnit covers both (`SpacingScaleTest`, `ConfigValuesTest`). |
| U3 | `LivesConfig.MIN_SPACING/MAX_SPACING` (128/16000) = `SpacingScale.MIN/MAX` | Two sources for one number (and `RarityPreset` depends on `LivesConfig`). | low | **Merge**: `SpacingScale` takes the values from `LivesConfig`. Do **not** change the `defineInRange` arguments. |
| U4 | Config-page constants and helpers | `MAX_COL = 460` in `LivesPage`, `HeartsPage`, `InterfacePage`; `scroll = Math.max(0, Math.min(maxScroll, scroll))` in 4 pages; `round(percent)` in `HeartsPage` and `InterfacePage`; the percent -> fraction conversion (`BigDecimal.movePointLeft(2)`) twice; the `K` key prefix defined in `ConfigPage` **and** in `ConfigScreen`, and the same prefix written out as a literal 6 times in `RarityMap`; the digit-only check `allMatch(Character::isDigit)` 5 times (3 filter lambdas in the pages, plus the two parsers of U2). | low-medium (UI code; pixel layout must not move) | **Merge** the constants and the scroll clamp into `ConfigPage`; leave the lambdas. Verify with the before/after screenshots (§9). |
| U5 | `HudConfig.save(x, y)` = `set(x, y)` + `saveFile()` | Lines 58-72. | low | **Merge** (`save` calls the two). |
| U6 | Counter size limits as literals | `HudConfig` 0.5/3.0 (spec range **and** `setScale` clamp), `InterfacePage` 50/300/25 (step, wheel clamp, `whole(...)` call), `HudLayout.MIN_SCALE/MAX_SCALE` (the named constants, 1 use in a test). | low | Define `MIN_SCALE`/`MAX_SCALE` **in `HudConfig`** (same values, so the `defineInRange` call and the generated TOML are identical) and let `InterfacePage` and `HudLayoutTest` read them. The reverse (`HudConfig` importing `client.HudLayout`) would add a common-to-client import to a class the dedicated server loads; it is only safe because the constants are inlined, and R7 warns against exactly that coupling. |
| U7 | Heart sprite id twice | `LivesPage.HEART` and `LivesHud.HEART_SPRITE` (`donotwasteyourlives:hud/life_heart`); `LivesPage.HEART` is public but used only inside `LivesPage`. | low | **Merge**: `LivesPage` uses one constant. The "faded heart" blend code of `LivesPage` also repeats the blend + `setColor` dance of `LivesHud.drawCounter` (leave). |
| U8 | Width of the counter text measured in two places | `LivesHud.elementWidth` and `InterfacePage.elementW` both do `font.width("x" + max)` + `HudLayout.elementWidth`. | low | Leave: they differ on purpose (real maximum from the server vs the edited maximum). |
| U9 | Worldgen: `new RandomSpreadStructurePlacement(size, separation, type, salt)` twice in `ConfigurableSpreadPlacement` vs `RaritySimulator.grid`; `LabRelocation.nearBunker` vs the `near` loop of `RaritySimulator.simulate` | Same maths, different inputs (live config vs precomputed arrays). | **high** (golden snapshot territory) | **Leave.** Zero gain, non-zero risk. |
| U10 | `Component.translatable("message." + MOD_ID + ...)` key building | ~10 sites in `lives/` and `item/`. | low | Leave (a helper would hide the key from a plain grep). |

Exact-copy helpers in `src/gametest` (hash of the normalised body): `go` x7 (5 lines), `cmd` x5 (4), `onServer` x6 (5), `loadArea` x3 (8), `pressKey` x2 (7), `check` x5 (6). Not exact copies (differ per script, leave): `onTick`, `shot`/`shots`, `prepare`, `button`.
**Recommendation:** an optional shared support class for the exact copies only: `go` x7, `cmd` x5, `onServer` x6 (5-line version), `loadArea` x3, `pressKey` x2 in the smoke clients, and `check` x5 (6-line version) in the GameTests (~110 lines saved). They were not forgotten: `onServer` and `check` also have a second, different variant in other files, which is why only the identical versions are proposed. Low risk, but every smoke script and the GameTests must be re-run afterwards; ask at Gate A.

## 4. Optimization (analysis only: nothing is changed without a number)

| ID | Candidate | What I found | Expected gain | Recommendation |
|---|---|---|---|---|
| O1 | Repeated `ModConfigSpec.get()` | **Confirmed in the bytecode** of `ModConfigSpec$ConfigValue.get()` (NeoForge 21.1.219): `if (cachedValue == null) cachedValue = getRaw(); return cachedValue;`. A repeated call is one field read. | none | **Drop.** |
| O2 | Server tick check of `maxLives` (`ServerEvents.onServerTick`) | One cached read + one int compare per tick; the player loop runs only when the value changes. | none | **Drop.** |
| O3 | `ConfigurableSpreadPlacement.getPotentialStructureChunk` with relocation | Already measured by `LabRelocationGameTests`: **33 ns/call plain, 154 ns/call with relocation** (200,000 calls, 2026-12-15 run). Called once per chunk decision; worst case microseconds per second of play. The class is also on the golden-snapshot list. | none | **Drop.** |
| O4 | Per-block processors | `LabBiomeProcessor` allocates `new XoroshiroRandomSource(0)` per (block x matching-rule attempt) and `pick` allocates one per block; `LabChestsProcessor` rebuilds two `HashMap`s of ~35k entries on every call (once per chunk the lab touches, so ~6-9 times per lab). A lab is generated once per ~410,000 blocks of area. **Not measured.** Hoisting the shared `XoroshiroRandomSource(0)` is **not behaviour-neutral** for a data-pack rule that consumes randomness (`random_block_match`), so it goes on the behaviour list (B3). | unknown, probably a few ms per lab | **Measure once** with a throw-away GameTest (time of `finalizeProcessing` on the real template, both processors). Apply only the part that is both identical in output and shows a gain; expect "drop". |
| O5 | `RaritySimulator` | GameTest log, 2026-12-15 (seed 0): 0.2-0.7 ms for the common pairs, **5.6 ms at 128/128**; the stress case of the same test (112k x 65k blocks at 128/128, larger than the largest zoom of the screen, 448,262 bunkers) takes 367 ms. It runs on a background thread (latest request wins). | none visible | **Drop.** |
| O6 | Config screen per frame (`RarityMap`, `ValueControl`, pages) | Per-frame allocations exist (`Component.translatable`, `font.split` in `StructuresPage.drawColumn`, 2 `ItemStack` in `HeartsPage.render`, a 4-element array in `InterfacePage.controls()`, a `List` in `RarityMap.render`). The terrain texture is cached (redrawn only on zoom/resize; the source comment records ~120 ms for the largest map once). The screen is open for seconds. | not measurable | **Drop.** |
| O7 | Lives HUD per frame | `LivesHud.elementWidth` builds `"x" + max` and calls `font.width` each frame; `drawCounter` builds `"x" + lives`. Microseconds. | not measurable | **Drop** (measure only if the author wants a number: 10,000 frames in `runSmokeHudClient`). |
| O8 | `DeathLineOverlay` wrap per frame | While a death phrase is on screen (~110 ticks, only after a death) `LineWrapper.wrap` runs every frame with `font.width(Component.literal(prefix))` for every prefix of the phrase: roughly 100 width calls per frame for a 2-line phrase. Caching the wrapped lines per (text, screen width) is ~10 lines. **Not measured.** | small, only after a death | **Measure once**; apply only if it is clearly measurable, otherwise drop. |

## 5. Readability / structure

| ID | Finding | Recommendation |
|---|---|---|
| R1 | **Stale or misplaced Javadoc.** `ModAttachments.java:14-18`: two Javadocs are stacked on `LAST_DEATH_MESSAGE`; the first one describes `LIVES`, which is declared later. `LivesConfig.setSpacing` Javadoc ("Used by the config screen's Apply"): stale (T4). `LivesManager.java:61` and `LootEvents.java:20` still use the old Portuguese item name: the item is now named "Heart" (id stays `beating_heart`). `LivesConfig.java:35` (generated TOML comment, see B1) says "Beating Heart". | **Fix** the three Javadocs (comment-only). TOML text -> behaviour list. |
| R2 | **Import order**: 6 files with imports out of alphabetical order (`ModStructures`, `LootEvents`, `DeathMessenger`, `ConfigurableSpreadPlacement`, `LabBiomeProcessor`, `LabChestsProcessor`). PMD flags **no** unused import in `src/main`. | **Fix** (imports only). |
| R3 | **Inline fully-qualified names** (13 lines in main, 4 in tests): `DoNotWasteYourLives:19`, `LootEvents:39-40`, `ServerEvents:26-27`, `BeatingHeartItem:50`, `GlorifiedHeartItem:63`, `DeathTier:35`, `LivesManager:89`, `ConfigurableSpreadPlacement:26,77`, `RaritySimulator:101,108`. | **Fix** with imports (same commit as R2). |
| R4 | **Declaration order**: fields declared in the middle of a class: `ConfigurableSpreadPlacement` (`grid`, `bunkerGrid` between methods), `ServerEvents.lastMaxLives` (after the constructor), `RarityMap` (`MAX_TEXTURE`, `lastTerrainNanos` mid-class), `LootEvents` (`CONDITIONS` and `HEART_CHANCE` after the constructor; `HEART_CHANCE` must stay after `CONDITIONS`), `LivesConfig` (constants split around the `static` block). | **Leave** (low value; `ConfigurableSpreadPlacement` and the static-init order of `LootEvents`/`LivesConfig` are the kind of place where "just moving" can bite). |
| R5 | **Magic numbers**: 45 inline `0xAARRGGBB` literals in `client/config` outside `PanelStyle`; layout sums such as `ValueControl.HEIGHT * 2 + 12 + 16 + 12 + ...` in `LivesPage.layout` repeated in `fixY`; scroll step `14` x2; line height `10` everywhere. | **Leave** (pixel risk, low value). Only U4/U6 are worth doing. |
| R6 | **Long methods**: longest are `TerrainPadPiece.postProcess` (48 lines), `RaritySimulator.simulate` (46), `StructuresPage.layout` (45), `LabRelocation.labSpot` (45). All cohesive. | **Leave.** |
| R7 | **Package responsibility** (report only): `ConfigValues` (config-screen text rules) sits in the root package while the similar `HudLayout` is in `client`; `SpacingScale`, `RarityPreset`, `RaritySimulator` (used only by the config screen) are in `worldgen`; `ModNetwork` and `BeatingHeartItem` (common code) import `client.ClientLivesState`/`ClientDeathLine`, which is safe on a dedicated server only because those two classes import nothing from the client (their Javadoc says so). `DeathMessenger` has a loop that looks up the previous phrase index that could be a `DeathTier` method. | **Do not reorganize** (the prompt says ask first, and constraint 3). Worth knowing for the Forge port. |
| R8 | `LangFilesTest` loops over `new String[] {"en_us"}` twice (left over from the removed Portuguese translation); one unused static import (`assertEquals`, PMD). `HudLayoutTest.everyHudTextExistsInTheLanguageFile` overlaps the purpose of `LangFilesTest`. | Remove the unused import and the one-element loops (trivial), leave the overlap. |

## 6. PMD findings by file (complete list, `src/main`)

`LivesHud:91` unused parameter (false positive, see §2.1); `LivesPage:202` unused assignment (D5); `AdaptedJigsawStructure:23` `Structure.DIRECT_CODEC` qualifier is redundant (inherited; harmless, leave); UselessParentheses x8 (`ConfigScreen:389`, `HeartsPage:158` x2, `InterfacePage:202`, `RarityMap:105`, `StructuresPage:295`, `RaritySimulator:63`, `:84`): parentheses that make precedence obvious, **leave**.
`src/test`: `LangFilesTest:3` unused import (R8).
`src/gametest` (28): 15 unused imports + 2 redundant qualifiers in `ClientBiomeLotSmokeTest`, 3 unused imports in `ClientHudSmokeTest`, 1 in `ClientRelocationSmokeTest`, 2 redundant `java.util.` qualifiers in `ClientBunkerSmokeTest:256`, unused local `top` in `ClientBunkerSmokeTest:451`, dead store `waited` in `ClientConfigSmokeTest:231`, 3 useless parentheses. Outside the stated scope of the gametest work (only duplicated helpers): **ask**.

## 7. Comments

- Heuristic (accented letters or two or more common Portuguese words in a comment line): **32 of 50** files in `src/main`, **6 of 10** in `src/test`, **15 of 19** in `src/gametest` = **53 of 79**, as the prompt says (174 + 11 + 98 comment lines flagged).
- Also Portuguese, outside Java: `build.gradle` (8 comment lines: 12, 26, 37, 43, 49, 55, 61, 85) and `src/main/resources/META-INF/neoforge.mods.toml:12`. These are comments (not text shown to players). Ask whether they join the translation commit.
- **Not comments, must not change in a comments-only commit:** the string literal `VOWELS` in `LineWrapper:15` (accented vowels, see B5); the Portuguese test phrase in `LineWrapperTest`; three Portuguese **messages** in GameTests (`BunkerGameTests:232`, `ClientBiomeLotSmokeTest:186`, `ClientItemSmokeTest:227`).
- **Generated TOML comments** (`.comment("...")` in `LivesConfig`/`HudConfig`): all already English; the translation script must be limited to `//` and `/* */` comments and never touch string literals.
- Several files mix both languages (e.g. `HudConfig`, `ConfigurableSpreadPlacement`, `LivesManager`).

## 8. Behaviour list (found, NOT done in this stage)

| ID | Item | Why it is not a pure cleanup |
|---|---|---|
| B1 | `LivesConfig.java:35`, generated TOML comment of `heartChestChance`: "...contains a **Beating Heart** (+1 life)". The item is displayed as "Heart". | The TOML comment is the player's documentation (constraint 4); existing files would keep the old text anyway. |
| B2 | The two author-listed examples: Tab order of the preset buttons, 25% steps of the size control. | Author decision. I did not investigate them. |
| B3 | `LabBiomeProcessor`: one shared `XoroshiroRandomSource(0)` (and one reused `pick` generator) instead of one per attempt. | Same output for the shipped rules (`block_match`, `blockstate_match`), different for a data-pack rule that consumes randomness. |
| B4 | `HeartsPage.markSaved`: the `if` around the assignment is redundant (`savedPercent = chance.value()` is a no-op when equal). | Harmless; only a style change, listed for completeness. |
| B5 | `LineWrapper.VOWELS` holds accented Portuguese vowels although every mod text is English. | A resource pack could translate the death lines; removing them changes how those lines wrap. Leave. |
| B6 | Two unused lang keys (D6) if the author does not want to touch the lang file in this stage. | Constraint 4. |

## 9. What Phase 2 will need (verification plan)

### 9.0 How "touching" the protected worldgen classes is read (author decision needed)

Hard constraint 2 says: "**Before touching** `ConfigurableSpreadPlacement`, `LabRelocation`, `SpreadMath`, `LabChestPicker`, `LabChestsProcessor`, `LabBiomeProcessor`, `TerrainPadPiece` or `RaritySimulator`, write a golden snapshot". Read literally, even a comment edit "touches" a class.
- The comment-translation commit would edit **6 of the 8** (`ConfigurableSpreadPlacement`, `SpreadMath`, `LabChestPicker`, `LabChestsProcessor`, `LabBiomeProcessor`, `TerrainPadPiece`; `LabRelocation` and `RaritySimulator` are already English).
- The import/FQN commit (R2/R3) would edit `ConfigurableSpreadPlacement`, `LabBiomeProcessor`, `LabChestsProcessor` and `RaritySimulator`.
- Executable edits in these classes: only D4 (`RaritySimulator`), which is why it is optional.

Proposed method (to be confirmed by the author at Gate A, it replaces nothing without their answer): **bytecode identity (9.1) for commits that change only comments, imports or Javadoc; the golden snapshot (9.2) for any commit that changes executable code in the 8 classes.** The author may instead ask for the snapshot for every commit that touches them.

### 9.1 Check for comment-only, import-only and Javadoc-only commits

All of the following, every time, on the commit just made:
1. **Recompile first** (`./gradlew --offline compileJava compileTestJava compileGametestJava`); a stale `build/classes` would give a false "identical".
2. Hash `javap -c -p -constants` of **all classes of the three source sets** (`build/classes/java/main` 73 classes, `test` 10, `gametest` 35) and compare with the same hash taken on the parent commit. Tested on 2026-12-15: deterministic (two runs, same hash). `-constants` adds the values of `static final` constants that no code reads (for example a removed or changed `MIN_SCALE`). Line numbers are not part of the output, so moved lines do not matter.
3. `javap -c -p` does **not** show annotations, so add a **source check**: the diff of the commit with comments removed (`//` and `/* */`) must be empty. For the comment-translation commit this is the proof that nothing but comments changed; for the import commit the `javap` comparison is the proof.
Together they cover what each misses. They do not replace the unit tests, game tests and smoke clients, which still run after every commit.

### 9.2 Golden snapshot (for executable changes in the 8 classes)

Taken on the branch point **before the first edit** (it cannot be taken afterwards) and re-run after every such commit. Needed today only if the author selects D4 or, later, O4:
1. Spread: for the 8 pairs of `RaritySimulatorGameTests` (`{640,960} {128,128} {500,500} {128,960} {500,960} {16000,16000} {640,128} {16000,960}`) and 3 fixed seeds, a text dump of `getPotentialStructureChunk` for lab and bunker over a fixed chunk window, plus the arrays of `RaritySimulator.simulate`. Diff the files.
2. Chests: `LabChestsProcessor.finalizeProcessing` over the real lab and bunker templates for N=500 fixed placement offsets x 4 rotations; dump (position, facing) of every chest.
3. **Gap in the prescribed snapshot:** (1) and (2) do **not** cover `LabBiomeProcessor` output nor `TerrainPadPiece.postProcess`. For `LabBiomeProcessor`, a hash of every (position, block state) returned for the lab template, all palettes (`withForcedPalette`) x 4 rotations, closes it. For `TerrainPadPiece` there is no cheap GameTest (it needs a chunk generator): any finding that would touch its executable code should be **left**; none does today.
The snapshot code is a throw-away GameTest in `src/gametest`, not committed unless the author wants it.

### 9.3 Screenshot comparison of the config screen (baseline must be taken before the first edit)

`runSmokeConfigClient` already writes 51 named pictures (`run/smoke-config/screenshots/config_*.png`), covering the four pages: Structures at 1280x720 (`13`, `38`) and 854x480 (`16`-`18`, `36`, `37`), Lives (`19`-`22`), Hearts (`23`-`26`), Interface at 854x480 (`39`, `40`) and 1280x720 (`41`-`45`), plus the in-world run (`p2_*`). The comparison therefore needs **no change to the script**.
The 51 files now in that folder come from an earlier run and are overwritten by the next one, so they are **not** a baseline. On the branch point, before the first edit:
1. Run `runSmokeConfigClient` twice (first run + restart run) and copy the pictures to a folder that survives the next smoke run and a reboot, i.e. **not** `run/` and **not** the scratchpad (proposal: `~/backups/cleanup-2026-12/screens-before/`, following the backup rule of the global instructions).
2. Run it a third time on the same code and compare the two sets to measure the **noise**: `PanelStyle.led` pulses with `Util.getMillis()`, the `EditBox` cursor blinks, and the "Saved" status disappears after 4 seconds.
3. "Identical" is then defined as "identical outside the regions where those two runs already differ".
4. After each commit that can change the screen (U4, U6, U7 and anything in `client/config`), repeat and compare at 1280x720 and 854x480.

### 9.4 Order of the commits on `cleanup/2026-12`

One category per commit, a jar and a pause for approval after each: (1) dead code, (2) duplication, (3) readability (Javadoc, imports, FQNs), (4) comment translation alone, (5) optimization only if a measurement justifies it. `NOTES.md` is updated in each commit; `CLAUDE.md` and `README.md` should not change; refresh the stage-C memory at the end (it still says `hudScale`/`hudOpacity` are uncommitted, but they are in `5f1fc4c`, and it names `HudLayout`/`ConfigValues`/`LivesConfig` members that U1/U5/T1/U6 may rename or remove).

## 10. Not verified in Phase 1

- No smoke client was run (nothing was changed, so there is no "after"); the baseline relies on the existing results and the GameTest/JUnit run above.
- JaCoCo did not instrument the smoke clients; client code coverage is unknown.
- O4 and O8 are estimates, not measurements.
- The Portuguese-comment counts come from a heuristic; Phase 2 will use the compiler (`javap` equality) to prove nothing but comments changed.

## 11. Proposed groups for Gate A (bundled so each category fits one question; 5 categories + 1 verification question = two dialog calls)

- **Dead code:** (a) D1, D2, D3, D5 [recommended]; (b) D6 lang keys [recommended, ask]; (c) T1 unscaled `HudLayout` overloads + 4 JUnit lines [recommended]; (d) unused imports/locals in tests and smoke scripts (§6) [ask: outside the gametest scope]; D4 is optional and needs the snapshot (§9.0), so it is not offered by default.
- **Duplication:** (a) U1+U2+U3+U5 config/spacing merges [recommended]; (b) U4+U6+U7 config-screen shared constants, the size limits kept in `HudConfig`, one sprite constant [recommended, screenshots required]; (c) shared helpers for the exact copies in smoke scripts and GameTests [optional]; (d) U9 worldgen merges [not recommended].
- **Optimization:** (a) measure O4 (processors); (b) measure O8 (death-line wrap); (c) measure O7 (HUD frame); everything else dropped with evidence.
- **Readability:** (a) R1 Javadoc fixes [recommended]; (b) R2+R3 imports and FQNs [recommended]; (c) R4 declaration order [not recommended]; (d) R5 magic numbers [not recommended].
- **Comments:** (a) translate `src/main` [recommended]; (b) translate `src/test` + `src/gametest` [recommended]; (c) also `build.gradle` and the `neoforge.mods.toml` comment [recommended].
- **Verification method (§9.0):** bytecode identity + comment-stripped source diff for comment/import/Javadoc commits and golden snapshot for executable changes in the 8 protected classes [recommended]; or golden snapshot for every commit that touches them.
