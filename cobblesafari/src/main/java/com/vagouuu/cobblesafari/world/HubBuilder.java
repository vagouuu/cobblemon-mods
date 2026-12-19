package com.vagouuu.cobblesafari.world;

import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import com.vagouuu.cobblesafari.config.ZoneText;
import com.vagouuu.cobblesafari.session.SafariData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.Optional;

/**
 * Builds the central Safari hub once per world: places the hub structure
 * (data/cobblesafari/structure/hub.nbt, replaceable by a data pack), adds a signpost
 * for every zone and spawns the two Cobblemon NPCs.
 */
public final class HubBuilder {
    /** Bump to rebuild the hub in existing worlds after the structure changes. */
    public static final int HUB_VERSION = 1;
    private static final String NPC_TAG = "cobblesafari_hub_npc";

    private HubBuilder() {
    }

    public static void ensureBuilt(MinecraftServer server) {
        SafariData data = SafariData.get(server);
        if (data.hubVersion >= HUB_VERSION) return;
        if (build(server)) {
            data.hubVersion = HUB_VERSION;
            data.setDirty();
        }
    }

    public static boolean build(MinecraftServer server) {
        ServerLevel level = SafariWorld.level(server);
        if (level == null) {
            CobbleSafari.LOGGER.error("Safari dimension is missing; is the cobblesafari data pack disabled?");
            return false;
        }
        ZoneConfig cfg = ZoneLayout.get().config();
        BlockPos centre = new BlockPos(0, cfg.hub.groundY, 0);

        Optional<StructureTemplate> template = level.getStructureManager().get(CobbleSafari.id("hub"));
        if (template.isEmpty()) {
            CobbleSafari.LOGGER.error("Safari hub structure cobblesafari:hub is missing");
            return false;
        }
        Vec3i size = template.get().getSize();
        BlockPos corner = centre.offset(-size.getX() / 2, 0, -size.getZ() / 2);
        CobbleSafari.LOGGER.info("Building the Safari hub ({}x{}x{}) at {}", size.getX(), size.getY(), size.getZ(), corner);
        template.get().placeInWorld(level, corner, corner, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);

        placeSignposts(level, centre, cfg);
        spawnNpcs(server, level, centre, cfg);
        return true;
    }

    private static void placeSignposts(ServerLevel level, BlockPos centre, ZoneConfig cfg) {
        ZoneLayout layout = ZoneLayout.get();
        for (int i = 0; i < cfg.zones.size(); i++) {
            ZoneConfig.Zone zone = cfg.zones.get(i);
            double angle = layout.zoneCentreAngle(i);
            // On the right-hand side of the path, so it does not block it.
            double side = 2.5;
            int x = (int) Math.round(Math.cos(angle) * cfg.hub.signpostRadius - Math.sin(angle) * side);
            int z = (int) Math.round(Math.sin(angle) * cfg.hub.signpostRadius + Math.cos(angle) * side);
            BlockPos base = centre.offset(x, 1, z);

            level.setBlock(base, Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            BlockPos signPos = base.above();
            // Face the hub so the sign reads correctly when walking out.
            int rotation = Math.floorMod((int) Math.round((Math.toDegrees(angle) + 90.0) / 22.5), 16);
            BlockState sign = Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation);
            level.setBlock(signPos, sign, Block.UPDATE_ALL);

            if (level.getBlockEntity(signPos) instanceof SignBlockEntity entity) {
                SignText text = new SignText()
                        .setMessage(0, Component.literal("▲"))
                        .setMessage(1, ZoneText.label(zone.name)
                                .withStyle(style -> style.withBold(true)))
                        .setMessage(2, Component.translatable("cobblesafari.entry.title"))
                        .setMessage(3, Component.literal("▲"))
                        .setColor(DyeColor.WHITE)
                        .setHasGlowingText(true);
                entity.setText(text, true);
                entity.setText(text, false);
                entity.setWaxed(true);
                entity.setChanged();
                level.sendBlockUpdated(signPos, sign, sign, Block.UPDATE_ALL);
            }
        }
    }

    private static void spawnNpcs(MinecraftServer server, ServerLevel level, BlockPos centre, ZoneConfig cfg) {
        CommandSourceStack source = server.createCommandSourceStack()
                .withLevel(level)
                .withPosition(Vec3.atBottomCenterOf(centre))
                .withSuppressedOutput();
        run(server, source, "kill @e[type=cobblemon:npc,tag=" + NPC_TAG + "]");
        spawnNpc(server, source, centre, cfg.hub.guideNpc, "cobblesafari:safari_guide", 0.0f);
        spawnNpc(server, source, centre, cfg.hub.questNpc, "cobblesafari:quest_giver", 180.0f);
    }

    private static void spawnNpc(MinecraftServer server, CommandSourceStack source, BlockPos centre, int[] offset,
                                 String npcClass, float yaw) {
        double x = centre.getX() + offset[0] + 0.5;
        double y = centre.getY() + offset[1];
        double z = centre.getZ() + offset[2] + 0.5;
        String pos = String.format(Locale.ROOT, "%.1f %.1f %.1f", x, y, z);
        // Cobblemon's own NPC command: the NPC class (model, name, interaction script) is data-driven.
        run(server, source, "spawnnpcat " + pos + " " + npcClass);
        run(server, source, "execute positioned " + pos + " run tag @e[type=cobblemon:npc,distance=..1,limit=1,sort=nearest] add " + NPC_TAG);
        run(server, source, String.format(Locale.ROOT,
                "execute positioned %s run tp @e[type=cobblemon:npc,tag=%s,distance=..1,limit=1,sort=nearest] %s %.1f 0",
                pos, NPC_TAG, pos, yaw));
    }

    private static void run(MinecraftServer server, CommandSourceStack source, String command) {
        server.getCommands().performPrefixedCommand(source, command);
    }
}
