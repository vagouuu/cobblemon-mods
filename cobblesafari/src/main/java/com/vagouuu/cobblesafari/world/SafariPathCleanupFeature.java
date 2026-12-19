package com.vagouuu.cobblesafari.world;

import com.mojang.serialization.Codec;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Runs after the vanilla decorations: removes anything that got stacked on top of a path block
 * (basalt columns, boulders...) so the paths stay walkable. Trees overhanging a path are kept.
 */
public class SafariPathCleanupFeature extends Feature<NoneFeatureConfiguration> {
    public SafariPathCleanupFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        ZoneLayout layout = ZoneLayout.get();
        ZoneConfig cfg = layout.config();
        WorldGenLevel level = context.level();
        int baseX = context.origin().getX() & ~15;
        int baseZ = context.origin().getZ() & ~15;
        int floor = cfg.seaLevel - 8;
        boolean changed = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = baseX + dx;
                int z = baseZ + dz;
                ZoneLayout.PathHit hit = layout.pathAt(x, z);
                if (hit == null || hit.lantern()) continue;
                ZoneConfig.Zone zone = cfg.zones.get(hit.zone());
                Block path = block(zone.pathBlock);
                Block bridge = block(zone.bridgeBlock);
                Block step = block(zone.stepBlock);

                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                int pathY = Integer.MIN_VALUE;
                for (int y = top; y >= floor; y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.is(path) || state.is(bridge)) {
                        pathY = y;
                        break;
                    }
                }
                if (pathY == Integer.MIN_VALUE) continue;

                for (int y = pathY + 1; y <= top; y++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) break;
                    if (y == pathY + 1 && state.is(step)) continue; // timber step
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static Block block(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getOptional(key).orElse(Blocks.AIR);
    }
}
