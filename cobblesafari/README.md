# Cobble Safari Zone

A handcrafted, 8-zone **Safari Zone dimension** for the *Cobblemon Academy 2.0* (2.7.0) modpack
(Minecraft 1.21.1, Fabric). It is inspired by the Academy's public-server Safari, but uses none of its code.

The mod plugs into what the modpack already has. It does **not** add its own balls, tickets,
currency, economy, inventory or quest system.

| Need | Existing system used | How |
|---|---|---|
| Safari Balls | Cobblemon `cobblemon:safari_ball` | 32 handed out at the gate (marked, taken back on exit) |
| Safari Ticket | Academy mod (`academy:safari_ticket_base`) | 1 ticket = 30 min |
| Gold | Numismatic Overhaul `numismatic-overhaul:gold_coin`, purse, or coins worth the same | 1 gold = 30 min |
| Quests | FTB Quests | A "Safari Zone" chapter using FTB's built-in task types |
| Pokémon spawns | Cobblemon spawn pools (`spawn_pool_world`) | One data file per zone, plus one for all zones |
| NPCs | Cobblemon NPC classes and MoLang scripts | Safari Warden and Safari Ranger in the hub |
| Rules | Cobblemon events (`BATTLE_STARTED_PRE`, `THROWN_POKEBALL_HIT`, `POKEMON_CAPTURED`, `ENTITY_SPAWN`) | Event-driven, no per-tick scanning |
| Trees, plants, rocks | Regions Unexplored and Oh The Biomes We've Gone (both in the pack) | Used by id when the world generates; vanilla fallback if a mod is missing |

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

| Layout (zones, water, trails; the bright disc is the volcano) | Hub (top and side view) |
|---|---|
| ![layout](docs/layout.png) | ![hub](docs/hub.png) |

The hub (Safari Lodge) is at `0, 72, 0`. The 8 zones are meandering wedges around it, and a cliff wall rings the edge (radius 768).

| # | Zone | Terrain |
|---|---|---|
| 1 | Grasslands | golden savanna: baobabs, acacias, steppe grass, prairie flowers, boulders |
| 2 | Forest | autumn maple woods: red, orange and silver maples, silver birch, fallen logs, leaf litter, mossy boulders |
| 3 | Wetlands | open marsh: cypresses, willows, mangroves, cattails, duckweed and lilies |
| 4 | Lake | islands and shores: willows, magnolias, jacarandas, cherry trees, reeds, lilies, boardwalk |
| 5 | Canyon | terraced mesas: Joshua trees, saguaros, yuccas, palo verdes, cacti, terracotta boulders |
| 6 | Tundra | snowy ridges: pines, larches, blue spruces, ice spires, snow grass, fallen pines |
| 7 | Volcano | ashen crater: a lava-filled cone, ash vents, basalt columns, lava falls, ashen trees |
| 8 | Jungle | rainforest: kapok and mahogany giants, palms, elephant ears, tropical flowers, bamboo |

Vanilla mobs are disabled in the Safari, and there are no caves or ores. Each zone has its own sky, fog,
water, grass and foliage colours, ambient particles (ash, spores) and music.

### Pokémon

Each zone has its own Pokémon (`spawn_pool_world/<zone>.json`), and a few live in every zone
(`everywhere.json`). Cobblemon first rolls a rarity bucket, then picks a Pokémon of that bucket by weight:

| Common | Uncommon | Rare | Ultra-rare |
|---|---|---|---|
| 94.3 % | 5 % | 0.5 % | 0.2 % |

| Zone (types) | Common | Uncommon | Rare | Ultra-rare |
|---|---|---|---|---|
| Grasslands (grass starters; Normal, Fairy, Psychic, Dark) | Chikorita, Chespin, Rowlet, Eevee, Zorua · Lillipup, Girafarig, Snubbull, Poochyena, Fidough, Spoink | Vaporeon, Jolteon, Flareon, Espeon, Umbreon, Leafeon, Glaceon, Sylveon, Rotom, Heracross | Gardevoir, Snorlax | Axew, Bagon, Togekiss, Dusknoir, Kingambit, Celebi, Shaymin, Iron Leaves, Slither Wing |
| Forest (Bug, Fire, Grass, Fighting) | Charmander, Chimchar, Tepig, Fuecoco, Bulbasaur, Turtwig, Grookey, Sprigatito · Caterpie, Weedle, Venonat, Paras, Pineco, Mankey | Kangaskhan, Pinsir | Scyther | Mew, Iron Valiant, Brute Bonnet, Victini, Hoopa, Iron Moth, Jangmo-o, Armarouge |
| Wetlands (Ghost, Poison, Water) | Treecko, Snivy, Litten, Tepig · Gastly, Wooper, Croagunk, Shellos, Grimer, Shuppet | Grovyle, Haunter, Mimikyu | Gengar, Sceptile | Deoxys, Marshadow, Pecharunt, Spiritomb, Deino, Dreepy, Goomy |
| Lake (water starters, lake giants) | Squirtle, Mudkip, Froakie, Popplio, Sobble · Magikarp, Goldeen, Psyduck, Marill, Wailmer | Lapras, Gyarados | Wailord, Milotic | Keldeo, Volcanion, Walking Wake, Jirachi, Manaphy, Phione, Milotic |
| Canyon and Volcano (Ground, Rock, Fire, Steel) | Torchic, Scorbunny, Larvesta · Slugma, Numel, Geodude, Sandshrew, Cubone, Aron, Rolycoly, Trapinch | Combusken, Onix | Tyranitar, Aerodactyl, Blaziken | Arceus, Diancie, Genesect, Gible, Beldum, Magcargo, Blacephalon, Gholdengo |
| Tundra (Ice, Fighting, Electric) | Shinx, Elekid · Swinub, Snorunt, Cubchoo, Spheal, Crabrawler, Electrike, Meditite | Riolu, Luxio, Piloswine, Sneasel | Luxray, Mamoswine, Absol | Lucario, Dragonite, Magearna, Meltan, Zeraora, Frigibax, Archaludon, Ursaluna |
| Jungle (Fairy, Psychic, Fire) | Fennekin, Cyndaquil, Ralts · Clefairy, Swirlix, Spritzee, Hatenna, Espurr, Litleo | Kirlia, Morelull | Gardevoir, Sylveon | Victini, Scream Tail, Raging Bolt |
| Every zone | Chansey, Ditto, Rotom | | | Blissey, Happiny |

- Common Pokémon before the `·` are the zone's featured ones (weight 6–10). The ones after it are other
  Pokémon of the zone's types, with a lower weight (3–4), so the zone has more variety.
- Magikarp, Goldeen, Gyarados, Milotic, Manaphy and Phione spawn in the lake's water; Wailmer, Lapras and
  Wailord on its surface. Everything else spawns on land, in the open.
- Levels go from 5–15 for the starters to 50–70 for the legendaries.
- Several legendary, mythical and paradox Pokémon aren't implemented by Cobblemon 1.8.1 itself; Cobblemon
  Academy 2.7.0 provides them with its CCC datapack.
- Rare and ultra-rare Pokémon are announced in chat when they spawn, count for the rare quests
  (`rarePokemon` in `config.json`) and each has a capture advancement.

To change them, edit the tables in `tools/gen_spawns.py` and run it. It rewrites the spawn pools and the
capture advancements, and prints the matching `rarePokemon` list.

### Trails

Each zone has a trail from the hub to its far end (about 600 blocks). The trails are routed once for the
layout: they follow valleys, avoid steep climbs (tight switchbacks become cut passes), stay well inside
their zone, cross water on boardwalks and lava on footbridges. The terrain is graded along them, so a
trail never needs more than a one-block step. Lantern posts in each zone's style mark the way, and trees,
rocks and other decorations keep clear of them.

### The volcano

The Volcano zone has a landmark cone about 95 blocks high with a lava lake in its crater
(`terrain.peak` in `zones.json`).

### Modpack decorations

Trees, shrubs, flowers, grasses, rocks, fallen logs, reeds, lilies and volcanic features come from
**Regions Unexplored** (0.5.6.1) and **Oh The Biomes We've Gone** (2.4.x), which are both in Cobblemon
Academy 2.0. The Safari uses them by id while the world generates (`cobblesafari:mod_feature`), so the
mod has no hard dependency on them: when one is missing, vanilla trees and plants are used instead.
Every id was checked against those exact versions. At startup the server log reports what it found:

```
Safari decorations from regions_unexplored: 103/103 found
Safari decorations from biomeswevegone: 61/61 found
```


### Screenshots

Taken in-game by `./gradlew runAutoshot` with Cobblemon 1.8.1. Regions Unexplored and Oh The Biomes We've
Gone couldn't be downloaded into the build environment, so these show the **vanilla fallback** trees and
plants; in the modpack the zones use the mods' instead.

| | | |
|---|---|---|
| ![Arrival in the Safari Lodge](docs/screenshots/hub_arrival.jpg) Arrival in the Lodge | ![The hub from above](docs/screenshots/hub_from_above.jpg) The hub and its 8 trails | ![Gate screen](docs/screenshots/gate_screen.jpg) Gate: ticket or Gold |
| ![Grasslands trail](docs/screenshots/trail_grasslands.jpg) Grasslands | ![Forest trail](docs/screenshots/trail_forest.jpg) Forest (timber steps) | ![Wetlands trail](docs/screenshots/trail_wetlands.jpg) Wetlands |
| ![Lake boardwalk](docs/screenshots/trail_lake.jpg) Lake boardwalk | ![Canyon trail](docs/screenshots/trail_canyon.jpg) Canyon | ![Tundra trail](docs/screenshots/trail_tundra.jpg) Tundra (timber steps) |
| ![Volcano trail](docs/screenshots/trail_volcano.jpg) Volcano | ![The volcano's crater](docs/screenshots/volcano_peak.jpg) The volcano's crater | ![Jungle trail](docs/screenshots/trail_jungle.jpg) Jungle |
| ![Safari Warden](docs/screenshots/warden_screen.jpg) Safari Warden screen | ![Last minute](docs/screenshots/hud_last_minute.jpg) Last minute: red timer, rare-spawn announcement | ![The lake](docs/screenshots/zone_lake.jpg) The lake from above |

## 3. How a visit works

1. **Safari Portal.** An admin places it in Creative mode; survival players cannot break it. Walking into
   it (or right-clicking it) opens the gate screen.
2. **Pay** with 1 Safari Ticket **or** 1 Gold. Gold is taken in this order:
   1. a gold coin item;
   2. the Numismatic purse;
   3. any Numismatic coins worth the same (change is given back).
3. You arrive in the Lodge with **32 Safari Balls**. These are marked "Safari Zone issue": they are taken back when you
   leave, and one that is somehow carried out (for example in a backpack) is confiscated if it's used outside.
   - The **Safari Warden** NPC shows your time left, discoveries, catches and quests. Choose **Extend** to pay the regular price for more time without leaving your current position or getting extra balls.
   - The **Safari Ranger** NPC opens the Safari chapter in FTB Quests.
4. **HUD** (timer, progress bar, zone, balls in your inventory and catches this visit). Warnings at 10, 5 and 2 minutes, 60 and 30
   seconds, then a 10…1 countdown title.
5. **At 00:00** you are sent back to the exact place you entered from. The issued balls are removed,
   the session is cleared, the HUD is hidden and you get a summary of your captures, rare catches, shinies and new zones.
6. **Disconnecting pauses the timer.** It resumes when you log back in, inside the Safari.
   Leaving the Safari by any other means (death, `/tp`, another portal) ends the visit.

### Timer design (server-authoritative)

- Sessions are stored in the world save (`data/cobblesafari.dat`). Each one records the player, start
  time, **remaining** milliseconds, total, return dimension and position, and which warnings were sent.
- The clock only runs while the player is online. Each step counts at most 2 seconds of wall time,
  so a paused singleplayer game or a lag spike doesn't eat time.
- The server does its work once per second, and **only for players in the Safari dimension**.
  Everything else is handled by events: join, disconnect, respawn and dimension change.
- The client displays the time. The server re-sends it every 15 s and on warnings, captures and zone changes.
- Keep the client and server on the same mod version. Version 1.1 updates the network messages and reads existing 1.0 visit saves. English and French are included. Set `showCounters` to false in `client.json` for the compact HUD.

## 4. Quests (FTB Quests)

On first launch the chapter `safari_zone.snbt` is copied into `config/ftbquests/quests/chapters/`.
The installer preserves chapters customized by the modpack or in FTB's editor. It upgrades an
unchanged copy of an earlier bundled chapter with a backup at
`config/cobblesafari/safari_zone.snbt.bak`. Set `installFtbQuestsChapter` to false to disable installation.
When the configured ticket is unavailable, the bundled chapter uses the configured gold item for
ticket rewards if gold payments are enabled and the item exists. Customized chapters keep their rewards.

It has 26 quests:

- **Welcome to the Safari**
- **Explorer** quests for each of the 8 zones
- **Legend** catches, one rare Pokémon per zone (Snorlax, Scyther, Gengar, Milotic, Aerodactyl, Absol, Tyranitar, Sylveon)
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

Every rare and ultra-rare species has a capture advancement, so a quest can ask for any of them. For another
species, copy one of the files in `data/cobblesafari/advancement/capture/` and change `species`. The `cobblesafari:safari_capture` trigger takes the optional conditions
`species`, `zone`, `rare` and `shiny`.

## 5. Configuration

### `config/cobblesafari/config.json` (gameplay; reload with `/cobblesafari admin reload`)

| Key | Default | Meaning |
|---|---|---|
| `sessionDurationMinutes` | 30 | length of a visit |
| `allowTimeExtension` | true | let visitors pay the same price for extra time during an active visit |
| `ticket.item` / `cost` / `enabled` | `academy:safari_ticket_base` / 1 / true | Safari Ticket payment |
| `gold.item` / `cost` / `usePurse` / `acceptEquivalentCoins` | `numismatic-overhaul:gold_coin` / 1 / true / true | Gold payment |
| `safariBalls.issuedOnEntry` / `removeIssuedOnExit` / `allowedBalls` | 32 / true / `[cobblemon:safari_ball]` | balls handed out, and which balls work inside |
| `rules.onlySafariBalls` / `blockBattles` / `protectTerrain` / `creativeBypass` | true | Academy rules |
| `warningSeconds` | 600, 300, 120, 60, 30, 10…1 | warnings |
| `rarePokemon`, `shinyCountsAsRare`, `announceRareSpawns` | the rare and ultra-rare spawns, true, true | what counts as "rare" |
| `questChapterId`, `installFtbQuestsChapter` | chapter id, true | Quest NPC / FTB integration |
| `configVersion`, `ftbQuestsChapterVersion` | set by the mod | an older file is updated on load: `rarePokemon` is reset to the new spawn pools' list (the old list is logged), and the old ticket id `academy:safari_ticket` becomes `academy:safari_ticket_base` |

### `config/cobblesafari/zones.json` (world layout; needs a restart, only affects new chunks)

Settings: seed, sea level, rotation, outer radius, border width and warp, hub (radius, ground Y, arrival
and NPC positions, signpost radius) and paths (start radius, width, length, lantern spacing).

Each zone has: `id`, `name`, `description`, `color`, `biome`, `pathBlock`, `bridgeBlock`, `postBlock`,
`lanternBlock`, and `terrain` (`style` = rolling | hills | ridged | terraced | flat, `baseHeight`, `amplitude`,
`scale`, and an optional `peak`: distance, height, radius, crater radius/depth, lava depth).

### Data pack files (`data/cobblesafari/...`; override them with a normal data pack)

| Path | What |
|---|---|
| `spawn_pool_world/<zone>.json`, `everywhere.json` | **Pokémon per zone** (generated by `tools/gen_spawns.py`): species, bucket (common/uncommon/rare/ultra-rare), level, weight, conditions (time, rain, sky…) |
| `worldgen/biome/<zone>.json` | vegetation, colours, particles, music |
| `worldgen/configured_feature/<zone>_*.json` | zone decorations (`cobblesafari:mod_feature`): weighted `options` (modpack features), vanilla `fallback`, `ground`, `water` (dry, rooted, surface, any) and `trail_clearance`; the density is in the matching `placed_feature` file |
| `worldgen/noise_settings/safari.json` | surface blocks per zone |
| `structure/hub.nbt` | the hub building; you can replace it with your own Structure Block save named `cobblesafari:hub` |
| `npcs/*.json`, `molang/*.molang` | the two Cobblemon NPCs and what they do |
| `advancement/**` | quest hooks |

Change NPC skins in-game with Cobblemon's `/npcedit`.

## 6. Commands

| Command | Who | What |
|---|---|---|
| `/cobblesafari menu` / `quests` / `time` / `leave` | everyone | Warden screen, quest book, time left, leave early |
| `/cobblesafari extend` | visitors | open the payment screen for extra time |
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
- **Trails:** routed once when the server starts (about 0.3 s), then looked up through a spatial hash:
  a handful of distance checks per column. The trail feature only touches its own chunk.
- **Decorations:** modpack features are looked up by id once and cached; nothing runs after generation.
- **Hub:** built once per world (`hubVersion` in the save data).
- **Runtime:** one pass per second over the players inside the Safari only. Everything else is
  event-driven through Cobblemon and Fabric events.

## 8. Building and testing

See the [French validation report and 1.1 screenshots](docs/VALIDATION-FR.md) for the local integration checks and their limits.

```
./gradlew build          # -> build/libs/cobblesafari-1.1.0.jar   (JDK 21)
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
- `tools/`: `gen_worldgen.py` (biomes and terrain), `gen_spawns.py` (Pokémon), `gen_hub.py` (hub structure),
  `gen_ftb_chapter.py` (quests; `--ticket <id>`), `gen_textures.py`.

### In-game tests

Minecraft's game-test server doesn't load data-pack dimensions, so `runSelftest` starts a normal
dedicated server on a fresh world, runs the Fabric game tests in `src/gametest` and writes
`build/selftest/selftest-report.txt`. The task fails if the report is missing or tests fail. The test
server needs a valid `build/selftest/eula.txt` and can be bound to localhost with `server-ip=127.0.0.1`
in its `server.properties`. The 15 tests cover the following behaviors.

| Test | Checks |
|---|---|
| `layoutAndBiomes` | each zone's biome along its centre line; hub and border biomes |
| `zoneTerrainAndPaths` | surface blocks and heights in each zone; the trail laid near each zone's centre line |
| `trailsWalkable` | walks every trail block by block in the generated world: always on the trail block, never a step over one block |
| `hubSignsAndNpcs` | hub structure, one signpost per zone, the two Cobblemon NPCs |
| `dataLoaded` | NPC classes, MoLang scripts, advancements, stats, biomes and the bundled quest chapter |
| `ticketVisitLifecycle` | pay with a ticket, arrive at the hub with 32 Safari Balls; at 00:00 you're back at the exact spot and the balls are taken back |
| `extendVisitAndResume` | a single payment adds time without moving the visitor or granting more balls, the summary survives saving, old offers expire |
| `inventoryAndTimerGuards` | full inventory before payment and logout in the final second |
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

The standard self-test uses paper and gold ingots as stand-ins and vanilla decorations. To exercise
production integrations, place the matching Fabric API, Fabric GameTest API, Fabric Language Kotlin,
Cobblemon, optional integration mods and their dependencies in `build/pack-test/mods` and run
`./gradlew runPackSelftest`. The test jar is built separately and stays in `build/pack-test`.

- **Gold payment through Numismatic Overhaul**: the gold coin, the purse and change in other coins.
  This code calls Numismatic through reflection and was checked against its 1.21.1 source.
  If Numismatic isn't found, only the plain item in `gold.item` is accepted.
- **The Safari Ticket** (`academy:safari_ticket_base`) also supports packs with the alternative
  `academy:safari_ticket` item and a `base` value in the `academy:safari_ticket_entry` component.
  Without a ticket provider the server logs the missing item and gold payments remain available.
- **The FTB Quests chapter**: it is copied into `config/ftbquests/quests/chapters/` on first launch, and
  again (with a backup) after an update if the installed copy is unchanged.
  Check that it shows up, and that the Safari Ranger opens it.
- **Modpack decorations**: the server log should say `Safari decorations from regions_unexplored: 103/103 found`
  and the same for `biomeswevegone`. Ids were checked against Regions Unexplored 0.5.6.1 and Oh The Biomes
  We've Gone 2.4.0–2.4.8; a different version may rename a few (the log lists them, and they fall back to vanilla).
- **Pokémon from the CCC datapack**: the legendary, mythical and paradox Pokémon that Cobblemon 1.8.1
  doesn't implement come from the pack. `/checkspawn ultra-rare` in a zone should list them (Arceus in the
  Canyon or the Volcano, Iron Valiant in the Forest...).
