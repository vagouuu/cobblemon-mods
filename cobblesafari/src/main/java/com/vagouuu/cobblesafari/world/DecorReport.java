package com.vagouuu.cobblesafari.world;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Logs at startup which modpack decorations the Safari found (per mod), so a pack maker can see at a
 * glance that Regions Unexplored / Oh The Biomes We've Gone content is being used, or which ids are missing.
 */
public final class DecorReport {
    private DecorReport() {
    }

    public static void log(MinecraftServer server) {
        Registry<ConfiguredFeature<?, ?>> features = server.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        Map<String, int[]> found = new TreeMap<>();
        Set<String> missing = new TreeSet<>();
        for (var entry : features.entrySet()) {
            if (!entry.getKey().location().getNamespace().equals(CobbleSafari.MOD_ID)) continue;
            Object config = entry.getValue().config();
            if (config instanceof ModFeature.Config c) {
                for (ModFeature.Option o : c.options) count(o.feature(), features.containsKey(o.feature()), found, missing);
            } else if (config instanceof GroundPatchFeature.Config g) {
                for (String id : g.blocks) {
                    ResourceLocation rl = ResourceLocation.tryParse(id);
                    if (rl != null) count(rl, BuiltInRegistries.BLOCK.containsKey(rl), found, missing);
                }
            }
        }
        found.forEach((namespace, n) -> {
            if (FabricLoader.getInstance().isModLoaded(namespace)) {
                CobbleSafari.LOGGER.info("Safari decorations from {}: {}/{} found", namespace, n[0], n[1]);
            } else {
                CobbleSafari.LOGGER.info("Safari decorations: {} is not installed, its {} decorations fall back to vanilla", namespace, n[1]);
            }
        });
        if (!missing.isEmpty()) {
            CobbleSafari.LOGGER.warn("Safari decorations not found in installed mods (other version?): {}", missing);
        }
    }

    private static void count(ResourceLocation id, boolean present, Map<String, int[]> found, Set<String> missing) {
        String namespace = id.getNamespace();
        if (namespace.equals("minecraft")) return;
        int[] n = found.computeIfAbsent(namespace, k -> new int[2]);
        n[1]++;
        if (present) n[0]++;
        else if (FabricLoader.getInstance().isModLoaded(namespace)) missing.add(id.toString());
    }
}
