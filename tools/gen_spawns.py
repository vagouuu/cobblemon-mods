#!/usr/bin/env python3
"""Generates the Safari's Cobblemon spawn pools (data/cobblesafari/spawn_pool_world/*.json).

Run from the repository root:  python3 tools/gen_spawns.py
Edit the tables below, then re-run. Each zone gets its own file (Volcano and Canyon share a table);
EVERYWHERE adds generic Pokémon to every zone.

Also writes a hidden capture advancement (data/cobblesafari/advancement/capture/<species>.json) for every
rare and ultra-rare species, for FTB Quests tasks, and prints the species to put in SafariConfig.rarePokemon.

Buckets use Cobblemon's spawn rarity: common 94.3 %, uncommon 5 %, rare 0.5 %, ultra-rare 0.2 %.
Within a bucket, Pokémon are picked by weight (all the files of a zone together).

Featured Pokémon of each zone come from the pack design; the extra commons are Pokémon of the zone's
types so the zone doesn't feel empty. Several legendaries, mythicals and paradox Pokémon have no model
in Cobblemon 1.8.1 itself: Cobblemon Academy 2.7.0 provides them (CCC datapack).
"""
import json
import os

OUT = os.path.join("src", "main", "resources", "data", "cobblesafari", "spawn_pool_world")
ADVANCEMENTS = os.path.join("src", "main", "resources", "data", "cobblesafari", "advancement", "capture")
# Cobblemon 1.8 spawnable position types: on land, under water, on the water surface
LAND, WATER, SURFACE = "grounded", "submerged", "surface"

# (species, bucket, level range, weight, position type)
C, U, R, UR = "common", "uncommon", "rare", "ultra-rare"


def p(species, bucket, level, weight, position=LAND):
    return species, bucket, level, weight, position


# Ground, Rock, Fire, Steel
VOLCANO_CANYON = [
    p("torchic", C, "5-15", 10), p("scorbunny", C, "5-15", 10), p("larvesta", C, "10-20", 6),
    p("slugma", C, "12-22", 3), p("numel", C, "12-22", 3), p("geodude", C, "10-20", 3), p("sandshrew", C, "10-20", 3),
    p("cubone", C, "10-20", 3), p("aron", C, "10-20", 3), p("rolycoly", C, "10-20", 3), p("trapinch", C, "10-20", 3),
    p("combusken", U, "18-30", 4), p("onix", U, "20-30", 3),
    p("tyranitar", R, "40-50", 3), p("aerodactyl", R, "30-40", 3), p("blaziken", R, "36-46", 3),
    p("arceus", UR, "55-70", 1), p("diancie", UR, "50-60", 1), p("genesect", UR, "50-60", 1), p("gible", UR, "10-20", 1),
    p("beldum", UR, "10-20", 1), p("magcargo", UR, "30-40", 1), p("blacephalon", UR, "50-60", 1),
    p("gholdengo", UR, "45-55", 1),
]

# Ghost, Poison, Water
WETLANDS = [
    p("treecko", C, "5-15", 10), p("snivy", C, "5-15", 10), p("litten", C, "5-15", 10), p("tepig", C, "5-15", 8),
    p("gastly", C, "10-20", 4), p("wooper", C, "10-20", 3), p("croagunk", C, "12-22", 3), p("shellos", C, "10-20", 3),
    p("grimer", C, "12-22", 3), p("shuppet", C, "12-22", 3),
    p("grovyle", U, "18-30", 3), p("haunter", U, "22-32", 3), p("mimikyu", U, "20-30", 4),
    p("gengar", R, "34-44", 4), p("sceptile", R, "36-46", 3),
    p("deoxys", UR, "50-65", 1), p("marshadow", UR, "50-60", 1), p("pecharunt", UR, "50-60", 1),
    p("spiritomb", UR, "30-40", 1), p("deino", UR, "10-20", 1), p("dreepy", UR, "10-20", 1), p("goomy", UR, "10-20", 1),
]

# Grass starters; Normal, Fairy, Psychic, Dark
GRASSLANDS = [
    p("chikorita", C, "5-15", 10), p("chespin", C, "5-15", 10), p("rowlet", C, "5-15", 10),
    p("eevee", C, "8-18", 10), p("zorua", C, "10-20", 8),
    p("lillipup", C, "8-18", 3), p("girafarig", C, "14-24", 3), p("snubbull", C, "10-20", 3),
    p("poochyena", C, "10-20", 3), p("fidough", C, "8-18", 3), p("spoink", C, "10-20", 3),
    p("vaporeon", U, "20-30", 2), p("jolteon", U, "20-30", 2), p("flareon", U, "20-30", 2), p("espeon", U, "20-30", 2),
    p("umbreon", U, "20-30", 2), p("leafeon", U, "20-30", 2), p("glaceon", U, "20-30", 2), p("sylveon", U, "20-30", 2),
    p("rotom", U, "20-30", 4), p("heracross", U, "22-32", 4),
    p("gardevoir", R, "30-40", 3), p("snorlax", R, "30-40", 3),
    p("axew", UR, "10-20", 1), p("bagon", UR, "10-20", 1), p("togekiss", UR, "35-45", 1), p("dusknoir", UR, "38-48", 1),
    p("kingambit", UR, "45-55", 1), p("celebi", UR, "50-60", 1), p("shaymin", UR, "50-60", 1),
    p("ironleaves", UR, "50-60", 1), p("slitherwing", UR, "50-60", 1),
]

# Bug, Fire, Grass, Fighting
FOREST = [
    p("charmander", C, "5-15", 10), p("chimchar", C, "5-15", 10), p("fuecoco", C, "5-15", 10), p("tepig", C, "5-15", 8),
    p("bulbasaur", C, "5-15", 10), p("turtwig", C, "5-15", 10), p("grookey", C, "5-15", 10), p("sprigatito", C, "5-15", 10),
    p("caterpie", C, "8-18", 3), p("weedle", C, "8-18", 3), p("venonat", C, "10-20", 3), p("paras", C, "10-20", 3),
    p("pineco", C, "10-20", 3), p("mankey", C, "10-20", 3),
    p("kangaskhan", U, "25-35", 4), p("pinsir", U, "22-32", 3),
    p("scyther", R, "25-35", 4),
    p("mew", UR, "50-60", 1), p("ironvaliant", UR, "50-60", 1), p("brutebonnet", UR, "50-60", 1),
    p("victini", UR, "50-60", 1), p("hoopa", UR, "50-60", 1), p("ironmoth", UR, "50-60", 1),
    p("jangmoo", UR, "10-20", 1), p("armarouge", UR, "35-45", 1),
]

# Ice, Fighting, Electric
TUNDRA = [
    p("shinx", C, "8-18", 10), p("elekid", C, "8-18", 8),
    p("swinub", C, "10-20", 4), p("snorunt", C, "10-20", 3), p("cubchoo", C, "10-20", 3), p("spheal", C, "10-20", 3),
    p("crabrawler", C, "12-22", 3), p("electrike", C, "10-20", 3), p("meditite", C, "10-20", 3),
    p("riolu", U, "15-25", 4), p("luxio", U, "20-30", 4), p("piloswine", U, "22-32", 4), p("sneasel", U, "20-30", 3),
    p("luxray", R, "30-40", 3), p("mamoswine", R, "34-44", 3), p("absol", R, "25-35", 3),
    p("lucario", UR, "30-40", 1), p("dragonite", UR, "50-60", 1), p("magearna", UR, "50-60", 1), p("meltan", UR, "10-20", 1),
    p("zeraora", UR, "50-60", 1), p("frigibax", UR, "10-20", 1), p("archaludon", UR, "50-60", 1),
    p("ursaluna", UR, "45-55", 1),
]

# Fairy, Psychic, Fire
JUNGLE = [
    p("fennekin", C, "5-15", 10), p("cyndaquil", C, "5-15", 10), p("ralts", C, "8-18", 10),
    p("clefairy", C, "10-20", 3), p("swirlix", C, "10-20", 3), p("spritzee", C, "10-20", 3), p("hatenna", C, "10-20", 3),
    p("espurr", C, "10-20", 3), p("litleo", C, "10-20", 3),
    p("kirlia", U, "20-30", 4), p("morelull", U, "15-25", 3),
    p("gardevoir", R, "30-40", 3), p("sylveon", R, "25-35", 3),
    p("victini", UR, "50-60", 1), p("screamtail", UR, "50-60", 1), p("ragingbolt", UR, "55-65", 1),
]

# Water starters and lake giants
LAKE = [
    p("squirtle", C, "5-15", 10), p("mudkip", C, "5-15", 10), p("froakie", C, "5-15", 10), p("popplio", C, "5-15", 10),
    p("sobble", C, "5-15", 10),
    p("magikarp", C, "5-20", 4, WATER), p("goldeen", C, "10-22", 3, WATER), p("psyduck", C, "12-22", 3),
    p("marill", C, "10-20", 3), p("wailmer", C, "15-25", 3, SURFACE),
    p("lapras", U, "25-35", 3, SURFACE), p("gyarados", U, "25-35", 3, WATER),
    p("wailord", R, "35-45", 3, SURFACE), p("milotic", R, "30-40", 3, WATER),
    p("keldeo", UR, "50-60", 1), p("volcanion", UR, "50-60", 1), p("walkingwake", UR, "50-60", 1),
    p("jirachi", UR, "50-60", 1), p("manaphy", UR, "40-50", 1, WATER), p("phione", UR, "30-40", 1, WATER),
    p("milotic", UR, "35-45", 1, WATER),
]

# Every zone
EVERYWHERE = [
    p("chansey", C, "20-30", 2), p("ditto", C, "15-30", 2), p("rotom", C, "20-30", 2),
    p("blissey", UR, "35-45", 1), p("happiny", UR, "5-12", 1),
]

ZONES = {
    "grasslands": GRASSLANDS, "forest": FOREST, "wetlands": WETLANDS, "lake": LAKE,
    "canyon": VOLCANO_CANYON, "tundra": TUNDRA, "volcano": VOLCANO_CANYON, "jungle": JUNGLE,
}


def entries(pool_id, table, biomes):
    out = []
    seen = set()
    for species, bucket, level, weight, position in table:
        entry_id = f"cobblesafari-{pool_id}-{species}"
        if entry_id in seen:  # the same species in two buckets (e.g. Milotic)
            entry_id += "-" + bucket.replace("-", "")
        seen.add(entry_id)
        entry = {"id": entry_id, "pokemon": species, "type": "pokemon", "spawnablePositionType": position,
                 "bucket": bucket, "level": level, "weight": weight, "condition": {"biomes": biomes}}
        if position == LAND:
            entry["condition"]["minSkyLight"] = 8
        else:
            entry["presets"] = ["water"]
        out.append(entry)
    return out


def write_json(folder, name, value):
    os.makedirs(folder, exist_ok=True)
    with open(os.path.join(folder, name + ".json"), "w") as f:
        json.dump(value, f, indent=2)
        f.write("\n")


def write(name, spawns):
    write_json(OUT, name, {"enabled": True, "neededInstalledMods": [], "neededUninstalledMods": [], "spawns": spawns})


for zone, table in ZONES.items():
    write(zone, entries(zone, table, [f"cobblesafari:{zone}"]))
write("everywhere", entries("everywhere", EVERYWHERE, [f"cobblesafari:{z}" for z in ZONES]))

rare = sorted({s for t in list(ZONES.values()) + [EVERYWHERE] for s, b, *_ in t if b in (R, UR)})
for species in rare:
    write_json(ADVANCEMENTS, species, {"criteria": {"done": {
        "trigger": "cobblesafari:safari_capture", "conditions": {"species": species}}}})
print(f"wrote {len(ZONES) + 1} spawn pools to {OUT} and {len(rare)} capture advancements to {ADVANCEMENTS}")
print("rare + ultra-rare species (SafariConfig.rarePokemon):")
print(", ".join(f'"{s}"' for s in rare))
