package com.vagouuu.cobblesafari.world;

import com.mojang.serialization.Codec;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/**
 * Lays the winding paths that lead from the hub into every zone, with boardwalks over
 * water and lantern posts along the way. Runs once per chunk and only touches the
 * 16x16 columns of that chunk, so it is cheap and never writes outside its region.
 */
public class SafariPathFeature extends Feature<NoneFeatureConfiguration> {
    // Resolved lazily on worldgen threads; volatile so bridgeBlocks is visible once pathBlocks is.
    private volatile BlockState[] pathBlocks;
    private volatile BlockState[] bridgeBlocks;
    private volatile BlockState[] postBlocks;
    private volatile BlockState[] lanternBlocks;
    private volatile BlockState[] stepBlocks;

    public SafariPathFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        ZoneLayout layout = ZoneLayout.get();
        resolveBlocks(layout.config());
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int baseX = origin.getX() & ~15;
        int baseZ = origin.getZ() & ~15;
        int seaLevel = layout.config().seaLevel;
        boolean placed = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int[] tops = new int[256];
        int[] zones = new int[256];
        java.util.Arrays.fill(tops, Integer.MIN_VALUE);

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = baseX + dx;
                int z = baseZ + dz;
                ZoneLayout.PathHit hit = layout.pathAt(x, z);
                if (hit == null) continue;

                // Find the real ground: neighbouring chunks may already have grown trees over this column.
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                pos.set(x, top, z);
                BlockState surface = level.getBlockState(pos);
                while (top > seaLevel - 16 && (surface.isAir() || surface.is(BlockTags.LEAVES)
                        || (!surface.blocksMotion() && surface.getFluidState().isEmpty()))) {
                    pos.set(x, --top, z);
                    surface = level.getBlockState(pos);
                }
                if (surface.is(BlockTags.LOGS)) continue; // a trunk stands here: the path goes around it

                if (hit.lantern()) {
                    if (!surface.getFluidState().isEmpty() || !surface.isSolidRender(level, pos)) continue;
                    pos.move(0, 1, 0);
                    level.setBlock(pos, postBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    pos.move(0, 1, 0);
                    level.setBlock(pos, postBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    pos.move(0, 1, 0);
                    level.setBlock(pos, lanternBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    placed = true;
                    continue;
                }

                int laid = Integer.MIN_VALUE;
                if (surface.getFluidState().is(Fluids.WATER) && top <= seaLevel) {
                    // Boardwalk across shallow water.
                    pos.setY(seaLevel);
                    level.setBlock(pos, bridgeBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    laid = seaLevel;
                } else if (surface.getFluidState().is(FluidTags.LAVA)) {
                    // Footbridge across a lava lake (the volcano's crimson planks don't burn).
                    level.setBlock(pos, bridgeBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    laid = top;
                } else if (surface.getFluidState().isEmpty() && surface.isSolidRender(level, pos)) {
                    level.setBlock(pos, pathBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    laid = top;
                }
                if (laid != Integer.MIN_VALUE) {
                    tops[dx * 16 + dz] = laid;
                    zones[dx * 16 + dz] = hit.zone();
                    placed = true;
                }
            }
        }

        // Timber steps: where the trail rises by one block, a slab on the lower block turns the step into two
        // half steps that can be walked up. Never next to a lower block, which would make a 1.5 block step.
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int y = tops[dx * 16 + dz];
                if (y == Integer.MIN_VALUE) continue;
                boolean rise = false;
                boolean drop = false;
                for (int[] d : around) {
                    int nx = dx + d[0], nz = dz + d[1];
                    int ny;
                    if (nx >= 0 && nz >= 0 && nx < 16 && nz < 16) {
                        ny = tops[nx * 16 + nz];
                    } else {
                        ZoneLayout.PathHit n = layout.pathAt(baseX + nx, baseZ + nz);
                        ny = n == null || n.lantern() ? Integer.MIN_VALUE : trailTop(layout, baseX + nx, baseZ + nz, seaLevel);
                    }
                    if (ny == Integer.MIN_VALUE) continue;
                    if (ny == y + 1) rise = true;
                    if (ny < y) drop = true;
                }
                if (!rise || drop) continue;
                pos.set(baseX + dx, y + 1, baseZ + dz);
                if (level.getBlockState(pos).isAir()) level.setBlock(pos, stepBlocks[zones[dx * 16 + dz]], Block.UPDATE_CLIENTS);
            }
        }
        return placed;
    }

    /** Y of the trail block of a column according to the terrain function (boardwalks sit at sea level). */
    private static int trailTop(ZoneLayout layout, int x, int z, int seaLevel) {
        double h = layout.surfaceHeight(x, z);
        return h <= seaLevel - 1 ? seaLevel : (int) Math.ceil(h) - 1;
    }

    private void resolveBlocks(ZoneConfig cfg) {
        if (pathBlocks != null && pathBlocks.length == cfg.zones.size()) return;
        BlockState[] paths = new BlockState[cfg.zones.size()];
        BlockState[] bridges = new BlockState[cfg.zones.size()];
        BlockState[] posts = new BlockState[cfg.zones.size()];
        BlockState[] lanterns = new BlockState[cfg.zones.size()];
        BlockState[] steps = new BlockState[cfg.zones.size()];
        for (int i = 0; i < cfg.zones.size(); i++) {
            ZoneConfig.Zone zone = cfg.zones.get(i);
            paths[i] = block(zone.pathBlock, Blocks.DIRT_PATH);
            bridges[i] = block(zone.bridgeBlock, Blocks.SPRUCE_PLANKS);
            posts[i] = block(zone.postBlock, Blocks.SPRUCE_FENCE);
            BlockState lantern = block(zone.lanternBlock, Blocks.LANTERN);
            lanterns[i] = lantern.hasProperty(LanternBlock.HANGING) ? lantern.setValue(LanternBlock.HANGING, false) : lantern;
            steps[i] = block(zone.stepBlock, Blocks.SPRUCE_SLAB);
        }
        bridgeBlocks = bridges;
        postBlocks = posts;
        lanternBlocks = lanterns;
        stepBlocks = steps;
        pathBlocks = paths;
    }

    private static BlockState block(String id, Block fallback) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return fallback.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(key).orElse(fallback).defaultBlockState();
    }
}
