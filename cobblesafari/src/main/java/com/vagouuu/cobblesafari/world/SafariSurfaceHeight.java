package com.vagouuu.cobblesafari.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Density function returning the Safari surface height for a column.
 * Used in noise_settings/safari.json as {@code surface_height - y}, wrapped in
 * {@code minecraft:cache_2d} so it is evaluated once per column.
 */
public final class SafariSurfaceHeight implements DensityFunction.SimpleFunction {
    public static final SafariSurfaceHeight INSTANCE = new SafariSurfaceHeight();
    public static final KeyDispatchDataCodec<SafariSurfaceHeight> CODEC = KeyDispatchDataCodec.of(MapCodec.unit(INSTANCE));

    private SafariSurfaceHeight() {
    }

    @Override
    public double compute(FunctionContext context) {
        return ZoneLayout.get().surfaceHeight(context.blockX(), context.blockZ());
    }

    @Override
    public double minValue() {
        return -32.0;
    }

    @Override
    public double maxValue() {
        return 288.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
