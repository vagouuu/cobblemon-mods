package com.vagouuu.cobblesafari.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Biome source of the Safari dimension: the hub biome in the middle, one biome per zone
 * wedge and the border biome at the edge, exactly as described by {@link ZoneLayout}.
 * The biomes themselves are ordinary data-pack biomes listed in zones.json.
 */
public class SafariBiomeSource extends BiomeSource {
    public static final MapCodec<SafariBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
            .group(RegistryOps.retrieveGetter(Registries.BIOME))
            .apply(instance, instance.stable(SafariBiomeSource::new)));

    private final Holder<Biome> hub;
    private final Holder<Biome> border;
    private final List<Holder<Biome>> zones = new ArrayList<>();

    public SafariBiomeSource(HolderGetter<Biome> biomes) {
        ZoneConfig cfg = ZoneLayout.get().config();
        this.hub = lookup(biomes, cfg.hub.biome);
        this.border = lookup(biomes, cfg.borderBiome);
        for (ZoneConfig.Zone zone : cfg.zones) {
            zones.add(lookup(biomes, zone.biome));
        }
    }

    private static Holder<Biome> lookup(HolderGetter<Biome> biomes, String id) {
        ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse(id));
        return biomes.get(key).orElseThrow(() ->
                new IllegalStateException("Safari biome '" + id + "' from zones.json does not exist"));
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(Stream.of(hub, border), zones.stream()).distinct();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int zone = ZoneLayout.get().zoneAt(QuartPos.toBlock(quartX) + 2, QuartPos.toBlock(quartZ) + 2);
        if (zone == ZoneLayout.HUB) return hub;
        if (zone == ZoneLayout.BORDER) return border;
        return zones.get(zone);
    }
}
