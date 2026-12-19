package com.vagouuu.cobblesafari.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * A ragged disc of a different ground block (peat, ash, sandy soil...) on the surface, so a zone's ground
 * isn't one flat colour. Blocks are looked up by id at generation time: modpack blocks are used when their
 * mod is installed, otherwise the first {@code fallback} block that exists. Trails are left untouched.
 */
public class GroundPatchFeature extends Feature<GroundPatchFeature.Config> {
    public GroundPatchFeature(Codec<Config> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Config config = context.config();
        BlockState block = config.block();
        if (block == null) return false;
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        ZoneLayout layout = ZoneLayout.get();
        double keepClear = layout.config().paths.width / 2.0 + 1.0;
        int radius = config.radius.sample(random);
        boolean placed = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double edge = radius - 0.4 + random.nextDouble() * 0.8;
                if (dx * dx + dz * dz > edge * edge) continue;
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                if (layout.trailDistance(x + 0.5, z + 0.5) <= keepClear) continue;
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                pos.set(x, y, z);
                if (!config.replaceable(level.getBlockState(pos))) continue;
                level.setBlock(pos, block, Block.UPDATE_CLIENTS);
                placed = true;
            }
        }
        return placed;
    }

    /** {@code blocks}: preferred block ids; {@code fallback}: used when none exists; {@code replace}: "#tag" or block ids. */
    public static final class Config implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("blocks").forGetter(c -> c.blocks),
                Codec.STRING.listOf().optionalFieldOf("fallback", List.of()).forGetter(c -> c.fallback),
                Codec.STRING.listOf().fieldOf("replace").forGetter(c -> c.replace),
                IntProvider.codec(1, 12).fieldOf("radius").forGetter(c -> c.radius)
        ).apply(i, Config::new));

        final List<String> blocks;
        final List<String> fallback;
        final List<String> replace;
        final IntProvider radius;
        private volatile Resolved resolved;

        Config(List<String> blocks, List<String> fallback, List<String> replace, IntProvider radius) {
            this.blocks = blocks;
            this.fallback = fallback;
            this.replace = replace;
            this.radius = radius;
        }

        BlockState block() {
            return resolve().block;
        }

        boolean replaceable(BlockState state) {
            Resolved r = resolve();
            for (TagKey<Block> tag : r.tags) {
                if (state.is(tag)) return true;
            }
            return r.replaceBlocks.contains(state.getBlock());
        }

        private Resolved resolve() {
            Resolved r = resolved;
            if (r == null) resolved = r = new Resolved(this);
            return r;
        }
    }

    private static final class Resolved {
        final BlockState block;
        final List<TagKey<Block>> tags = new ArrayList<>();
        final List<Block> replaceBlocks = new ArrayList<>();

        Resolved(Config config) {
            BlockState found = first(config.blocks);
            this.block = found != null ? found : first(config.fallback);
            for (String entry : config.replace) {
                if (entry.startsWith("#")) {
                    ResourceLocation id = ResourceLocation.tryParse(entry.substring(1));
                    if (id != null) tags.add(TagKey.create(Registries.BLOCK, id));
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(entry);
                    if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(replaceBlocks::add);
                }
            }
        }

        private static BlockState first(List<String> ids) {
            for (String entry : ids) {
                ResourceLocation id = ResourceLocation.tryParse(entry);
                if (id == null) continue;
                var block = BuiltInRegistries.BLOCK.getOptional(id);
                if (block.isPresent()) return block.get().defaultBlockState();
            }
            return null;
        }
    }
}
