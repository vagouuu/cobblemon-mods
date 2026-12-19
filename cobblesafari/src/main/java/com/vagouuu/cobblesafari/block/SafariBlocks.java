package com.vagouuu.cobblesafari.block;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The only content this mod registers: the Creative-only Safari Portal. */
public final class SafariBlocks {
    public static final SafariPortalBlock SAFARI_PORTAL = new SafariPortalBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_LIGHT_GREEN)
            .noCollission()
            .noOcclusion()
            .strength(-1.0f, 3_600_000.0f)
            .noLootTable()
            .lightLevel(state -> 12)
            .sound(SoundType.GLASS)
            .pushReaction(PushReaction.BLOCK));

    public static final Item SAFARI_PORTAL_ITEM = new SafariPortalItem(SAFARI_PORTAL, new Item.Properties().rarity(Rarity.EPIC));

    private SafariBlocks() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.BLOCK, CobbleSafari.id("safari_portal"), SAFARI_PORTAL);
        Registry.register(BuiltInRegistries.ITEM, CobbleSafari.id("safari_portal"), SAFARI_PORTAL_ITEM);
        // Shown in the Operator Utilities tab (requires "Operator Items Tab" in controls) and Functional Blocks.
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.OP_BLOCKS).register(entries -> entries.accept(SAFARI_PORTAL_ITEM));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(SAFARI_PORTAL_ITEM));
    }
}
