package com.vagouuu.cobblesafari.config;

import java.util.ArrayList;
import java.util.List;

/**
 * World layout of the Safari, stored in {@code config/cobblesafari/zones.json}.
 * The hub sits at (0, 0); the zones are arranged as wedges around it.
 * Changing this after the Safari has generated only affects new chunks
 * (delete the Safari dimension folder to regenerate it).
 */
public class ZoneConfig {
    /** Fixed seed: the Safari is the same hand-made place in every world. */
    public long seed = 2026_1006L;
    /** Must match "sea_level" in data/cobblesafari/worldgen/noise_settings/safari.json. */
    public int seaLevel = 63;
    /** Rotates the whole wheel of zones (degrees). */
    public double rotationDegrees = 0.0;

    public Hub hub = new Hub();

    /** Radius (blocks) of the playable Safari; a cliff wall rises beyond it. */
    public int outerRadius = 768;
    public int borderWidth = 80;
    public String borderBiome = "cobblesafari:safari_border";

    /** How far (blocks) zone borders meander. */
    public double borderWarpBlocks = 48.0;
    /** Width (blocks) over which the terrain of two neighbouring zones blends. */
    public double terrainBlendBlocks = 56.0;

    public Paths paths = new Paths();

    public List<Zone> zones = new ArrayList<>(List.of(
            posts(zone("grasslands", "Grasslands", "Golden plains roamed by herds", 0xD9C35B, "cobblesafari:grasslands",
                    "rolling", 70, 6, 170, "minecraft:dirt_path", "minecraft:spruce_planks"), "minecraft:acacia_fence", "minecraft:lantern", "minecraft:acacia_slab"),
            posts(zone("forest", "Forest", "Old woods humming with Bug Pokémon", 0x4FA34A, "cobblesafari:forest",
                    "hills", 72, 12, 120, "minecraft:dirt_path", "minecraft:spruce_planks"), "minecraft:spruce_fence", "minecraft:lantern", "minecraft:spruce_slab"),
            posts(zone("wetlands", "Wetlands", "The Great Marsh, misty and muddy", 0x6B8E5A, "cobblesafari:wetlands",
                    "rolling", 64, 3, 70, "minecraft:packed_mud", "minecraft:mangrove_planks"), "minecraft:mangrove_fence", "minecraft:lantern", "minecraft:mangrove_slab"),
            posts(zone("lake", "Lake", "Clear water and wooded islands", 0x3F9FE8, "cobblesafari:lake",
                    "rolling", 58, 15, 120, "minecraft:dirt_path", "minecraft:spruce_planks"), "minecraft:birch_fence", "minecraft:lantern", "minecraft:birch_slab"),
            posts(zone("canyon", "Canyon", "Sun-baked dunes and mesas", 0xE08A3C, "cobblesafari:canyon",
                    "terraced", 84, 24, 110, "minecraft:smooth_sandstone", "minecraft:acacia_planks"), "minecraft:mud_brick_wall", "minecraft:lantern", "minecraft:smooth_sandstone_slab"),
            posts(zone("tundra", "Tundra", "Snowy peaks and frozen pines", 0xBFE3F2, "cobblesafari:tundra",
                    "ridged", 82, 60, 170, "minecraft:dirt_path", "minecraft:spruce_planks"), "minecraft:spruce_fence", "minecraft:lantern", "minecraft:spruce_slab"),
            posts(volcano(zone("volcano", "Volcano", "An ashen crater still breathing fire", 0xC2452D, "cobblesafari:volcano",
                    "ridged", 76, 38, 120, "minecraft:polished_blackstone_bricks", "minecraft:crimson_planks")),
                    "minecraft:polished_blackstone_wall", "minecraft:soul_lantern", "minecraft:polished_blackstone_brick_slab"),
            posts(zone("jungle", "Jungle", "Dense, steaming tropical canopy", 0x2E9E6B, "cobblesafari:jungle",
                    "hills", 73, 16, 100, "minecraft:dirt_path", "minecraft:jungle_planks"), "minecraft:bamboo_fence", "minecraft:lantern", "minecraft:bamboo_slab")));

    public static class Hub {
        public String biome = "cobblesafari:safari_hub";
        /** Flat radius around the hub building. */
        public int radius = 34;
        /** Distance over which the flat hub blends into the zones. */
        public int blendRadius = 40;
        /** Y of the hub ground (top) block. The hub structure's floor is placed here. */
        public int groundY = 72;
        /** Where players arrive, relative to the hub ground centre. */
        public int[] arrival = {0, 1, 0};
        /** Yaw players face on arrival (180 = north). */
        public float arrivalYaw = 180.0f;
        /** Safari NPC (Cobblemon NPC class) position, relative to the hub ground centre. */
        public int[] guideNpc = {0, 1, -4};
        /** Quest NPC position, relative to the hub ground centre. */
        public int[] questNpc = {0, 1, 4};
        /** Radius at which zone signposts are placed. */
        public int signpostRadius = 20;
    }

    public static class Paths {
        public boolean enabled = true;
        /** Paths start here (just inside the edge of the hub plaza). */
        public double startRadius = 22.0;
        public double width = 3.0;
        /** Paths stop this fraction of the way to the outer wall. */
        public double lengthFraction = 0.8;
        /** Lantern post spacing (blocks) along each path; 0 disables. */
        public int lanternSpacing = 48;
    }

    public static class Zone {
        public String id;
        public String name;
        public String description;
        public int color;
        public String biome;
        public Terrain terrain = new Terrain();
        public String pathBlock;
        /** Used where a path crosses water (boardwalk). */
        public String bridgeBlock;
        /** Lantern posts along the trail: two post blocks (fence or wall) topped by a lantern. */
        public String postBlock = "minecraft:spruce_fence";
        public String lanternBlock = "minecraft:lantern";
        /** Slab laid where the trail rises by one block, so it can be walked up without jumping. */
        public String stepBlock = "minecraft:spruce_slab";
    }

    public static class Terrain {
        /** rolling | hills | ridged | terraced | flat */
        public String style = "rolling";
        public double baseHeight = 70;
        public double amplitude = 8;
        /** Horizontal scale (blocks) of the main terrain features. */
        public double scale = 128;
        /** Optional landmark mountain on the zone's centre line (the volcano's cone). */
        public Peak peak;
    }

    public static class Peak {
        /** Distance from the hub, as a fraction of the outer radius. */
        public double distanceFraction = 0.62;
        /** Height of the summit above the zone's base height. */
        public double height = 95;
        /** Radius of the mountain's foot. */
        public double radius = 110;
        /** Radius and depth of the summit crater (0 = a pointed summit). */
        public double craterRadius = 0;
        public double craterDepth = 0;
        /** Lava filling the crater this many blocks above its floor (0 = dry). */
        public int lavaDepth = 0;
    }

    private static Zone posts(Zone zone, String post, String lantern, String step) {
        zone.postBlock = post;
        zone.lanternBlock = lantern;
        zone.stepBlock = step;
        return zone;
    }

    private static Zone volcano(Zone zone) {
        Peak cone = new Peak();
        cone.craterRadius = 24;
        cone.craterDepth = 16;
        cone.lavaDepth = 6;
        zone.terrain.peak = cone;
        return zone;
    }

    private static Zone zone(String id, String name, String description, int color, String biome,
                             String style, double base, double amp, double scale, String path, String bridge) {
        Zone z = new Zone();
        z.id = id;
        z.name = name;
        z.description = description;
        z.color = color;
        z.biome = biome;
        z.terrain.style = style;
        z.terrain.baseHeight = base;
        z.terrain.amplitude = amp;
        z.terrain.scale = scale;
        z.pathBlock = path;
        z.bridgeBlock = bridge;
        return z;
    }
}
