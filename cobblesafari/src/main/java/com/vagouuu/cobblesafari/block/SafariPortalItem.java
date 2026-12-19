package com.vagouuu.cobblesafari.block;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Block item that can only be placed by players in Creative mode. */
public class SafariPortalItem extends BlockItem {
    public SafariPortalItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
            if (context.getPlayer() != null && !context.getLevel().isClientSide()) {
                context.getPlayer().displayClientMessage(
                        Component.translatable("cobblesafari.portal.creative_only").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("cobblesafari.portal.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("cobblesafari.portal.creative_only").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
