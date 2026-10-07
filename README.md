# Cobble Safari Zone

A handcrafted, 8-zone **Safari Zone dimension** for the *Cobblemon Academy 2.0* (2.7.0) modpack
(Minecraft 1.21.1, Fabric). It is inspired by the Academy's public-server Safari, but uses none of its code.

The mod plugs into what the modpack already has. It does **not** add its own balls, tickets,
currency, economy, inventory or quest system.

| Need | Existing system used | How |
|---|---|---|
| Safari Balls | Cobblemon `cobblemon:safari_ball` | 32 handed out at the gate (marked, taken back on exit) |
| Safari Ticket | Academy mod (`academy:safari_ticket`) | 1 ticket = 30 min |
| Gold | Numismatic Overhaul `numismatic-overhaul:gold_coin`, purse, or coins worth the same | 1 gold = 30 min |
| Quests | FTB Quests | A "Safari Zone" chapter using FTB's built-in task types |
| Pokémon spawns | Cobblemon spawn pools (`spawn_pool_world`) | One data file per zone |
| NPCs | Cobblemon NPC classes and MoLang scripts | Safari Warden and Safari Ranger in the hub |
| Rules | Cobblemon events (`BATTLE_STARTED_PRE`, `THROWN_POKEBALL_HIT`, `POKEMON_CAPTURED`, `ENTITY_SPAWN`) | Event-driven, no per-tick scanning |

The only thing the mod registers is the **Safari Portal** block, and that can only be placed in Creative mode.

---

## 1. Research summary (Cobblemon Academy 2.0 Safari)

Sources: CurseForge, Modpack Index and moddex listings for Cobblemon Academy 2.0. YouTube and the
mod hosts were not reachable from the build environment.

- The Safari World is a **timed** challenge, entered through a **Safari Portal**. On the public
  server it lives in the Eternal Starlight dimension.
- On entry you get a **limited number of Safari Balls**. **Only Safari Balls** can catch Pokémon there.
- When the time runs out you are pushed out. **Safari Tickets** are rare rewards that buy more time.
- The Safari is a public-server feature. It is not part of the private-hosting pack, so this mod
  rebuilds the idea as a standalone dimension.

How this mod interprets it:

- A wheel of 8 themed zones around a central **Safari Lodge** hub.
- Signposted, winding paths lead into each zone.
- A 30-minute server-side timer with a HUD.
- Academy rules: Safari Balls only, no battles.
- Rare-spawn announcements in chat.

## 2. The Safari

| Layout (zones, water, paths) | Hub (top and side view) |
|---|---|
| ![layout](docs/layout.png) | ![hub](docs/hub.png) |

The hub (Safari Lodge) is at `0, 72, 0`. The 8 zones are meandering wedges around it, and a cliff wall rings the edge (radius 768).

| # | Zone | Terrain | Highlights (rare in **bold**) |
|---|---|---|---|
| 1 | Grasslands | golden rolling savanna | Nidoran, Doduo, Ponyta, Mareep, Rhyhorn, Girafarig, **Tauros, Kangaskhan, Chansey, Snorlax** |
| 2 | Forest | birch/oak hills, podzol, mushrooms | Caterpie, Weedle, Venonat, Paras, Pineco, Teddiursa, **Scyther, Pinsir, Heracross** |
| 3 | Wetlands | open marsh: mud, pools, scattered mangroves | Wooper, Croagunk, Skorupi, Yanma, Shellos, Quagsire (rain), Carnivine, **Toxicroak, Kecleon, Goomy** |
| 4 | Lake | islands, sand/clay shores, boardwalks | Magikarp, Goldeen, Poliwag, Psyduck, Slowpoke, Marill, Lotad, **Dratini, Lapras, Dragonair** |
| 5 | Canyon | terraced mesas, badlands bands, dunes | Sandshrew, Cubone, Trapinch, Cacnea, Phanpy, Hippopotas, Gligar, **Larvitar, Gible** |
| 6 | Tundra | ridged snowy peaks, spruce, ice spikes | Swinub, Snorunt, Bergmite, Cubchoo, Spheal, Delibird, Seel, **Sneasel, Absol** |
| 7 | Volcano | basalt, blackstone, magma, lava lakes, ash | Slugma, Numel, Torkoal, Houndour, Vulpix, Growlithe, Magby, **Magmar, Larvesta** |
| 8 | Jungle | dense jungle, bamboo, melons | Aipom, Bellsprout, Pikipek, Pansage, Chatot, Tangela, Breloom, **Tropius, Heracross, Kecleon** |

All 99 spawn entries use species that are implemented in Cobblemon 1.8.1. Vanilla mobs are disabled in the
Safari, and there are no caves or ores. Each zone has its own sky, fog, water, grass and foliage
colours, ambient particles (ash, spores) and music.


## 3. How a visit works

1. **Safari Portal.** An admin places it in Creative mode; survival players cannot break it. Walking into
   it (or right-clicking it) opens the gate screen.
2. **Pay** with 1 Safari Ticket **or** 1 Gold. Gold is taken in this order:
   1. a gold coin item;
   2. the Numismatic purse;
   3. any Numismatic coins worth the same (change is given back).
3. You arrive in the Lodge with **32 Safari Balls**. These are marked "Safari Zone issue": they are taken back when you
   leave, and one that is somehow carried out (for example in a backpack) is confiscated if it's used outside.
   - The **Safari Warden** NPC shows your time left, the zones you've discovered, a quest button and a "Leave Safari" button.
   - The **Safari Ranger** NPC opens the Safari chapter in FTB Quests.
4. **HUD** (`SAFARI TIME 29:42` plus the current zone and a progress bar). Warnings at 10, 5 and 2 minutes, 60 and 30
   seconds, then a 10…1 countdown title.
5. **At 00:00** you are sent back to the exact place you entered from. The issued balls are removed,
   the session is cleared, the HUD is hidden and you get a message.
6. **Disconnecting pauses the timer.** It resumes when you log back in, inside the Safari.
   Leaving the Safari by any other means (death, `/tp`, another portal) ends the visit.

### Timer design (server-authoritative)

- Sessions are stored in the world save (`data/cobblesafari.dat`). Each one records the player, start
  time, **remaining** milliseconds, total, return dimension and position, and which warnings were sent.
- The clock only runs while the player is online. Each step counts at most 2 seconds of wall time,
  so a paused singleplayer game or a lag spike doesn't eat time.
- The server does its work once per second, and **only for players in the Safari dimension**.
  Everything else is handled by events: join, disconnect, respawn and dimension change.
- The client only displays the time. The server re-sends it every 15 s and on every warning or zone change.

## 4. Quests (FTB Quests)

On first launch the chapter `safari_zone.snbt` is copied once into
`config/ftbquests/quests/chapters/`. After that it is a normal chapter you can edit in FTB's editor.

It has 26 quests:

- **Welcome to the Safari**
- **Explorer** quests for each of the 8 zones
- **Legend** catches, one per zone (Tauros, Scyther, Toxicroak, Dratini, Larvitar, Absol, Magmar, Tropius)
- **Seasoned Explorer** (4 zones) and **Safari Cartographer** (all 8)
- **First Catch**, then catch 10, 25 and 50
- **Rare Find**, then **Rare Collector** (5 rare catches)
- **Shiny Safari** (optional)

Rewards are only modpack items: Safari Tickets and Numismatic gold and silver coins.

The quests only use FTB's built-in task types, fed by vanilla mechanisms the mod adds:

| Task | Source |
|---|---|
| `dimension` | `cobblesafari:safari` |
| `advancement` | `cobblesafari:explore/<zone>`, `cobblesafari:capture/<species>`, `capture/any`, `capture/rare`, `capture/shiny`, `capture/zone_<zone>` (hidden advancements, no toasts) |
| `stat` | `cobblesafari:safari_captures`, `safari_rare_captures`, `safari_zones_discovered`, `safari_visits` |

To add a quest for another species, copy one of the files in `data/cobblesafari/advancement/capture/`
and change `species`. The `cobblesafari:safari_capture` trigger takes the optional conditions
`species`, `zone`, `rare` and `shiny`.

## 5. Configuration

### `config/cobblesafari/config.json` (gameplay; reload with `/cobblesafari admin reload`)

| Key | Default | Meaning |
|---|---|---|
| `sessionDurationMinutes` | 30 | length of a visit |
| `ticket.item` / `cost` / `enabled` | `academy:safari_ticket` / 1 / true | Safari Ticket payment |
| `gold.item` / `cost` / `usePurse` / `acceptEquivalentCoins` | `numismatic-overhaul:gold_coin` / 1 / true / true | Gold payment |
| `safariBalls.issuedOnEntry` / `removeIssuedOnExit` / `allowedBalls` | 32 / true / `[cobblemon:safari_ball]` | balls handed out, and which balls work inside |
| `rules.onlySafariBalls` / `blockBattles` / `protectTerrain` / `creativeBypass` | true | Academy rules |
| `warningSeconds` | 600, 300, 120, 60, 30, 10…1 | warnings |
| `rarePokemon`, `shinyCountsAsRare`, `announceRareSpawns` | see file | what counts as "rare" |
| `questChapterId`, `installFtbQuestsChapter` | chapter id, true | Quest NPC / FTB integration |

### `config/cobblesafari/zones.json` (world layout; needs a restart, only affects new chunks)

Settings: seed, sea level, rotation, outer radius, border width and warp, hub (radius, ground Y, arrival
and NPC positions, signpost radius) and paths (start radius, width, length, lantern spacing).

Each zone has: `id`, `name`, `description`, `color`, `biome`, `pathBlock`, `bridgeBlock`, and
`terrain` (`style` = rolling | hills | ridged | terraced | flat, `baseHeight`, `amplitude`, `scale`).

### Data pack files (`data/cobblesafari/...`; override them with a normal data pack)

| Path | What |
|---|---|
| `spawn_pool_world/<zone>.json` | **Pokémon per zone**: species, bucket (common/uncommon/rare/ultra-rare), level, weight, conditions (time, rain, sky…) |
| `worldgen/biome/<zone>.json` | vegetation, colours, particles, music |
| `worldgen/noise_settings/safari.json` | surface blocks per zone |
| `structure/hub.nbt` | the hub building; you can replace it with your own Structure Block save named `cobblesafari:hub` |
| `npcs/*.json`, `molang/*.molang` | the two Cobblemon NPCs and what they do |
| `advancement/**` | quest hooks |

Change NPC skins in-game with Cobblemon's `/npcedit`.

## 6. Commands

| Command | Who | What |
|---|---|---|
| `/cobblesafari menu` / `quests` / `time` / `leave` | everyone | Warden screen, quest book, time left, leave early |
| `/cobblesafari admin grant <player> [minutes]` | op | free visit (or extra time if already inside) |
| `/cobblesafari admin addtime <player> <±minutes>` | op | adjust a running session |
| `/cobblesafari admin end <player>` | op | end a session |
| `/cobblesafari admin gate` | op | open the gate screen (testing) |
| `/cobblesafari admin hub` | op | go to the hub without a session |
| `/cobblesafari admin rebuildhub` | op | re-place the hub, signs and NPCs |
| `/cobblesafari admin reload` | op | reload `config.json` |

## 7. Performance notes

- **Terrain:** one 2D height function per column (cached with `cache_2d`). No aquifers, caves,
  carvers, ore veins or vanilla mobs.
- **Paths:** one cheap feature per chunk that only touches its own 16×16 columns.
- **Hub:** built once per world (`hubVersion` in the save data).
- **Runtime:** one pass per second over the players inside the Safari only. Everything else is
  event-driven through Cobblemon and Fabric events.

## 8. Building and testing

```
./gradlew build          # -> build/libs/cobblesafari-1.0.0.jar   (JDK 21)
./gradlew runSelftest    # dev only: in-game tests on a dedicated server with Cobblemon 1.8.1
./gradlew runAutoshot    # dev only: drives a client through the Safari and saves screenshots
```

- Gradle 9.7.1 wrapper, Loom 1.17.21 (`net.fabricmc.fabric-loom-remap`, the newest Loom that runs on
  Java 21), Mojang mappings, Fabric API `0.116.17+1.21.1`, Fabric Loader 0.18.1.
- Cobblemon `com.cobblemon:fabric:1.8.1+1.21.1` is a compile-only dependency (set `cobblemon_version`
  in `gradle.properties` to match your pack). For dev runs, Fabric Language Kotlin, GraalJS and ICU
  are added because Loom doesn't unpack the libraries nested in Cobblemon's jar. The Kotlin Gradle
  plugin is applied only so Loom remaps Cobblemon's Kotlin metadata; the mod has no Kotlin code.
- The `gametest` and `devclient` source sets are dev-only mods and are not part of the released jar.
- `tools/`: `gen_worldgen.py` (biomes and terrain), `gen_hub.py` (hub structure),
  `gen_ftb_chapter.py` (quests; `--ticket <id>`), `gen_textures.py`.

### In-game tests

Minecraft's game-test server doesn't load data-pack dimensions, so `runSelftest` starts a normal
dedicated server on a fresh world, runs the Fabric game tests in `src/gametest` and writes
`build/selftest/selftest-report.txt`. All 12 tests pass with Cobblemon 1.8.1:

| Test | Checks |
|---|---|
| `layoutAndBiomes` | each zone's biome along its centre line; hub and border biomes |
| `zoneTerrainAndPaths` | surface blocks and heights in each zone; the path laid along each zone's centre line |
| `hubSignsAndNpcs` | hub structure, one signpost per zone, the two Cobblemon NPCs |
| `dataLoaded` | NPC classes, MoLang scripts, advancements, stats, biomes and the bundled quest chapter |
| `ticketVisitLifecycle` | pay with a ticket, arrive at the hub with 32 Safari Balls; at 00:00 you're back at the exact spot and the balls are taken back |
| `goldPaymentAndOfflinePause` | pay with gold (refused without it), forged payment packets ignored, the timer stops while offline |
| `academyRules` | Poké Ball refused / Safari Ball accepted, terrain protected, a real Cobblemon battle cancelled, dropped balls stay marked, leaving another way ends the visit, smuggled balls confiscated, players without a session sent home |
| `creativeOnlyPortal` | only creative players can place the portal; walking into it opens the gate screen once |
| `questProgress` | capture and zone-discovery stats and advancements used by the FTB Quests chapter |
| `npcsOpenMenus` | both NPCs: Cobblemon interaction → MoLang script → command → screen or message |
| `pokemonSpawnPerZone` | Cobblemon's `/checkspawn` in each zone lists that zone's species and no overworld ones |
| `edgeFenceAndDeath` | players are pushed back from the outer edge; dying ends the visit |

`runAutoshot` walks a client through the hub and the 8 zones and opens both screens, which is how
the HUD, the menus and the terrain were checked visually.

## To verify in your pack

These parts depend on mods that couldn't be downloaded into the build environment, so the tests
used stand-in items (paper for the ticket, a gold ingot or nugget for gold):

- **Gold payment through Numismatic Overhaul**: the gold coin, the purse and change in other coins.
  This code calls Numismatic through reflection and was checked against its 1.21.1 source.
  If Numismatic isn't found, only the plain item in `gold.item` is accepted.
- **The Safari Ticket** (`academy:safari_ticket`): the server log prints an error at startup if the
  item doesn't exist.
- **The FTB Quests chapter**: it is copied into `config/ftbquests/quests/chapters/` on first launch.
  Check that it shows up, and that the Safari Ranger opens it.
