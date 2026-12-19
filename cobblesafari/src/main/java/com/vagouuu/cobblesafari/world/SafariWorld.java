package com.vagouuu.cobblesafari.world;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Registration of the Safari dimension's world generation pieces. */
public final class SafariWorld {
    public static final ResourceKey<Level> SAFARI = ResourceKey.create(Registries.DIMENSION, CobbleSafari.id("safari"));

    public static final SafariPathFeature PATH_FEATURE = new SafariPathFeature(NoneFeatureConfiguration.CODEC);
    public static final SafariPathCleanupFeature PATH_CLEANUP_FEATURE = new SafariPathCleanupFeature(NoneFeatureConfiguration.CODEC);
    public static final ModFeature MOD_FEATURE = new ModFeature(ModFeature.Config.CODEC);
    public static final SafariCraterFeature CRATER_FEATURE = new SafariCraterFeature(NoneFeatureConfiguration.CODEC);
    public static final GroundPatchFeature GROUND_PATCH_FEATURE = new GroundPatchFeature(GroundPatchFeature.Config.CODEC);

    private SafariWorld() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.BIOME_SOURCE, CobbleSafari.id("safari_zones"), SafariBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, CobbleSafari.id("surface_height"), SafariSurfaceHeight.CODEC.codec());
        Registry.register(BuiltInRegistries.FEATURE, CobbleSafari.id("zone_path"), PATH_FEATURE);
        Registry.register(BuiltInRegistries.FEATURE, CobbleSafari.id("zone_path_cleanup"), PATH_CLEANUP_FEATURE);
        Registry.register(BuiltInRegistries.FEATURE, CobbleSafari.id("mod_feature"), MOD_FEATURE);
        Registry.register(BuiltInRegistries.FEATURE, CobbleSafari.id("crater_lava"), CRATER_FEATURE);
        Registry.register(BuiltInRegistries.FEATURE, CobbleSafari.id("ground_patch"), GROUND_PATCH_FEATURE);
    }

    public static boolean isSafari(Level level) {
        return level.dimension() == SAFARI;
    }

    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(SAFARI);
    }
}
