package com.vagouuu.cobblesafari.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Fills the crater of a landmark peak (the volcano) with a lava lake. */
public class SafariCraterFeature extends Feature<NoneFeatureConfiguration> {
    public SafariCraterFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        ZoneLayout layout = ZoneLayout.get();
        WorldGenLevel level = context.level();
        int baseX = context.origin().getX() & ~15;
        int baseZ = context.origin().getZ() & ~15;
        boolean placed = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = baseX + dx;
                int z = baseZ + dz;
                int lavaTop = layout.craterLavaLevel(x, z);
                if (lavaTop == Integer.MIN_VALUE) continue;
                int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                for (int y = ground; y < lavaTop; y++) {
                    if (!level.getBlockState(pos.set(x, y, z)).isAir()) continue;
                    level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
                    placed = true;
                }
            }
        }
        return placed;
    }
}
