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
    1: [f"{NS}:crater_lava", "minecraft:lake_lava_surface"],
    2: [f"{NS}:zone_path", "minecraft:forest_rock"],
    6: ["minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel", "minecraft:ore_magma"],
    8: ["minecraft:spring_water", "minecraft:spring_lava"],
    9: [
        "minecraft:small_basalt_columns", "minecraft:glow_lichen",
        "minecraft:trees_swamp", "minecraft:trees_water",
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


# Zone decorations (see decor()) come first in their step, in the order they are defined.
DECOR_ORDER = {}


def features(*names):
    chosen = set(names)
    if PATH in chosen:
        chosen.add(CLEANUP)
    order = {step: DECOR_ORDER.get(step, []) + STEP_ORDER.get(step, []) for step in range(11)}
    for n in names:
        if not any(n in lst for lst in order.values()):
            raise SystemExit(f"feature {n} missing from STEP_ORDER / DECOR_ORDER")
    return [[f for f in order[step] if f in chosen] for step in range(11)]


def decor(name, step, options, fallback=(), *, count=None, chance=None, ground=("#minecraft:dirt",),
          water="dry", clearance=1, heightmap="MOTION_BLOCKING", water_depth=None):
    """A cobblesafari:mod_feature: picks one of `options` (modpack mod features, looked up at generation
    time and skipped when missing) or, if none exists, one of `fallback` (vanilla)."""
    assert 0 <= clearance <= 32, f"{name}: trail_clearance must be 0..32 (ModFeature.Config codec)"
    assert water in ("dry", "rooted", "surface", "any"), f"{name}: bad water mode {water}"
    write(f"worldgen/configured_feature/{name}.json", {
        "type": f"{NS}:mod_feature",
        "config": {
            "options": [{"feature": f, "weight": w} for f, w in options],
            "fallback": [{"feature": f, "weight": w} for f, w in fallback],
            "ground": list(ground),
            "water": water,
            "trail_clearance": clearance,
        },
    })
    placement = []
    if count is not None:
        placement.append({"type": "minecraft:count", "count": count})
    if chance is not None:
        placement.append({"type": "minecraft:rarity_filter", "chance": chance})
    placement.append({"type": "minecraft:in_square"})
    if water_depth is not None:
        placement.append({"type": "minecraft:surface_water_depth_filter", "max_water_depth": water_depth})
    placement.append({"type": "minecraft:heightmap", "heightmap": heightmap})
    placement.append({"type": "minecraft:biome"})
    write(f"worldgen/placed_feature/{name}.json", {"feature": f"{NS}:{name}", "placement": placement})
    fid = f"{NS}:{name}"
    DECOR_ORDER.setdefault(step, []).append(fid)
    return fid


def ground_patch(name, blocks, fallback, replace, radius, *, count=None, chance=None, step=2):
    """A cobblesafari:ground_patch: a ragged disc of another ground block (modpack block, else `fallback`)."""
    write(f"worldgen/configured_feature/{name}.json", {
        "type": f"{NS}:ground_patch",
        "config": {"blocks": list(blocks), "fallback": list(fallback), "replace": list(replace), "radius": radius},
    })
    placement = []
    if count is not None:
        placement.append({"type": "minecraft:count", "count": count})
    if chance is not None:
        placement.append({"type": "minecraft:rarity_filter", "chance": chance})
    placement += [{"type": "minecraft:in_square"},
                  {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                  {"type": "minecraft:biome"}]
    write(f"worldgen/placed_feature/{name}.json", {"feature": f"{NS}:{name}", "placement": placement})
    fid = f"{NS}:{name}"
    DECOR_ORDER.setdefault(step, []).append(fid)
    return fid


def uniform(lo, hi):
    return {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}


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
        "features": features(*feats, *ZONE_DECOR.get(name, ())),
    })


# --------------------------------------------------------------------------- zone decorations
# Trees, plants and rocks from the modpack's worldgen mods, looked up at generation time (see ModFeature):
# Regions Unexplored 0.5.6.1 (RU) and Oh The Biomes We've Gone 2.4.x (BWG). Without them, the vanilla
# fallbacks are used, so the Safari still generates (it just looks plainer).
RU = "regions_unexplored:"
BWG = "biomeswevegone:"
MC = "minecraft:"
SOIL = ("#minecraft:dirt",)
SANDY = ("#minecraft:sand", "#minecraft:terracotta", "minecraft:sandstone", "minecraft:red_sandstone",
         "minecraft:coarse_dirt", "#minecraft:dirt")

# Vanilla boulders (fallbacks): the forest_rock blob with other stones.
for rock, state in (("mossy", "minecraft:mossy_cobblestone"), ("granite", "minecraft:granite"),
                    ("stone", "minecraft:cobblestone"), ("andesite", "minecraft:andesite")):
    write(f"worldgen/configured_feature/boulder_{rock}.json",
          {"type": "minecraft:forest_rock", "config": {"state": {"Name": state}}})

ROCKS = 2       # local modifications: before the vegetation
PLANTS = 9      # vegetal decoration

ASHY = ("regions_unexplored:ashen_dirt", "#minecraft:dirt", "minecraft:blackstone", "minecraft:basalt", "minecraft:tuff",
        "minecraft:magma_block", "regions_unexplored:ash")
SNOWY = SOIL + ("minecraft:snow_block",)
WET = SOIL + ("minecraft:clay", "minecraft:sand", "minecraft:gravel")

ZONE_DECOR = {
    "safari_hub": [
        decor("hub_flowers", PLANTS, [(RU + "patch_daisies", 2), (RU + "patch_small_flowers", 2), (BWG + "flower_patch", 2)],
              [(MC + "flower_meadow", 1)], count=2),
    ],
    "grasslands": [
        # Kopjes: rare big granite-like outcrops, then scattered rocks.
        decor("grasslands_kopjes", ROCKS, [(BWG + "stone_boulder", 1)], [], chance=14, clearance=18),
        decor("grasslands_rocks", ROCKS, [(RU + "rock", 2), (BWG + "rocky_stone_boulder", 2)],
              [(f"{NS}:boulder_granite", 1)], chance=5, clearance=4),
        decor("grasslands_baobabs", PLANTS, [(RU + "mega_baobab_tree", 2), (RU + "ultra_baobab_tree", 1), (BWG + "baobab_trees", 3)],
              [(MC + "acacia", 1)], chance=6, clearance=8, heightmap="OCEAN_FLOOR"),
        decor("grasslands_trees", PLANTS, [(RU + "acacia_tree", 3), (MC + "acacia", 2), (RU + "acacia_tree_shrub", 2)],
              [(MC + "acacia", 1)], count=uniform(0, 2), clearance=3, heightmap="OCEAN_FLOOR"),
        decor("grasslands_shrubs", PLANTS, [(RU + "baobab_acacia_shrub_mix", 2), (BWG + "prairie_shrubs", 2), (BWG + "shrub", 1)],
              [], count=uniform(1, 2)),
        decor("grasslands_grass", PLANTS, [(RU + "patch_steppe_vegetation", 3), (RU + "patch_barley", 2), (RU + "patch_bladed_grass", 1),
                                           (BWG + "prairie_grass", 3)],
              [(MC + "patch_tall_grass", 2), (MC + "patch_grass", 3)], count=6, clearance=0),
        decor("grasslands_flowers", PLANTS, [(RU + "patch_prairie_flowers", 2), (BWG + "amaranth_grassland_flowers", 2),
                                             (RU + "patch_orange_coneflower", 1)],
              [(MC + "flower_plain", 1)], count=1, clearance=0),
    ],
    "forest": [
        decor("forest_rocks", ROCKS, [(BWG + "mossy_stone_boulder", 3), (RU + "meadow_rock", 1), (RU + "redwoods_rock", 1)],
              [(f"{NS}:boulder_mossy", 1)], chance=4, clearance=4),
        decor("forest_giant_mushrooms", PLANTS, [(BWG + "huge_mushrooms", 1)],
              [(MC + "huge_red_mushroom", 1), (MC + "huge_brown_mushroom", 1)], chance=8, clearance=5, heightmap="OCEAN_FLOOR"),
        decor("forest_big_trees", PLANTS, [(RU + "big_red_maple_tree", 2), (RU + "big_orange_maple_tree", 2),
                                           (BWG + "maple_taiga_trees", 3), (MC + "fancy_oak", 1)],
              [(MC + "fancy_oak", 2), (MC + "dark_oak", 1)], count=uniform(1, 3), clearance=4, heightmap="OCEAN_FLOOR"),
        decor("forest_trees", PLANTS, [(RU + "red_maple_tree", 2), (RU + "orange_maple_tree", 2), (RU + "maple_tree", 1),
                                       (RU + "silver_birch_tree", 2), (RU + "silver_birch_tree_tall", 1), (BWG + "aspen_trees", 1),
                                       (BWG + "zelkova_trees", 1), (MC + "birch", 1)],
              [(MC + "trees_birch_and_oak", 1)], count=uniform(4, 6), clearance=2, heightmap="OCEAN_FLOOR"),
        decor("forest_shrubs", PLANTS, [(RU + "autumnal_shrub_mix", 3), (BWG + "aspen_shrubs", 2), (RU + "maple_shrub_mix", 1)],
              [(MC + "jungle_bush", 1)], count=2),
        decor("forest_logs", PLANTS, [(RU + "fallen_maple_tree", 2), (RU + "fallen_silver_birch_tree", 1), (RU + "fallen_oak_tree", 1)],
              [], chance=3, clearance=3),
        decor("forest_floor", PLANTS, [(RU + "patch_red_maple_leaf_pile", 2), (RU + "patch_orange_maple_leaf_pile", 2),
                                       (RU + "patch_maple_leaf_pile", 1), (BWG + "leaf_pile", 2), (RU + "patch_deciduous_vegetation", 2)],
              [(MC + "patch_large_fern", 1), (MC + "patch_taiga_grass", 1)], count=4, clearance=0),
        decor("forest_flowers", PLANTS, [(RU + "patch_white_trillium", 1), (BWG + "anemones", 1), (BWG + "mushrooms", 1)],
              [], count=1, clearance=0),
    ],
    "wetlands": [
        ground_patch("wetlands_peat", [RU + "peat_grass_block"], [], [MC + "grass_block"], uniform(3, 6), count=2),
        decor("wetlands_pools", ROCKS, [(RU + "moss_patch_with_water", 1)], [], chance=3, clearance=8),
        decor("wetlands_giant_cypress", PLANTS, [(RU + "giant_cypress_tree", 1)], [], chance=10, clearance=8,
              water="any", heightmap="OCEAN_FLOOR", water_depth=2, ground=WET),
        decor("wetlands_trees", PLANTS, [(RU + "cypress_tree", 3), (RU + "willow_tree_vines", 2), (RU + "dead_bog_tree", 1),
                                         (BWG + "cypress_trees", 3), (BWG + "bayou_trees", 2), (BWG + "white_mangrove_trees", 1),
                                         (MC + "mangrove_vegetation", 2)],
              [(MC + "mangrove", 2), (MC + "swamp_oak", 2)], count=uniform(1, 3), clearance=3,
              water="any", heightmap="OCEAN_FLOOR", water_depth=3, ground=WET),
        decor("wetlands_shrubs", PLANTS, [(RU + "willow_cypress_shrub_mix", 1)], [], count=1),
        decor("wetlands_reeds", PLANTS, [(BWG + "cattails", 3), (BWG + "fluorescent_cattails", 1)],
              [(MC + "patch_sugar_cane", 1)], count=8, clearance=0, water="rooted", heightmap="OCEAN_FLOOR", water_depth=2, ground=WET),
        decor("wetlands_surface", PLANTS, [(RU + "duckweed", 3), (BWG + "swamp_water_vegetation", 3), (RU + "flowering_lily", 2),
                                           (RU + "giant_lily", 1)],
              [(MC + "patch_waterlily", 1)], count=4, clearance=0, water="surface", heightmap="WORLD_SURFACE_WG", ground=()),
        decor("wetlands_plants", PLANTS, [(RU + "patch_fen_vegetation", 2), (RU + "patch_bayou_vegetation", 2),
                                          (BWG + "leather_flowers", 1), (RU + "elephant_ear", 1)],
              [(MC + "patch_grass", 1)], count=4, clearance=0),
    ],
    "lake": [
        ground_patch("lake_white_sand", [BWG + "white_sand"], [], [MC + "sand"], uniform(3, 7), count=2),
        decor("lake_sea_stacks", ROCKS, [(BWG + "lush_rounded_rock", 1)], [], chance=30, clearance=14,
              water="any", heightmap="OCEAN_FLOOR", ground=WET),
        decor("lake_rocks", ROCKS, [(BWG + "mossy_stone_boulder", 2), (RU + "meadow_rock", 1)],
              [(f"{NS}:boulder_mossy", 1)], chance=6, clearance=4),
        decor("lake_trees", PLANTS, [(RU + "big_willow_tree", 2), (RU + "willow_tree", 1), (BWG + "jacaranda_trees", 3),
                                     (RU + "big_pink_magnolia_tree", 1), (RU + "pink_magnolia_tree", 1),
                                     (RU + "white_magnolia_tree", 1), (MC + "cherry", 1)],
              [(MC + "birch", 1), (MC + "cherry", 1), (MC + "oak", 1)], count=uniform(0, 2), clearance=3, heightmap="OCEAN_FLOOR"),
        decor("lake_palms", PLANTS, [(RU + "palm_tree", 2), (BWG + "palm_trees", 2)], [], count=uniform(0, 1), clearance=3,
              heightmap="OCEAN_FLOOR", ground=("#minecraft:sand",)),
        decor("lake_shrubs", PLANTS, [(RU + "willow_magnolia_shrub_mix", 1)], [], count=1),
        decor("lake_reeds", PLANTS, [(BWG + "cattails", 2)], [], count=3, clearance=0, water="rooted", heightmap="OCEAN_FLOOR",
              water_depth=1, ground=WET),
        decor("lake_surface", PLANTS, [(RU + "flowering_lily", 2), (BWG + "crag_water_vegetation", 2)],
              [(MC + "patch_waterlily", 1)], count=2, clearance=0, water="surface", heightmap="WORLD_SURFACE_WG", ground=()),
        decor("lake_flowers", PLANTS, [(RU + "patch_willow_flowers", 2), (RU + "patch_tsubaki", 1)],
              [(MC + "flower_default", 1)], count=1, clearance=0),
        decor("lake_beach", PLANTS, [(BWG + "beach_grasses", 2), (RU + "patch_sandy_grass_vegetation", 2)], [], count=2, clearance=0,
              ground=("#minecraft:sand",)),
    ],
    "canyon": [
        ground_patch("canyon_red_rock", [BWG + "red_rock"], [], ["#minecraft:terracotta", MC + "sandstone", MC + "red_sandstone"],
                     uniform(3, 7), count=2),
        ground_patch("canyon_cracked_sand", [BWG + "cracked_sand"], [], [MC + "sand"], uniform(2, 5), count=2),
        ground_patch("canyon_cracked_red_sand", [BWG + "cracked_red_sand"], [], [MC + "red_sand"], uniform(2, 5), count=1),
        decor("canyon_boulders", ROCKS, [(BWG + "windswept_boulder", 1)], [], chance=12, clearance=18, ground=SANDY),
        decor("canyon_trees", PLANTS, [(RU + "large_joshua_tree", 2), (RU + "medium_joshua_tree", 2), (RU + "saguaro_cactus", 3),
                                       (BWG + "yucca_trees", 2), (BWG + "palo_verde_trees", 2)],
              [(MC + "patch_cactus", 1)], count=uniform(0, 2), clearance=3, ground=SANDY),
        decor("canyon_shrubs", PLANTS, [(RU + "joshua_tree_shrub", 2), (BWG + "shrub", 2), (RU + "dead_shrub_mix", 1)],
              [], count=1, ground=SANDY),
        decor("canyon_plants", PLANTS, [(BWG + "rugged_badlands_vegetation", 2), (BWG + "atacama_outback_vegetation", 2),
                                        (BWG + "mojave_desert_vegetation", 1), (RU + "patch_joshua_vegetation", 2),
                                        (RU + "barrel_cactus", 1)],
              [(MC + "patch_dead_bush", 1)], count=3, clearance=0, ground=SANDY),
    ],
    "tundra": [
        decor("tundra_spikes", ROCKS, [(BWG + "borealis_ice_sharpened_spike", 1)], [], chance=20, clearance=14,
              ground=SNOWY + ("minecraft:stone", "minecraft:packed_ice")),
        decor("tundra_rocks", ROCKS, [(RU + "rock", 2), (BWG + "rocky_stone_boulder", 1)],
              [(f"{NS}:boulder_andesite", 1)], chance=5, clearance=4, ground=SNOWY + ("minecraft:stone",)),
        decor("tundra_ice", PLANTS, [(RU + "ice_spire", 2), (RU + "icicle_up", 1)],
              [(MC + "ice_spike", 1)], chance=3, clearance=6, ground=SNOWY + ("minecraft:stone", "minecraft:packed_ice")),
        decor("tundra_trees", PLANTS, [(RU + "pine_tree", 2), (RU + "larch_tree", 2), (RU + "big_larch_tree", 1),
                                       (RU + "stripped_pine_tree_mountain", 1), (BWG + "blue_spruce_trees", 3),
                                       (BWG + "conifer_trees", 2), (MC + "spruce", 1)],
              [(MC + "spruce", 2), (MC + "pine", 2)], count=uniform(2, 4), clearance=3, heightmap="OCEAN_FLOOR", ground=SNOWY),
        decor("tundra_shrubs", PLANTS, [(RU + "pine_tree_shrub", 2), (RU + "pine_shrub", 1), (RU + "spruce_shrub", 1)],
              [], count=uniform(0, 2), ground=SNOWY),
        decor("tundra_flora", PLANTS, [(RU + "patch_snow_grass", 3), (RU + "patch_frozen_flowers", 1), (RU + "white_snowbelle", 1),
                                       (BWG + "winter_scilla", 1), (BWG + "snowdrops", 1), (BWG + "winter_cyclamen", 1)],
              [(MC + "patch_taiga_grass", 1)], count=3, clearance=0, ground=SNOWY),
        decor("tundra_logs", PLANTS, [(RU + "fallen_snow_pine_tree", 2), (RU + "fallen_pine_tree", 1)], [], chance=4, clearance=3,
              ground=SNOWY),
    ],
    "volcano": [
        ground_patch("volcano_ashen_dirt", [RU + "ashen_dirt"], [MC + "coarse_dirt"],
                     [MC + "coarse_dirt", MC + "blackstone", MC + "tuff", MC + "basalt"], uniform(3, 6), count=3),
        ground_patch("volcano_ash", [RU + "ash"], [], [MC + "coarse_dirt", MC + "tuff", MC + "blackstone"], uniform(2, 5), count=2),
        decor("volcano_lava_pools", ROCKS, [(RU + "overworld_lava_delta", 1)], [], chance=3, clearance=9, ground=ASHY),
        decor("volcano_rocks", ROCKS, [(BWG + "blackstone_boulder", 1)], [], chance=5, clearance=4, ground=ASHY),
        decor("volcano_vents", PLANTS, [(RU + "ash_vent", 3), (RU + "basalt_blob", 1)], [], count=2, clearance=4, ground=ASHY),
        decor("volcano_columns", PLANTS, [(MC + "small_basalt_columns", 1)], [], count=3, clearance=5, ground=ASHY),
        decor("volcano_pillars", PLANTS, [(MC + "large_basalt_columns", 3), (BWG + "large_basalt_columns", 1)],
              [(MC + "large_basalt_columns", 1)], chance=4, clearance=8, ground=ASHY),
        decor("volcano_trees", PLANTS, [(RU + "ashen_tree", 3), (RU + "ashen_pine_tree", 2), (RU + "big_dead_tree", 1),
                                        (RU + "dead_pine_tree_tall", 1)],
              [], count=uniform(0, 2), clearance=3, ground=ASHY),
        decor("volcano_smoulder", PLANTS, [(RU + "smouldering_dirt", 1)], [], count=2, clearance=0, ground=(RU + "ashen_dirt",)),
        decor("volcano_plants", PLANTS, [(RU + "patch_ashen_grass", 2), (RU + "ashen_shrub", 1), (RU + "patch_wilting_trillium", 1)],
              [(MC + "patch_dead_bush", 1)], count=2, clearance=0, ground=ASHY),
    ],
    "jungle": [
        ground_patch("jungle_lush_grass", [BWG + "lush_grass_block"], [], [MC + "grass_block"], uniform(3, 6), count=2),
        ground_patch("jungle_peat", [BWG + "peat"], [MC + "podzol"], [MC + "grass_block"], uniform(2, 4), count=1),
        decor("jungle_pillars", ROCKS, [(BWG + "jungle_pillar", 1)], [], chance=25, clearance=20),
        decor("jungle_pools", ROCKS, [(RU + "moss_patch_with_water", 1)], [], chance=4, clearance=8),
        decor("jungle_rocks", ROCKS, [(BWG + "mossy_stone_boulder", 1)], [(f"{NS}:boulder_mossy", 1)], chance=6, clearance=4),
        decor("jungle_giants", PLANTS, [(RU + "kapok_tree", 3), (BWG + "rainforest_trees", 3), (MC + "mega_jungle_tree", 1)],
              [(MC + "mega_jungle_tree", 1)], chance=2, clearance=6, heightmap="OCEAN_FLOOR"),
        decor("jungle_trees", PLANTS, [(RU + "big_jungle_tree", 2), (BWG + "rainbow_eucalyptus_trees", 2), (RU + "jungle_tree", 1),
                                       (MC + "jungle_tree", 2)],
              [(MC + "trees_jungle", 1)], count=uniform(5, 7), clearance=3, heightmap="OCEAN_FLOOR"),
        decor("jungle_palms", PLANTS, [(RU + "tall_palm_tree", 2), (RU + "palm_tree", 1)], [], count=uniform(0, 1), clearance=3,
              heightmap="OCEAN_FLOOR"),
        decor("jungle_bamboo", PLANTS, [(RU + "bamboo_tree", 1)], [], chance=4, clearance=3),
        decor("jungle_giant_mushrooms", PLANTS, [(BWG + "huge_mushrooms", 1)], [], chance=10, clearance=5),
        decor("jungle_shrubs", PLANTS, [(RU + "palm_jungle_shrub_mix", 2), (RU + "oak_bush_with_flowers", 2), (BWG + "jungle_bush1", 1)],
              [(MC + "jungle_bush", 1)], count=3),
        decor("jungle_plants", PLANTS, [(RU + "elephant_ear", 3), (RU + "patch_hibiscus", 1), (BWG + "jungle_flowers", 2),
                                        (BWG + "delphinium", 1)],
              [(MC + "patch_grass_jungle", 1)], count=4, clearance=0),
    ],
}


# --------------------------------------------------------------------------- biomes
biome("safari_hub", temperature=0.8, downfall=0.4, precipitation=True,
      sky=0x78A7FF, fog=0xC0D8FF, water=0x3F76E4, water_fog=0x050533, grass=0x7FC45A, foliage=0x5DB040,
      music="minecraft:music.overworld.meadow",
      feats=[PATH, "minecraft:patch_grass_normal", FREEZE])

biome("grasslands", temperature=1.2, downfall=0.1, precipitation=False,
      sky=0x6EB1FF, fog=0xD8E6F0, water=0x44AFF5, water_fog=0x050533, grass=0xBFB755, foliage=0xAEA42A,
      music="minecraft:music.overworld.meadow",
      feats=[PATH, "minecraft:patch_grass_savanna", "minecraft:patch_pumpkin", FREEZE])

biome("forest", temperature=0.7, downfall=0.8, precipitation=True,
      sky=0x79A6FF, fog=0xC0D8FF, water=0x3F76E4, water_fog=0x050533, grass=0x59AE30, foliage=0x4E9F24,
      music="minecraft:music.overworld.forest",
      feats=[PATH, "minecraft:spring_water", "minecraft:forest_flowers", "minecraft:patch_grass_forest",
             "minecraft:patch_berry_common", "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal", FREEZE])

biome("wetlands", temperature=0.8, downfall=0.9, precipitation=True,
      sky=0x7BA4B0, fog=0xA9B8B0, water=0x617B64, water_fog=0x232317, grass=0x6A7039, foliage=0x6A7039,
      grass_modifier="swamp", particle=("minecraft:spore_blossom_air", 0.004),
      music="minecraft:music.overworld.swamp",
      feats=[PATH, "minecraft:disk_clay", "minecraft:glow_lichen", "minecraft:flower_swamp", "minecraft:patch_grass_normal", "minecraft:brown_mushroom_swamp",
             "minecraft:red_mushroom_swamp", "minecraft:patch_sugar_cane_swamp", "minecraft:seagrass_swamp", FREEZE])

biome("lake", temperature=0.6, downfall=0.6, precipitation=True,
      sky=0x7FB8FF, fog=0xC8E0FF, water=0x3D9BE9, water_fog=0x0A3A66, grass=0x6BC05A, foliage=0x5AAE3F,
      music="minecraft:music.overworld.lush_caves",
      feats=[PATH, "minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel",
             "minecraft:patch_grass_normal", "minecraft:patch_sugar_cane", "minecraft:seagrass_river", FREEZE])

biome("canyon", temperature=2.0, downfall=0.0, precipitation=False,
      sky=0x9EC4FF, fog=0xF2D9B0, water=0x32A598, water_fog=0x050533, grass=0x90814D, foliage=0x9E814D,
      music="minecraft:music.overworld.badlands",
      feats=[PATH, "minecraft:patch_dead_bush_2", "minecraft:patch_sugar_cane_desert", FREEZE])

biome("tundra", temperature=-0.5, downfall=0.5, precipitation=True,
      sky=0x839EFF, fog=0xDDE8F5, water=0x3D57D6, water_fog=0x050533, grass=0x80B497, foliage=0x60A17B,
      particle=("minecraft:white_ash", 0.002),
      music="minecraft:music.overworld.snowy_slopes",
      feats=[PATH, "minecraft:spring_water", "minecraft:patch_large_fern", FREEZE])

biome("volcano", temperature=2.0, downfall=0.0, precipitation=False,
      sky=0x8C5A4A, fog=0x5C3A2E, water=0x4A6B6B, water_fog=0x1A1A1A, grass=0x8A7A4A, foliage=0x7A6A3A,
      particle=("minecraft:white_ash", 0.03),
      music="minecraft:music.nether.basalt_deltas",
      feats=[f"{NS}:crater_lava", "minecraft:lake_lava_surface", PATH, "minecraft:ore_magma", "minecraft:spring_lava",
             FREEZE])

biome("jungle", temperature=0.95, downfall=0.9, precipitation=True,
      sky=0x77A8FF, fog=0xB8D8C8, water=0x3BB8A8, water_fog=0x05332B, grass=0x45C33A, foliage=0x30BB0B,
      particle=("minecraft:spore_blossom_air", 0.003),
      music="minecraft:music.overworld.jungle",
      feats=[PATH, "minecraft:bamboo_light", "minecraft:flower_warm", "minecraft:patch_melon", "minecraft:vines", FREEZE])

biome("safari_border", temperature=0.3, downfall=0.3, precipitation=True,
      sky=0x7A9BCC, fog=0xBCC8D8, water=0x3F76E4, water_fog=0x050533, grass=0x7FA05A, foliage=0x6A9040,
      feats=["minecraft:trees_grove", FREEZE])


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
    zone_rule(["tundra"], block("minecraft:grass_block", snowy=True), STONE, GRAVEL, GRAVEL,
              steep=STONE,
              extra_top=[cond(y_above(165, 1), block("minecraft:packed_ice")),
                         cond(y_above(128, 1), block("minecraft:snow_block")),
                         cond(noise(0.25, 0.55), block("minecraft:snow_block"))]),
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
write("worldgen/configured_feature/crater_lava.json", {"type": f"{NS}:crater_lava", "config": {}})
write("worldgen/placed_feature/crater_lava.json", {"feature": f"{NS}:crater_lava", "placement": []})
write("worldgen/placed_feature/zone_path_cleanup.json", {"feature": f"{NS}:zone_path_cleanup", "placement": []})

print("worldgen written to", OUT)
