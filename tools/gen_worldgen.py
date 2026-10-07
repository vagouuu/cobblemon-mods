#!/usr/bin/env python3
"""Generates the Safari dimension's worldgen data pack files.

Run from the repository root:  python3 tools/gen_worldgen.py
Outputs to src/main/resources/data/cobblesafari/. Re-run after editing the tables below.
(Spawn pools, NPCs and advancements are NOT generated here; edit those JSON files directly.)
"""
import json
import os

NS = "cobblesafari"
OUT = os.path.join("src", "main", "resources", "data", NS)
SEA_LEVEL = 63
MIN_Y = -32
HEIGHT = 320


def write(rel, obj):
    path = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


# --------------------------------------------------------------------------- features
# Global order of placed features per generation step. Every biome uses a subset of these
# lists in this order, which guarantees there is no "feature order cycle".
STEP_ORDER = {
    1: ["minecraft:lake_lava_surface"],
    2: [f"{NS}:zone_path", "minecraft:forest_rock"],
    6: ["minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel", "minecraft:ore_magma"],
    8: ["minecraft:spring_water", "minecraft:spring_lava"],
    9: [
        "minecraft:small_basalt_columns", "minecraft:glow_lichen",
        f"{NS}:trees_mangrove_sparse", "minecraft:trees_swamp", "minecraft:trees_water",
        "minecraft:bamboo_light", "minecraft:trees_jungle", "minecraft:trees_birch_and_oak",
        "minecraft:trees_savanna", "minecraft:trees_snowy", "minecraft:trees_grove", "minecraft:trees_badlands",
        "minecraft:trees_meadow", "minecraft:ice_spike", "minecraft:ice_patch",
        "minecraft:flower_warm", "minecraft:flower_swamp", "minecraft:forest_flowers", "minecraft:flower_default",
        "minecraft:flower_plains", "minecraft:flower_meadow",
        "minecraft:patch_tall_grass_2", "minecraft:patch_tall_grass", "minecraft:patch_grass_savanna",
        "minecraft:patch_grass_forest", "minecraft:patch_grass_normal", "minecraft:patch_grass_jungle",
        "minecraft:patch_grass_taiga_2", "minecraft:patch_large_fern", "minecraft:patch_berry_common",
        "minecraft:patch_dead_bush_2", "minecraft:patch_dead_bush", "minecraft:patch_cactus_desert",
        "minecraft:patch_waterlily", "minecraft:brown_mushroom_swamp", "minecraft:red_mushroom_swamp",
        "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal",
        "minecraft:patch_sugar_cane_swamp", "minecraft:patch_sugar_cane_desert", "minecraft:patch_sugar_cane",
        "minecraft:patch_melon", "minecraft:patch_pumpkin", "minecraft:vines",
        "minecraft:seagrass_swamp", "minecraft:seagrass_river",
    ],
    10: [f"{NS}:zone_path_cleanup", "minecraft:freeze_top_layer"],
}


def features(*names):
    chosen = set(names)
    if PATH in chosen:
        chosen.add(CLEANUP)
    for n in names:
        if not any(n in lst for lst in STEP_ORDER.values()):
            raise SystemExit(f"feature {n} missing from STEP_ORDER")
    steps = []
    for step in range(11):
        steps.append([f for f in STEP_ORDER.get(step, []) if f in chosen])
    return steps


PATH = f"{NS}:zone_path"
CLEANUP = f"{NS}:zone_path_cleanup"
FREEZE = "minecraft:freeze_top_layer"


def biome(name, *, temperature, downfall, precipitation, sky, fog, water, water_fog, grass=None,
          foliage=None, grass_modifier=None, particle=None, music=None, feats=()):
    effects = {
        "sky_color": sky,
        "fog_color": fog,
        "water_color": water,
        "water_fog_color": water_fog,
        "mood_sound": {"sound": "minecraft:ambient.cave", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0},
    }
    if grass is not None:
        effects["grass_color"] = grass
    if foliage is not None:
        effects["foliage_color"] = foliage
    if grass_modifier:
        effects["grass_color_modifier"] = grass_modifier
    if particle:
        effects["particle"] = {"options": {"type": particle[0]}, "probability": particle[1]}
    if music:
        effects["music"] = {"sound": music, "min_delay": 12000, "max_delay": 24000, "replace_current_music": False}
    write(f"worldgen/biome/{name}.json", {
        "has_precipitation": precipitation,
        "temperature": temperature,
        "downfall": downfall,
        "effects": effects,
        # Vanilla mobs are disabled: the Safari is for Pokémon (spawned by Cobblemon).
        "spawners": {k: [] for k in ["monster", "creature", "ambient", "axolotls", "underground_water_creature",
                                     "water_creature", "water_ambient", "misc"]},
        "spawn_costs": {},
        "carvers": {},
        "features": features(*feats),
    })


# --------------------------------------------------------------------------- biomes
biome("safari_hub", temperature=0.8, downfall=0.4, precipitation=True,
      sky=0x78A7FF, fog=0xC0D8FF, water=0x3F76E4, water_fog=0x050533, grass=0x7FC45A, foliage=0x5DB040,
      music="minecraft:music.overworld.meadow",
      feats=[PATH, "minecraft:flower_meadow", "minecraft:patch_grass_normal", FREEZE])

biome("grasslands", temperature=1.2, downfall=0.1, precipitation=False,
      sky=0x6EB1FF, fog=0xD8E6F0, water=0x44AFF5, water_fog=0x050533, grass=0xBFB755, foliage=0xAEA42A,
      music="minecraft:music.overworld.meadow",
      feats=[PATH, "minecraft:trees_savanna", "minecraft:flower_plains", "minecraft:patch_tall_grass_2",
             "minecraft:patch_grass_savanna", "minecraft:patch_pumpkin", FREEZE])

biome("forest", temperature=0.7, downfall=0.8, precipitation=True,
      sky=0x79A6FF, fog=0xC0D8FF, water=0x3F76E4, water_fog=0x050533, grass=0x59AE30, foliage=0x4E9F24,
      music="minecraft:music.overworld.forest",
      feats=[PATH, "minecraft:forest_rock", "minecraft:spring_water", "minecraft:trees_birch_and_oak",
             "minecraft:forest_flowers", "minecraft:flower_default", "minecraft:patch_grass_forest",
             "minecraft:patch_large_fern", "minecraft:patch_berry_common", "minecraft:brown_mushroom_normal",
             "minecraft:red_mushroom_normal", FREEZE])

biome("wetlands", temperature=0.8, downfall=0.9, precipitation=True,
      sky=0x7BA4B0, fog=0xA9B8B0, water=0x617B64, water_fog=0x232317, grass=0x6A7039, foliage=0x6A7039,
      grass_modifier="swamp", particle=("minecraft:spore_blossom_air", 0.004),
      music="minecraft:music.overworld.swamp",
      feats=[PATH, "minecraft:disk_clay", "minecraft:glow_lichen", f"{NS}:trees_mangrove_sparse",
             "minecraft:trees_swamp", "minecraft:flower_swamp", "minecraft:patch_grass_normal",
             "minecraft:patch_waterlily", "minecraft:brown_mushroom_swamp", "minecraft:red_mushroom_swamp",
             "minecraft:patch_sugar_cane_swamp", "minecraft:seagrass_swamp", FREEZE])

biome("lake", temperature=0.6, downfall=0.6, precipitation=True,
      sky=0x7FB8FF, fog=0xC8E0FF, water=0x3D9BE9, water_fog=0x0A3A66, grass=0x6BC05A, foliage=0x5AAE3F,
      music="minecraft:music.overworld.lush_caves",
      feats=[PATH, "minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel", "minecraft:trees_water",
             "minecraft:flower_default", "minecraft:patch_grass_normal", "minecraft:patch_waterlily",
             "minecraft:patch_sugar_cane", "minecraft:seagrass_river", FREEZE])

biome("canyon", temperature=2.0, downfall=0.0, precipitation=False,
      sky=0x9EC4FF, fog=0xF2D9B0, water=0x32A598, water_fog=0x050533, grass=0x90814D, foliage=0x9E814D,
      music="minecraft:music.overworld.badlands",
      feats=[PATH, "minecraft:trees_badlands", "minecraft:patch_dead_bush_2", "minecraft:patch_cactus_desert",
             "minecraft:patch_sugar_cane_desert", FREEZE])

biome("tundra", temperature=-0.5, downfall=0.5, precipitation=True,
      sky=0x839EFF, fog=0xDDE8F5, water=0x3D57D6, water_fog=0x050533, grass=0x80B497, foliage=0x60A17B,
      particle=("minecraft:white_ash", 0.002),
      music="minecraft:music.overworld.snowy_slopes",
      feats=[PATH, "minecraft:spring_water", "minecraft:trees_snowy", "minecraft:trees_grove",
             "minecraft:ice_spike", "minecraft:patch_grass_taiga_2", "minecraft:patch_large_fern", FREEZE])

biome("volcano", temperature=2.0, downfall=0.0, precipitation=False,
      sky=0x8C5A4A, fog=0x5C3A2E, water=0x4A6B6B, water_fog=0x1A1A1A, grass=0x8A7A4A, foliage=0x7A6A3A,
      particle=("minecraft:white_ash", 0.03),
      music="minecraft:music.nether.basalt_deltas",
      feats=["minecraft:lake_lava_surface", PATH, "minecraft:ore_magma", "minecraft:spring_lava",
             "minecraft:small_basalt_columns", "minecraft:patch_dead_bush", FREEZE])

biome("jungle", temperature=0.95, downfall=0.9, precipitation=True,
      sky=0x77A8FF, fog=0xB8D8C8, water=0x3BB8A8, water_fog=0x05332B, grass=0x45C33A, foliage=0x30BB0B,
      particle=("minecraft:spore_blossom_air", 0.003),
      music="minecraft:music.overworld.jungle",
      feats=[PATH, "minecraft:bamboo_light", "minecraft:trees_jungle", "minecraft:flower_warm",
             "minecraft:patch_grass_jungle", "minecraft:patch_melon", "minecraft:vines", FREEZE])

biome("safari_border", temperature=0.3, downfall=0.3, precipitation=True,
      sky=0x7A9BCC, fog=0xBCC8D8, water=0x3F76E4, water_fog=0x050533, grass=0x7FA05A, foliage=0x6A9040,
      feats=["minecraft:trees_grove", FREEZE])


# Vanilla mangroves at marsh density (the mangrove swamp uses 25 per chunk, a closed canopy).
write("worldgen/placed_feature/trees_mangrove_sparse.json", {
    "feature": "minecraft:mangrove_vegetation",
    "placement": [
        {"type": "minecraft:count", "count": {"type": "minecraft:uniform", "min_inclusive": 0, "max_inclusive": 2}},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 5},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:biome"},
        {"type": "minecraft:block_predicate_filter", "predicate": {
            "type": "minecraft:would_survive",
            "state": {"Name": "minecraft:mangrove_propagule",
                      "Properties": {"age": "0", "hanging": "false", "stage": "0", "waterlogged": "false"}}}},
    ],
})


# --------------------------------------------------------------------------- surface rules
def block(name, **props):
    s = {"Name": name}
    if props:
        s["Properties"] = {k: str(v).lower() for k, v in props.items()}
    return {"type": "minecraft:block", "result_state": s}


def cond(if_true, then_run):
    return {"type": "minecraft:condition", "if_true": if_true, "then_run": then_run}


def seq(*rules):
    return {"type": "minecraft:sequence", "sequence": list(rules)}


def biome_is(*names):
    return {"type": "minecraft:biome", "biome_is": [f"{NS}:{n}" for n in names]}


def floor(add_surface_depth=False, offset=0):
    return {"type": "minecraft:stone_depth", "offset": offset, "add_surface_depth": add_surface_depth,
            "secondary_depth_range": 0, "surface_type": "floor"}


def above_water(offset=-1):
    # True when the block is not under water.
    return {"type": "minecraft:water", "offset": offset, "surface_depth_multiplier": 0, "add_stone_depth": False}


def noise(lo, hi, name="minecraft:surface"):
    return {"type": "minecraft:noise_threshold", "noise": name, "min_threshold": lo, "max_threshold": hi}


def y_above(y, mult=0):
    return {"type": "minecraft:y_above", "anchor": {"absolute": y}, "surface_depth_multiplier": mult,
            "add_stone_depth": False}


def not_(c):
    return {"type": "minecraft:not", "invert": c}


STEEP = {"type": "minecraft:steep"}


def zone_rule(names, top, under, underwater_top, underwater_fill, steep=None, extra_top=()):
    """Top block / filler for a biome, with underwater and steep-slope variants."""
    top_rules = list(extra_top)
    if steep:
        top_rules.insert(0, cond(STEEP, steep))
    top_rules.append(cond(above_water(), top))
    top_rules.append(underwater_top)
    fill_rules = []
    if steep:
        fill_rules.append(cond(STEEP, steep))
    fill_rules.append(cond(above_water(), under))
    fill_rules.append(underwater_fill)
    return cond(biome_is(*names), seq(
        cond(floor(), seq(*top_rules)),
        cond(floor(add_surface_depth=True), seq(*fill_rules)),
    ))


GRASS = block("minecraft:grass_block", snowy=False)
DIRT = block("minecraft:dirt")
SAND = block("minecraft:sand")
GRAVEL = block("minecraft:gravel")
STONE = block("minecraft:stone")
MUD = block("minecraft:mud")
CLAY = block("minecraft:clay")

surface = seq(
    cond({"type": "minecraft:vertical_gradient", "random_name": f"{NS}:bedrock_floor",
          "true_at_and_below": {"above_bottom": 0}, "false_at_and_above": {"above_bottom": 5}},
         block("minecraft:bedrock")),
    zone_rule(["safari_hub"], GRASS, DIRT, SAND, SAND),
    zone_rule(["grasslands"], GRASS, DIRT, SAND, SAND,
              extra_top=[cond(noise(0.35, 0.6), block("minecraft:coarse_dirt"))]),
    zone_rule(["forest"], GRASS, DIRT, GRAVEL, DIRT, steep=block("minecraft:mossy_cobblestone"),
              extra_top=[cond(noise(-0.95, -0.55), block("minecraft:podzol", snowy=False)),
                         cond(noise(0.55, 0.62), block("minecraft:moss_block"))]),
    zone_rule(["wetlands"], GRASS, DIRT, MUD, MUD,
              extra_top=[cond(noise(-0.3, 0.15), MUD),
                         cond(noise(0.6, 0.8), block("minecraft:moss_block"))]),
    zone_rule(["lake"], GRASS, DIRT, seq(cond(noise(-0.2, 0.25), CLAY), cond(noise(0.25, 0.7), GRAVEL), SAND), SAND,
              extra_top=[cond(not_(y_above(SEA_LEVEL + 2)), SAND)]),
    zone_rule(["canyon"], SAND, block("minecraft:sandstone"), SAND, block("minecraft:sandstone"),
              steep={"type": "minecraft:bandlands"},
              extra_top=[cond(y_above(SEA_LEVEL + 26, 1), {"type": "minecraft:bandlands"}),
                         cond(noise(0.5, 0.7), block("minecraft:red_sand"))]),
    # Stone filler: vanilla's "steep" check only sees north/east-facing slopes, so the other cliff
    # faces show the filler, which should be rock rather than dirt stripes.
    zone_rule(["tundra"], block("minecraft:snow_block"), STONE, GRAVEL, GRAVEL,
              steep=STONE,
              extra_top=[cond(y_above(150, 1), block("minecraft:packed_ice")),
                         cond(noise(-0.2, 0.0), block("minecraft:grass_block", snowy=True))]),
    zone_rule(["volcano"], block("minecraft:coarse_dirt"), block("minecraft:blackstone"),
              block("minecraft:magma_block"), block("minecraft:blackstone"),
              steep=block("minecraft:basalt", axis="y"),
              extra_top=[cond(noise(-0.08, 0.04), block("minecraft:magma_block")),
                         cond(noise(0.3, 1.0), block("minecraft:basalt", axis="y")),
                         cond(noise(-1.0, -0.4), block("minecraft:blackstone")),
                         cond(noise(-0.4, -0.15), block("minecraft:tuff"))]),
    zone_rule(["jungle"], GRASS, DIRT, block("minecraft:mud"), DIRT,
              extra_top=[cond(noise(-0.9, -0.6), block("minecraft:podzol", snowy=False)),
                         cond(noise(0.6, 0.85), block("minecraft:moss_block"))]),
    zone_rule(["safari_border"], GRASS, STONE, GRAVEL, GRAVEL, steep=STONE,
              extra_top=[cond(y_above(140, 1), block("minecraft:snow_block")),
                         cond(noise(0.2, 0.6), GRAVEL)]),
    # Deeper rock layers
    cond(not_(y_above(8)), block("minecraft:deepslate", axis="y")),
)

# --------------------------------------------------------------------------- terrain
# density = surface_height(x, z) - y   (surface_height is the Java density function, cached per column)
density = {
    "type": "minecraft:add",
    "argument1": {"type": "minecraft:cache_2d", "argument": {"type": f"{NS}:surface_height"}},
    "argument2": {"type": "minecraft:y_clamped_gradient", "from_y": MIN_Y, "to_y": MIN_Y + HEIGHT,
                  "from_value": float(-MIN_Y), "to_value": float(-(MIN_Y + HEIGHT))},
}
zero = 0.0
write("worldgen/noise_settings/safari.json", {
    "sea_level": SEA_LEVEL,
    "disable_mob_generation": True,
    "aquifers_enabled": False,
    "ore_veins_enabled": False,
    "legacy_random_source": False,
    "default_block": {"Name": "minecraft:stone"},
    "default_fluid": {"Name": "minecraft:water", "Properties": {"level": "0"}},
    "noise": {"min_y": MIN_Y, "height": HEIGHT, "size_horizontal": 1, "size_vertical": 2},
    "noise_router": {
        "barrier": zero, "fluid_level_floodedness": zero, "fluid_level_spread": zero, "lava": zero,
        "temperature": zero, "vegetation": zero, "continents": zero, "erosion": zero, "depth": zero,
        "ridges": zero,
        "initial_density_without_jaggedness": density,
        "final_density": density,
        "vein_toggle": zero, "vein_ridged": zero, "vein_gap": zero,
    },
    "spawn_target": [],
    "surface_rule": surface,
})

write("dimension_type/safari.json", {
    "ultrawarm": False,
    "natural": True,
    "coordinate_scale": 1.0,
    "has_skylight": True,
    "has_ceiling": False,
    "ambient_light": 0.0,
    "monster_spawn_light_level": 0,
    "monster_spawn_block_light_limit": 0,
    "piglin_safe": False,
    "bed_works": True,
    "respawn_anchor_works": False,
    "has_raids": False,
    "logical_height": HEIGHT,
    "min_y": MIN_Y,
    "height": HEIGHT,
    "infiniburn": "#minecraft:infiniburn_overworld",
    "effects": "minecraft:overworld",
})

write("dimension/safari.json", {
    "type": f"{NS}:safari",
    "generator": {
        "type": "minecraft:noise",
        "settings": f"{NS}:safari",
        "biome_source": {"type": f"{NS}:safari_zones"},
    },
})

write("worldgen/configured_feature/zone_path.json", {"type": f"{NS}:zone_path", "config": {}})
write("worldgen/placed_feature/zone_path.json", {"feature": f"{NS}:zone_path", "placement": []})
write("worldgen/configured_feature/zone_path_cleanup.json", {"type": f"{NS}:zone_path_cleanup", "config": {}})
write("worldgen/placed_feature/zone_path_cleanup.json", {"feature": f"{NS}:zone_path_cleanup", "placement": []})

print("worldgen written to", OUT)
