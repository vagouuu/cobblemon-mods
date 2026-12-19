package com.vagouuu.cobblesafari.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vagouuu.cobblesafari.CobbleSafari;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Places one configured feature picked from a weighted list, looked up by id <b>at generation time</b>.
 * This is how the Safari uses trees, plants and rocks from the modpack's own worldgen mods
 * (Regions Unexplored, Oh The Biomes We've Gone): nothing in the data pack refers to their ids, so the
 * Safari loads and generates the same with or without them. Options whose mod is missing are skipped;
 * if none is left, the vanilla {@code fallback} list is used.
 */
public class ModFeature extends Feature<ModFeature.Config> {
    private static final Map<ResourceLocation, Optional<Holder<ConfiguredFeature<?, ?>>>> RESOLVED = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> BROKEN = ConcurrentHashMap.newKeySet();
    private static volatile Registry<ConfiguredFeature<?, ?>> resolvedFrom;

    public ModFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Config config = context.config();
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (!config.fits(level, origin)) return false;

        Registry<ConfiguredFeature<?, ?>> registry = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        if (resolvedFrom != registry) {
            RESOLVED.clear();
            resolvedFrom = registry;
        }
        RandomSource random = context.random();
        Option chosen = pick(registry, config.options, random);
        if (chosen == null) chosen = pick(registry, config.fallback, random);
        if (chosen == null) return false;
        Holder<ConfiguredFeature<?, ?>> feature = resolve(registry, chosen.feature).orElseThrow();
        try {
            return feature.value().place(level, context.chunkGenerator(), random, origin);
        } catch (RuntimeException e) {
            if (BROKEN.add(chosen.feature)) {
                CobbleSafari.LOGGER.warn("Safari decoration {} failed to generate and will be skipped: {}", chosen.feature, e.toString());
            }
            return false;
        }
    }

    private static Option pick(Registry<ConfiguredFeature<?, ?>> registry, List<Option> options, RandomSource random) {
        int total = 0;
        for (Option o : options) {
            if (usable(registry, o)) total += o.weight;
        }
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        for (Option o : options) {
            if (!usable(registry, o)) continue;
            roll -= o.weight;
            if (roll < 0) return o;
        }
        return null;
    }

    private static boolean usable(Registry<ConfiguredFeature<?, ?>> registry, Option option) {
        return !BROKEN.contains(option.feature) && resolve(registry, option.feature).isPresent();
    }

    private static Optional<Holder<ConfiguredFeature<?, ?>>> resolve(Registry<ConfiguredFeature<?, ?>> registry, ResourceLocation id) {
        return RESOLVED.computeIfAbsent(id, key -> registry.getHolder(key).map(h -> (Holder<ConfiguredFeature<?, ?>>) h));
    }

    /** A configured feature id and its weight. */
    public record Option(ResourceLocation feature, int weight) {
        public static final Codec<Option> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("feature").forGetter(Option::feature),
                Codec.intRange(1, 1000).optionalFieldOf("weight", 1).forGetter(Option::weight)
        ).apply(i, Option::new));
    }

    /**
     * {@code options}: weighted features to choose from (missing ones are skipped);
     * {@code fallback}: used when no option is available;
     * {@code ground}: what the block below must be ("#tag" or block id; unknown ids are ignored; empty = anything solid);
     * {@code water}: "dry" (on land), "rooted" (in shallow water, on its bed: reeds), "surface" (on the water: lilies)
     * or "any" (land or shallow water: swamp trees);
     * {@code trail_clearance}: keep this many blocks away from the edge of the trails.
     */
    public static final class Config implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Option.CODEC.listOf().fieldOf("options").forGetter(c -> c.options),
                Option.CODEC.listOf().optionalFieldOf("fallback", List.of()).forGetter(c -> c.fallback),
                Codec.STRING.listOf().optionalFieldOf("ground", List.of()).forGetter(c -> c.ground),
                Codec.STRING.optionalFieldOf("water", "dry").forGetter(c -> c.water),
                Codec.intRange(0, 32).optionalFieldOf("trail_clearance", 1).forGetter(c -> c.trailClearance)
        ).apply(i, Config::new));

        final List<Option> options;
        final List<Option> fallback;
        final List<String> ground;
        final String water;
        final int trailClearance;
        private volatile Ground parsedGround;

        Config(List<Option> options, List<Option> fallback, List<String> ground, String water, int trailClearance) {
            this.options = options;
            this.fallback = fallback;
            this.ground = ground;
            this.water = water;
            this.trailClearance = trailClearance;
        }

        boolean fits(WorldGenLevel level, BlockPos origin) {
            BlockState at = level.getBlockState(origin);
            BlockState below = level.getBlockState(origin.below());
            boolean open = at.isAir() || at.canBeReplaced() && at.getFluidState().isEmpty();
            boolean waterHere = at.getFluidState().isSource() && at.getFluidState().is(FluidTags.WATER);
            switch (water) {
                case "surface" -> {
                    // On the water: open air above a water source block.
                    if (!open || !below.getFluidState().isSource() || !below.getFluidState().is(FluidTags.WATER)) return false;
                    return trailClear(origin);
                }
                case "rooted" -> {
                    if (!waterHere) return false;
                }
                case "any" -> {
                    if (!open && !waterHere) return false;
                }
                default -> {
                    if (!open) return false;
                }
            }
            if (below.isAir() || !below.getFluidState().isEmpty()) return false;
            if (!ground().matches(below)) return false;
            return trailClear(origin);
        }

        private boolean trailClear(BlockPos origin) {
            ZoneLayout layout = ZoneLayout.get();
            return layout.trailDistance(origin.getX() + 0.5, origin.getZ() + 0.5) > layout.config().paths.width / 2.0 + 0.5 + trailClearance;
        }

        private Ground ground() {
            Ground g = parsedGround;
            if (g == null) parsedGround = g = Ground.parse(ground);
            return g;
        }
    }

    private record Ground(List<TagKey<Block>> tags, List<Block> blocks) {
        static Ground parse(List<String> entries) {
            List<TagKey<Block>> tags = new ArrayList<>();
            List<Block> blocks = new ArrayList<>();
            for (String entry : entries) {
                if (entry.startsWith("#")) {
                    ResourceLocation id = ResourceLocation.tryParse(entry.substring(1));
                    if (id != null) tags.add(TagKey.create(Registries.BLOCK, id));
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(entry);
                    if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(blocks::add);
                }
            }
            return new Ground(tags, blocks);
        }

        boolean matches(BlockState state) {
            if (tags.isEmpty() && blocks.isEmpty()) return state.isSolid();
            for (TagKey<Block> tag : tags) {
                if (state.is(tag)) return true;
            }
            for (Block block : blocks) {
                if (state.is(block)) return true;
            }
            return false;
        }
    }
}
