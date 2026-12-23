# Do Not Waste Your Lives

Editions: **NeoForge 21.1.219 or newer for Minecraft 1.21.1** (Java 21) and **Forge 47.4.22 or newer for Minecraft 1.20.1** (Java 17). Install the mod on the
server **and** on every client.

Each player has a limited number of lives (config `startingLives`, 1–15, default 5, and `maxLives`, the most anyone can hold, 1–15, default 5; if `startingLives` is above `maxLives` the cap is used). The rarity of the lab and the bunker is also configurable (`labSpacingBlocks`, `bunkerSpacingBlocks`). Edits to `config/donotwasteyourlives-common.toml` apply while the game runs: new chunks follow the new rarity (structures already generated stay), the heart chance applies to the next chest opened, and a lowered `maxLives` cuts players down at once.
At 0 lives the player is locked in Spectator mode until another player uses a Glorified Heart. The world is never deleted.
**Playing alone, 0 lives is the end of that world's run:** a spectator cannot use items, nobody else can revive you and there is no command for it.
**Hardcore worlds are not supported:** there the game itself puts you in Spectator after the first death, however many lives you have left.
A life is recovered with the **Heart** item (+1 life for whoever uses it), found in some vanilla structure chests and in the
**Abandoned Laboratory**. The **Glorified Heart** gives +1 life to every online player and brings back everyone who
is at 0 lives; it is found in the **Underground Bunker**. Machines of other mods cannot use it.

**Moving the lives counter:** press `J` (changeable in Controls, "Move lives counter") to open a small screen. Drag the counter
with the mouse, or pick one of the 8 positions (corners and edge middles); "Reset" returns it to the top left. The position is saved in
`config/donotwasteyourlives-client.toml`. Note: the "Bottom" position covers the hotbar and "Top right" the status-effect icons.
Its size (50% to 300%) and opacity (0% to 100%) are set on the **Interface** page of the settings screen.

Original implementation; the idea of a lives system was inspired by a datapack but no code or text was copied.

## Abandoned Laboratory

A ruined biological research lab (a one-storey building with a containment basement where sculk has spread) generates in the Overworld on land (never in oceans, rivers or on beaches). The ground around the building changes with the biome (sand in deserts, snow in snowy biomes, podzol in taigas, mud in swamps...):
about one in every 640x640 blocks by default (config `labSpacingBlocks`). Look for it on the surface. Inside, on several floors, there are **7 to 25 chests** (a different number in every lab), and **1 or 2 of them hold a Heart**. The other chests hold
seeds and food, potions and potion ingredients, paper and books, tools and some metals, and very rarely an enchanted golden apple. The basement also has a wall of 4 to 8
blocks of gold (most often), iron and diamond (rarely), always filled from the bottom row up. The lab was
abandoned in a hurry.

## Underground Bunker

A large, well-preserved military bunker built into the ground: a trench and a ramp lead to an armoured door, and inside there is an upper floor
of sci-fi and military rooms and, below it, a big dark hall. Each bunker has **4 to 15 chests** spread over its two floors, and exactly **one of them holds a
Glorified Heart**; the others hold seeds, food, potions, books, tools and now and then something valuable: diamonds, enchanted books, ender pearls, netherite and, rarely, a Totem of Undying or an enchanted golden apple. It generates on land only (never in oceans, rivers or on beaches),
roughly once per 960x960 blocks by default (config `bunkerSpacingBlocks`). The ground is levelled under the building and in a flat yard 16 blocks long in front of the door. Around that, lower ground is filled up to the same level and higher ground is left as it is, so on a hillside the yard is cut into the hill, which stands behind it as a wall. In the big hall there is a wall of 10 metal blocks (gold most often, then iron, diamond rarely). Find one with
`/locate structure donotwasteyourlives:underground_bunker`.

## Labs and bunkers

A laboratory and a bunker are kept apart. When a lab would start too close to a bunker (within 4 chunks), the lab is moved a little (usually 16 to 64 blocks)
to a free spot of its own area instead of being lost, and `/locate` finds it there. Only with both rarity values at the very minimum (128 / 128) is there no room
left, and then no lab generates. In the rarest worst case the outer edge of a lab (its fence and lot) can touch the levelled ground of a bunker by a few blocks (up to about 30 on the bunker's yard side).

## Settings screen

Main menu -> Mods -> Do Not Waste Your Lives -> Config (no world needed; in a world: pause menu -> Mods). Four pages:

- **Structures**: a map of a demo world seen from above (8,192 x 8,192 blocks at first, zoom with the buttons or the mouse wheel) with red dots for abandoned
  laboratories and green dots for underground bunkers. Move the **Frequent ... Rare** sliders or type a number of blocks and the dots and counts change at once,
  before you save. Above the sliders are ready-made presets: **Common** (about one lab per 320x320-block square, one bunker per 480x480), **Rare (default)** (640 / 960) and
  **Very rare** (1,280 / 1,920); a click fills both sliders, and the sliders stay editable (the preset is highlighted only while the two values match it). The map is a simulation with a fixed seed: in a real world biomes also count, and only chunks generated after the change follow the new spacing.
- **Lives**: starting lives and maximum lives (1 to 15), with a row of hearts showing what a new player gets. If the start is above the maximum, the page says so
  and offers two buttons to fix it.
- **Hearts**: the chance of a Heart in structure chests, in percent, with a sentence like "On average, 1 in every 20 eligible chests contains a Heart" (5%).
- **Interface**: a small copy of your screen; drag the lives counter where you want it, or type the position, and set its size and opacity (the mouse wheel over the counter changes its size).

**Apply** saves every page (only the values you changed); **Cancel** or Esc asks before throwing away unsaved changes; **Restore defaults** fills the current page
with its defaults (press Apply to keep them). Structures, Lives and Hearts are decided by the server in multiplayer; Interface is only for your computer.
Changed in a world, they act at once: lowering the maximum lives cuts the lives of players who hold more, so the screen asks for a confirmation first.

## Build

The NeoForge edition is at the root of the repository (Java 21); the Forge edition is in `forge-1.20.1/` (Java 17). In either folder:

```
./gradlew build          # jar in build/libs/
./gradlew test           # unit tests
./gradlew runGameTestServer
```

See `NOTES.md` for design decisions, how it works and what is tested.

## License

MIT, see `LICENSE`.
