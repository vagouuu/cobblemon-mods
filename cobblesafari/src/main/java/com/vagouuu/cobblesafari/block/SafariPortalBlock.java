package com.vagouuu.cobblesafari.block;

import com.mojang.serialization.MapCodec;
import com.vagouuu.cobblesafari.session.SessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Safari Portal. Walking into it (or using it) opens the Safari gate screen,
 * where the player pays with a Safari Ticket or Gold. Inside the Safari, the same
 * block opens the Safari NPC menu instead (handy for an exit gate in the hub).
 * Unbreakable in survival and only placeable in Creative mode.
 */
public class SafariPortalBlock extends Block {
    public static final MapCodec<SafariPortalBlock> CODEC = simpleCodec(SafariPortalBlock::new);

    public SafariPortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player && !player.isShiftKeyDown()) {
            SessionManager.onPortal(player, true);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            SessionManager.onPortal(serverPlayer, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(),
                    0.0, 0.02, 0.0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.END_ROD,
                    pos.getX() + 0.5, pos.getY() + random.nextDouble(), pos.getZ() + 0.5,
                    (random.nextDouble() - 0.5) * 0.05, 0.03, (random.nextDouble() - 0.5) * 0.05);
        }
    }
}
