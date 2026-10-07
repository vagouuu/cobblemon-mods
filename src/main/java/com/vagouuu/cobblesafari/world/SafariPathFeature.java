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
                    level.setBlock(pos, Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    pos.move(0, 1, 0);
                    level.setBlock(pos, Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    pos.move(0, 1, 0);
                    level.setBlock(pos, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), Block.UPDATE_CLIENTS);
                    placed = true;
                    continue;
                }

                if (surface.getFluidState().is(Fluids.WATER) && top <= seaLevel) {
                    // Boardwalk across shallow water.
                    pos.setY(seaLevel);
                    level.setBlock(pos, bridgeBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    placed = true;
                } else if (surface.getFluidState().is(FluidTags.LAVA)) {
                    // Footbridge across a lava lake (the volcano's crimson planks don't burn).
                    level.setBlock(pos, bridgeBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    placed = true;
                } else if (surface.getFluidState().isEmpty() && surface.isSolidRender(level, pos)) {
                    level.setBlock(pos, pathBlocks[hit.zone()], Block.UPDATE_CLIENTS);
                    placed = true;
                }
            }
        }
        return placed;
    }

    private void resolveBlocks(ZoneConfig cfg) {
        if (pathBlocks != null && pathBlocks.length == cfg.zones.size()) return;
        BlockState[] paths = new BlockState[cfg.zones.size()];
        BlockState[] bridges = new BlockState[cfg.zones.size()];
        for (int i = 0; i < cfg.zones.size(); i++) {
            ZoneConfig.Zone zone = cfg.zones.get(i);
            paths[i] = block(zone.pathBlock, Blocks.DIRT_PATH);
            bridges[i] = block(zone.bridgeBlock, Blocks.SPRUCE_PLANKS);
        }
        bridgeBlocks = bridges;
        pathBlocks = paths;
    }

    private static BlockState block(String id, Block fallback) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return fallback.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(key).orElse(fallback).defaultBlockState();
    }
}
