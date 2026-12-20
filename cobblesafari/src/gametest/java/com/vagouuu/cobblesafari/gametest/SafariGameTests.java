package com.vagouuu.cobblesafari.gametest;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.npc.NPCClasses;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.scripting.CobblemonScripts;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.compat.NumismaticCompat;
import com.vagouuu.cobblesafari.session.SafariPayment;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.impl.networking.ChannelInfoHolder;
import net.minecraft.network.ConnectionProtocol;
import com.vagouuu.cobblesafari.block.SafariBlocks;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.SafariConfig;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import com.vagouuu.cobblesafari.net.OpenEntryPayload;
import com.vagouuu.cobblesafari.net.OpenGuidePayload;
import com.vagouuu.cobblesafari.net.SessionSyncPayload;
import com.vagouuu.cobblesafari.progress.SafariProgress;
import com.vagouuu.cobblesafari.session.SafariData;
import com.vagouuu.cobblesafari.session.SafariSession;
import com.vagouuu.cobblesafari.session.SessionManager;
import com.vagouuu.cobblesafari.world.SafariWorld;
import com.vagouuu.cobblesafari.world.ZoneLayout;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * In-game tests run on a real dedicated server with Cobblemon: ./gradlew runSelftest
 * Each test has its own batch so that tests touching the shared config and sessions run one after another.
 */
public class SafariGameTests implements FabricGameTest {

    // ------------------------------------------------------------------ helpers

    /** A fake player (like vanilla's mock player) that records every chat/action-bar message it receives. */
    static final class TestPlayer extends ServerPlayer {
        final List<String> messages = new ArrayList<>();
        EmbeddedChannel channel;
        boolean creative;

        TestPlayer(MinecraftServer server, ServerLevel level, GameProfile profile, ClientInformation info) {
            super(server, level, profile, info);
        }

        @Override
        public boolean isCreative() {
            return creative;
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public void sendSystemMessage(Component component, boolean overlay) {
            messages.add(component.getString());
            super.sendSystemMessage(component, overlay);
        }

        boolean saw(String... needles) {
            for (String message : messages) {
                String lower = message.toLowerCase(Locale.ROOT);
                for (String needle : needles) {
                    if (lower.contains(needle.toLowerCase(Locale.ROOT))) return true;
                }
            }
            return false;
        }

        /** Drains packets sent to this player and returns custom payloads of the given type, in order. */
        <T> List<T> payloads(Class<T> type) {
            List<T> found = new ArrayList<>();
            // The server suspends flushing during its tick (vanilla since 1.20.2); flush to read what was sent so far.
            channel.flushOutbound();
            Object message;
            while ((message = channel.readOutbound()) != null) {
                if (message instanceof ClientboundCustomPayloadPacket packet && type.isInstance(packet.payload())) {
                    found.add(type.cast(packet.payload()));
                }
            }
            return found;
        }
    }

    static TestPlayer spawnTester(GameTestHelper helper, String name, boolean creative) {
        MinecraftServer server = helper.getLevel().getServer();
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        TestPlayer player = new TestPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
        player.creative = creative;
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        // Embedded test players skip Fabric's configuration handshake. Advertise the CCA
        // channel before Numismatic synchronizes the purse on the initial player join.
        if (FabricLoader.getInstance().isModLoaded("cardinal-components-entity")) {
            ((ChannelInfoHolder) connection).fabric_getPendingChannelsNames(ConnectionProtocol.PLAY)
                    .add(ResourceLocation.parse("cardinal-components:entity_sync"));
        }
        player.channel = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        BlockPos start = helper.absolutePos(new BlockPos(1, 2, 1));
        player.teleportTo(helper.getLevel(), start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0.0f, 0.0f);
        return player;
    }

    static void cleanup(TestPlayer player) {
        SafariData.get(player.server).sessions.remove(player.getUUID());
        player.server.getPlayerList().remove(player);
    }

    static ServerLevel safari(GameTestHelper helper) {
        ServerLevel level = SafariWorld.level(helper.getLevel().getServer());
        helper.assertTrue(level != null, "Safari dimension cobblesafari:safari is not loaded");
        return level;
    }

    /** A surface position on the centre line of a zone, generating the chunk if needed. */
    static BlockPos zonePoint(ServerLevel safari, int zone, double radius, double angleOffset) {
        double angle = ZoneLayout.get().zoneCentreAngle(zone) + angleOffset;
        int x = (int) Math.round(Math.cos(angle) * radius);
        int z = (int) Math.round(Math.sin(angle) * radius);
        safari.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, safari.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    static int countIssued(ServerPlayer player) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (SessionManager.isIssued(stack)) n += stack.getCount();
        }
        return n;
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    static boolean advancementDone(ServerPlayer player, String path) {
        AdvancementHolder holder = player.server.getAdvancements().get(CobbleSafari.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    static int stat(ServerPlayer player, ResourceLocation stat) {
        return player.getStats().getValue(Stats.CUSTOM.get(stat));
    }

    /** The ground of a column, skipping trees, plants and other decorations. */
    static BlockPos groundPos(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z);
        while (pos.getY() > level.getMinBuildHeight()) {
            BlockState state = level.getBlockState(pos);
            boolean decoration = state.isAir() || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)
                    || state.is(Blocks.BAMBOO) || state.is(Blocks.CACTUS) || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)
                    || state.is(Blocks.MANGROVE_ROOTS) || state.is(Blocks.MUDDY_MANGROVE_ROOTS) || state.is(BlockTags.FENCES)
                    || state.is(BlockTags.WALLS) || state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN) || state.is(Blocks.BEE_NEST) || state.is(Blocks.COCOA) || state.is(Blocks.SNOW)
                    || state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.MUSHROOM_STEM)
                    || state.is(Blocks.SWEET_BERRY_BUSH);
            if (!decoration && state.blocksMotion()) return pos.immutable();
            pos.move(Direction.DOWN);
        }
        return new BlockPos(x, level.getMinBuildHeight(), z);
    }

    static BlockState groundAt(ServerLevel level, int x, int z) {
        BlockPos pos = groundPos(level, x, z);
        return pos.getY() <= level.getMinBuildHeight() ? Blocks.VOID_AIR.defaultBlockState() : level.getBlockState(pos);
    }

    static int groundY(ServerLevel level, int x, int z) {
        return groundPos(level, x, z).getY();
    }

    static Set<Block> blocks(Block... blocks) {
        return new HashSet<>(List.of(blocks));
    }

    // The pack's ground patches replace part of the vanilla surface in these specific zones.
    static final Map<String, List<String>> PACK_GROUND = Map.of(
            "canyon", List.of("biomeswevegone:cracked_sand", "biomeswevegone:cracked_red_sand", "biomeswevegone:red_rock"),
            "jungle", List.of("biomeswevegone:lush_grass_block", "biomeswevegone:peat"),
            "lake", List.of("biomeswevegone:white_sand"),
            "volcano", List.of("regions_unexplored:ash", "regions_unexplored:ashen_dirt"),
            "wetlands", List.of("regions_unexplored:peat_grass_block"));

    static final Map<String, Set<Block>> EXPECTED_GROUND = Map.of(
            "grasslands", blocks(Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.DIRT, Blocks.SAND),
            "forest", blocks(Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.MOSS_BLOCK, Blocks.MOSSY_COBBLESTONE, Blocks.DIRT, Blocks.GRAVEL),
            "wetlands", blocks(Blocks.GRASS_BLOCK, Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.DIRT, Blocks.CLAY),
            "lake", blocks(Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.CLAY, Blocks.GRAVEL, Blocks.DIRT),
            "canyon", blocks(Blocks.SAND, Blocks.RED_SAND, Blocks.SANDSTONE, Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA,
                    Blocks.YELLOW_TERRACOTTA, Blocks.BROWN_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.WHITE_TERRACOTTA,
                    Blocks.LIGHT_GRAY_TERRACOTTA),
            "tundra", blocks(Blocks.SNOW_BLOCK, Blocks.GRASS_BLOCK, Blocks.STONE, Blocks.GRAVEL, Blocks.PACKED_ICE, Blocks.DIRT, Blocks.ICE),
            "volcano", blocks(Blocks.COARSE_DIRT, Blocks.MAGMA_BLOCK, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.TUFF),
            "jungle", blocks(Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.MOSS_BLOCK, Blocks.MUD, Blocks.DIRT));

    /** Species listed in a zone's spawn pool file. */
    static Set<String> poolSpecies(String zone) {
        Set<String> species = new HashSet<>();
        try (InputStream in = SafariGameTests.class.getResourceAsStream("/data/cobblesafari/spawn_pool_world/" + zone + ".json")) {
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement spawn : root.getAsJsonArray("spawns")) {
                species.add(spawn.getAsJsonObject().get("pokemon").getAsString());
            }
        } catch (Exception e) {
            throw new IllegalStateException("cannot read spawn pool " + zone, e);
        }
        return species;
    }

    // -------------------------------------------------------------------- tests

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_layout")
    public void layoutAndBiomes(GameTestHelper helper) {
        ServerLevel safari = safari(helper);
        ZoneConfig cfg = ZoneLayout.get().config();
        helper.assertTrue(safari.getBiome(new BlockPos(0, 72, 0)).is(ResourceLocation.parse(cfg.hub.biome)), "hub biome at (0,0)");
        for (int i = 0; i < cfg.zones.size(); i++) {
            ZoneConfig.Zone zone = cfg.zones.get(i);
            for (double radius : new double[]{120, 300, 600}) {
                double angle = ZoneLayout.get().zoneCentreAngle(i);
                BlockPos pos = new BlockPos((int) (Math.cos(angle) * radius), 80, (int) (Math.sin(angle) * radius));
                helper.assertTrue(ZoneLayout.get().zoneAt(pos.getX(), pos.getZ()) == i, zone.id + " centre line maps to its zone at r=" + radius);
                helper.assertTrue(safari.getBiome(pos).is(ResourceLocation.parse(zone.biome)),
                        zone.id + " biome at r=" + radius + " is " + safari.getBiome(pos).getRegisteredName());
            }
        }
        helper.assertTrue(safari.getBiome(new BlockPos(cfg.outerRadius - 5, 100, 0)).is(ResourceLocation.parse(cfg.borderBiome)), "border biome at the edge");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_terrain", timeoutTicks = 1200)
    public void zoneTerrainAndPaths(GameTestHelper helper) {
        ServerLevel safari = safari(helper);
        ZoneLayout layout = ZoneLayout.get();
        ZoneConfig cfg = layout.config();
        StringBuilder report = new StringBuilder();
        for (int i = 0; i < cfg.zones.size(); i++) {
            ZoneConfig.Zone zone = cfg.zones.get(i);
            Set<Block> expected = new HashSet<>(EXPECTED_GROUND.get(zone.id));
            for (String id : PACK_GROUND.getOrDefault(zone.id, List.of())) {
                BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).ifPresent(expected::add);
            }
            expected.add(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(zone.pathBlock)));
            expected.add(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(zone.bridgeBlock)));
            expected.add(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(zone.stepBlock)));

            // Surface material and height around the zone's centre line.
            int matches = 0;
            int samples = 0;
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            List<String> odd = new ArrayList<>();
            for (double radius : new double[]{220, 250, 280}) {
                for (double offset : new double[]{-0.06, 0.0, 0.06}) {
                    BlockPos top = zonePoint(safari, i, radius, offset);
                    BlockState ground = groundAt(safari, top.getX(), top.getZ());
                    samples++;
                    if (expected.contains(ground.getBlock())) matches++;
                    else odd.add(BuiltInRegistries.BLOCK.getKey(ground.getBlock()).getPath());
                    minY = Math.min(minY, top.getY());
                    maxY = Math.max(maxY, top.getY());
                }
            }
            report.append(String.format(Locale.ROOT, "%s: ground %d/%d (other: %s), surface y %d..%d; ",
                    zone.id, matches, samples, odd, minY, maxY));
            helper.assertTrue(matches * 10 >= samples * 6, zone.id + " surface does not look like its zone: " + report);
            helper.assertTrue(minY > 40 && maxY < 260, zone.id + " surface height out of range: " + report);

            // Paths: every column the layout marks as path should carry the zone's path (or boardwalk) block.
            int pathColumns = 0;
            int pathOk = 0;
            List<String> pathOdd = new ArrayList<>();
            for (double radius : new double[]{90, 160}) {
                double centre = layout.zoneCentreAngle(i);
                for (double a = centre - 0.5; a <= centre + 0.5; a += 0.5 / radius) {
                    int x = (int) Math.round(Math.cos(a) * radius);
                    int z = (int) Math.round(Math.sin(a) * radius);
                    ZoneLayout.PathHit hit = layout.pathAt(x, z);
                    if (hit == null || hit.lantern() || hit.zone() != i) continue;
                    safari.getChunk(x >> 4, z >> 4);
                    pathColumns++;
                    Block ground = groundAt(safari, x, z).getBlock();
                    String id = BuiltInRegistries.BLOCK.getKey(ground).toString();
                    if (id.equals(zone.pathBlock) || id.equals(zone.bridgeBlock) || id.equals(zone.stepBlock)) pathOk++;
                    else pathOdd.add(BuiltInRegistries.BLOCK.getKey(ground).getPath() + "@" + x + "," + z);
                }
            }
            report.append(String.format(Locale.ROOT, "path %d/%d %s; ", pathOk, pathColumns, pathOdd));
            helper.assertTrue(pathColumns > 0, zone.id + " has no path columns near its centre line");
            helper.assertTrue(pathOk * 10 >= pathColumns * 7, zone.id + " path blocks missing: " + report);
        }
        CobbleSafari.LOGGER.info("[gametest] terrain report: {}", report);
        helper.succeed();
    }

    /** Walks every trail block by block in the generated world: it must be there and never need more than a 1-block step. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_trails", timeoutTicks = 2400)
    public void trailsWalkable(GameTestHelper helper) {
        ServerLevel safari = safari(helper);
        ZoneLayout layout = ZoneLayout.get();
        ZoneConfig cfg = layout.config();
        StringBuilder report = new StringBuilder();
        for (int i = 0; i < cfg.zones.size(); i++) {
            ZoneConfig.Zone zone = cfg.zones.get(i);
            Block path = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(zone.pathBlock));
            Block bridge = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(zone.bridgeBlock));
            Block step = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(zone.stepBlock));
            double[][] pts = layout.trailPoints(i);
            int samples = 0;
            int onTrail = 0;
            int bigSteps = 0;
            int prevX = Integer.MIN_VALUE, prevZ = Integer.MIN_VALUE, prevY = Integer.MIN_VALUE;
            List<String> problems = new ArrayList<>();
            for (int k = 0; k < pts[0].length; k++) {
                int x = (int) Math.floor(pts[0][k]);
                int z = (int) Math.floor(pts[1][k]);
                if (x == prevX && z == prevZ) continue;
                if (Math.sqrt((double) x * x + (double) z * z) < cfg.hub.radius + 2) continue; // the hub building covers the start
                safari.getChunk(x >> 4, z >> 4);
                int y = groundY(safari, x, z);
                Block ground = safari.getBlockState(new BlockPos(x, y, z)).getBlock();
                samples++;
                if (ground == path || ground == bridge || ground == step) onTrail++;
                else if (problems.size() < 6) problems.add(BuiltInRegistries.BLOCK.getKey(ground).getPath() + "@" + x + "," + y + "," + z);
                if (prevY != Integer.MIN_VALUE && Math.abs(y - prevY) > 1) {
                    bigSteps++;
                    if (problems.size() < 12) problems.add("step " + prevY + "->" + y + "@" + x + "," + z);
                }
                prevX = x;
                prevZ = z;
                prevY = y;
            }
            report.append(String.format(Locale.ROOT, "%s: %d/%d on trail, %d big steps %s; ", zone.id, onTrail, samples, bigSteps, problems));
            helper.assertTrue(samples > 400, zone.id + " trail too short: " + report);
            helper.assertTrue(bigSteps == 0, zone.id + " trail has steps over 1 block: " + report);
            helper.assertTrue(onTrail * 100 >= samples * 95, zone.id + " trail blocks missing: " + report);
        }
        CobbleSafari.LOGGER.info("[gametest] trail report: {}", report);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_hub", timeoutTicks = 400)
    public void hubSignsAndNpcs(GameTestHelper helper) {
        ServerLevel safari = safari(helper);
        ZoneConfig cfg = ZoneLayout.get().config();
        int g = cfg.hub.groundY;
        for (int cx = -2; cx <= 1; cx++) {
            for (int cz = -2; cz <= 1; cz++) safari.setChunkForced(cx, cz, true);
        }
        helper.assertTrue(safari.getBlockState(new BlockPos(0, g, 0)).is(Blocks.SEA_LANTERN), "arrival emblem (sea lantern) at hub centre");
        helper.assertTrue(safari.getBlockState(new BlockPos(7, g + 1, 7)).is(Blocks.STRIPPED_SPRUCE_LOG), "lodge corner pillar");
        helper.assertTrue(safari.getBlockState(new BlockPos(0, g + 13, 0)).is(Blocks.DARK_OAK_PLANKS), "lodge roof ridge cap");
        helper.assertTrue(safari.getBlockState(new BlockPos(0, g + 1, 0)).isAir(), "arrival point is free");
        helper.assertTrue(safari.getBlockState(new BlockPos(0, g + 2, 0)).isAir(), "arrival point has head room");

        int signs = 0;
        for (int i = 0; i < cfg.zones.size(); i++) {
            for (int dx = -24; dx <= 24 && signs <= i; dx++) {
                for (int dz = -24; dz <= 24; dz++) {
                    BlockPos pos = new BlockPos(dx, g + 2, dz);
                    if (safari.getBlockState(pos).getBlock() instanceof StandingSignBlock
                            && safari.getBlockEntity(pos) instanceof SignBlockEntity sign
                            && sign.getFrontText().getMessage(1, false).getString()
                            .equalsIgnoreCase(cfg.zones.get(i).name)) {
                        signs++;
                        break;
                    }
                }
            }
        }
        helper.assertTrue(signs == cfg.zones.size(), "one signpost per zone, found " + signs);

        // Entities load asynchronously after the chunks are forced.
        helper.runAfterDelay(100, () -> {
            List<Entity> npcs = safari.getEntities((Entity) null, new AABB(-12, g - 2, -12, 12, g + 6, 12),
                    e -> e.getTags().contains("cobblesafari_hub_npc"));
            for (int cx = -2; cx <= 1; cx++) {
                for (int cz = -2; cz <= 1; cz++) safari.setChunkForced(cx, cz, false);
            }
            helper.assertTrue(npcs.size() == 2, "expected the 2 hub NPCs, found " + npcs.size());
            helper.assertTrue(npcs.stream().allMatch(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("cobblemon:npc")),
                    "hub NPCs are Cobblemon NPCs");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_data")
    public void dataLoaded(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        helper.assertTrue(NPCClasses.getByIdentifier(CobbleSafari.id("safari_guide")) != null, "NPC class cobblesafari:safari_guide");
        helper.assertTrue(NPCClasses.getByIdentifier(CobbleSafari.id("quest_giver")) != null, "NPC class cobblesafari:quest_giver");
        helper.assertTrue(CobblemonScripts.INSTANCE.getScripts().containsKey(CobbleSafari.id("safari_guide")), "MoLang script safari_guide");
        helper.assertTrue(CobblemonScripts.INSTANCE.getScripts().containsKey(CobbleSafari.id("quest_giver")), "MoLang script quest_giver");
        for (String path : List.of("explore/forest", "explore/volcano", "capture/any", "capture/rare", "capture/scyther", "capture/zone_lake")) {
            helper.assertTrue(server.getAdvancements().get(CobbleSafari.id(path)) != null, "advancement cobblesafari:" + path);
        }
        for (ResourceLocation stat : List.of(SafariProgress.VISITS, SafariProgress.CAPTURES, SafariProgress.RARE_CAPTURES, SafariProgress.ZONES_DISCOVERED)) {
            helper.assertTrue(BuiltInRegistries.CUSTOM_STAT.containsKey(stat), "custom stat " + stat);
        }
        var biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        for (ZoneConfig.Zone zone : ZoneLayout.get().config().zones) {
            helper.assertTrue(biomes.containsKey(ResourceLocation.parse(zone.biome)), "biome " + zone.biome);
        }
        helper.assertTrue(SafariGameTests.class.getResourceAsStream("/cobblesafari_extras/ftbquests/safari_zone.snbt") != null,
                "bundled FTB Quests chapter");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(CobbleSafari.id("safari_portal")), "Safari Portal item");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_visit", timeoutTicks = 400)
    public void ticketVisitLifecycle(GameTestHelper helper) {
        SafariConfig cfg = ConfigManager.config();
        String ticket = cfg.ticket.item;
        boolean bypass = cfg.rules.creativeBypass;
        // The Academy mod is not in the test environment: paper stands in for the Safari Ticket.
        cfg.ticket.item = "minecraft:paper";
        cfg.rules.creativeBypass = false;

        TestPlayer player = spawnTester(helper, "safari_visitor", false);
        Vec3 origin = player.position();
        ServerLevel home = player.serverLevel();
        player.getInventory().add(new ItemStack(Items.PAPER, 2));
        player.payloads(Object.class);

        SessionManager.openEntryScreen(player);
        List<OpenEntryPayload> screens = player.payloads(OpenEntryPayload.class);
        helper.assertTrue(screens.size() == 1 && screens.get(0).canPayTicket() && screens.get(0).ticketsOwned() == 2,
                "gate screen offers the ticket");
        SessionManager.handleEntryChoice(player, 0);

        helper.assertTrue(SafariWorld.isSafari(player.level()), "player was teleported into the Safari");
        helper.assertTrue(player.blockPosition().distManhattan(new BlockPos(0, ZoneLayout.get().config().hub.groundY + 1, 0)) <= 2,
                "player arrived at the hub: " + player.blockPosition());
        helper.assertTrue(player.getInventory().countItem(Items.PAPER) == 1, "exactly one ticket was consumed");
        helper.assertTrue(countIssued(player) == 32, "32 Safari Balls issued, got " + countIssued(player));
        SafariSession session = SessionManager.session(player).orElse(null);
        helper.assertTrue(session != null && session.totalMs == 30L * 60_000L, "30 minute session created");
        List<SessionSyncPayload> hud = player.payloads(SessionSyncPayload.class);
        helper.assertTrue(!hud.isEmpty() && hud.get(hud.size() - 1).active(), "HUD was told the session is active");

        // Fast-forward to the last seconds; the once-per-second server check must end the visit.
        session.remainingMs = 2_500L;
        helper.runAfterDelay(120, () -> {
            try {
                helper.assertTrue(SessionManager.session(player).isEmpty(), "session cleared at 00:00");
                helper.assertTrue(player.level() == home, "player returned to their original dimension");
                helper.assertTrue(player.position().distanceTo(origin) < 1.5, "player returned to their original position");
                helper.assertTrue(countIssued(player) == 0, "issued Safari Balls were taken back");
                List<SessionSyncPayload> end = player.payloads(SessionSyncPayload.class);
                helper.assertTrue(!end.isEmpty() && !end.get(end.size() - 1).active(), "HUD was told the session ended");
                helper.assertTrue(player.saw("session has ended", "cobblesafari.message.end_expired"), "end-of-session message was shown");
                helper.succeed();
            } finally {
                cfg.ticket.item = ticket;
                cfg.rules.creativeBypass = bypass;
                cleanup(player);
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_gold", timeoutTicks = 200)
    public void goldPaymentAndOfflinePause(GameTestHelper helper) {
        SafariConfig cfg = ConfigManager.config();
        String gold = cfg.gold.item;
        boolean bypass = cfg.rules.creativeBypass;
        // Numismatic Overhaul is not in the test environment: a gold ingot stands in for the gold coin.
        cfg.gold.item = "minecraft:gold_ingot";
        cfg.rules.creativeBypass = false;
        TestPlayer player = spawnTester(helper, "safari_gold", false);
        try {
            if (FabricLoader.getInstance().isModLoaded("numismatic-overhaul")) {
                helper.assertTrue(NumismaticCompat.available(), "Numismatic API resolved");
                cfg.gold.item = gold;
                checkNumismatic(helper, player);
                cfg.gold.item = "minecraft:gold_ingot";
            }
            SessionManager.openEntryScreen(player);
            SessionManager.handleEntryChoice(player, 1);
            helper.assertFalse(SafariWorld.isSafari(player.level()), "no entry without Gold");
            helper.assertTrue(player.saw("gold"), "player told they need Gold");

            player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 1));
            SessionManager.openEntryScreen(player);
            SessionManager.handleEntryChoice(player, 1);
            helper.assertTrue(SafariWorld.isSafari(player.level()), "entered with 1 Gold");
            helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 0, "the Gold was taken");

            // A forged payment packet without an open gate screen is ignored.
            SessionManager.endSession(player, true, "left");
            player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 1));
            SessionManager.handleEntryChoice(player, 1);
            helper.assertFalse(SafariWorld.isSafari(player.level()), "payment packet without the gate screen is ignored");
            helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 1, "nothing charged for an ignored packet");

            // Offline pause: time spent disconnected must not be counted.
            SessionManager.openEntryScreen(player);
            SessionManager.handleEntryChoice(player, 1);
            SafariSession session = SessionManager.session(player).orElseThrow();
            session.lastTickMs = System.currentTimeMillis() - 600_000L; // last counted 10 minutes ago
            long before = session.remainingMs;
            SessionManager.onDisconnect(player);
            helper.assertTrue(session.lastTickMs == 0, "clock paused on disconnect");
            helper.assertTrue(before - session.remainingMs <= 2_000L, "at most 2 s counted at disconnect, counted " + (before - session.remainingMs));
            long paused = session.remainingMs;
            SessionManager.onJoin(player);
            helper.assertTrue(session.remainingMs == paused, "rejoining does not subtract offline time");
            helper.assertTrue(session.lastTickMs > 0, "clock resumed on join");
            helper.succeed();
        } finally {
            cfg.gold.item = gold;
            cfg.rules.creativeBypass = bypass;
            cleanup(player);
        }
    }

    private static void checkNumismatic(GameTestHelper helper, TestPlayer player) {
        Item coin = SafariPayment.item("numismatic-overhaul:gold_coin").orElseThrow();
        Item silver = SafariPayment.item("numismatic-overhaul:silver_coin").orElseThrow();
        long price = NumismaticCompat.goldValue();
        try {
            Object key = Class.forName("com.glisco.numismaticoverhaul.ModComponents").getField("CURRENCY").get(null);
            Object purse = Class.forName("org.ladysnake.cca.api.v3.component.ComponentKey")
                    .getMethod("get", Object.class).invoke(key, player);
            purse.getClass().getMethod("setValue", long.class).invoke(purse, price);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot seed test purse", error);
        }
        player.getInventory().add(new ItemStack(coin));
        helper.assertTrue(SafariPayment.charge(player, SafariPayment.Method.GOLD) == null
                && player.getInventory().countItem(coin) == 0 && NumismaticCompat.purseValue(player) == price,
                "gold item before purse");
        player.getInventory().add(new ItemStack(silver, 50));
        player.getInventory().add(new ItemStack(silver, 51));
        helper.assertTrue(SafariPayment.charge(player, SafariPayment.Method.GOLD) == null
                && NumismaticCompat.purseValue(player) == 0 && player.getInventory().countItem(silver) == 101,
                "purse before silver");
        helper.assertTrue(SafariPayment.charge(player, SafariPayment.Method.GOLD) == null
                && NumismaticCompat.inventoryCoinValue(player) == price / 100, "change from silver coins");
        player.getInventory().clearContent();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_extension", timeoutTicks = 200)
    public void extendVisitAndResume(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_extend", false);
        SafariConfig cfg = ConfigManager.config();
        String oldTicket = cfg.ticket.item;
        try {
            cfg.ticket.item = "minecraft:paper";
            player.getInventory().add(new ItemStack(Items.PAPER, 2));
            SessionManager.startSession(player, 90_000L);
            SafariSession original = SessionManager.session(player).orElseThrow();
            SafariProgress.onCapture(player, "scyther", "forest", false);
            SafariProgress.onCapture(player, "eevee", "grasslands", true);
            original.warningsSent.add(120);
            Vec3 before = player.position();
            helper.assertTrue(SessionManager.openExtensionScreen(player), "extension offered during a visit");
            helper.assertTrue(player.payloads(OpenEntryPayload.class).getFirst().extension(), "extension marked in the payment UI");
            SessionManager.handleEntryChoice(player, 0);
            SessionManager.handleEntryChoice(player, 0);
            helper.assertTrue(original.remainingMs == 1_890_000L && !original.warningsSent.contains(120),
                    "one extension, future warnings rearmed");
            helper.assertTrue(player.getInventory().countItem(Items.PAPER) == 1 && countIssued(player) == 32,
                    "one charge and no second ball allowance");
            helper.assertTrue(player.position().equals(before) && stat(player, SafariProgress.VISITS) == 1,
                    "no teleport or extra visit");
            SafariSession loaded = SafariSession.load(original.save());
            helper.assertTrue(loaded.captures == 2 && loaded.rareCaptures == 2 && loaded.shinyCaptures == 1
                    && loaded.remainingMs == original.remainingMs, "visit summary survives saving");
            SessionManager.openExtensionScreen(player);
            SessionManager.endSession(player, true, "left");
            SessionManager.handleEntryChoice(player, 0);
            helper.assertTrue(player.getInventory().countItem(Items.PAPER) == 1 && SessionManager.session(player).isEmpty(),
                    "expired offer cannot start another visit");
            helper.succeed();
        } finally {
            cfg.ticket.item = oldTicket;
            cleanup(player);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_payment", timeoutTicks = 200)
    public void inventoryAndTimerGuards(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_slots", false);
        SafariConfig cfg = ConfigManager.config();
        String oldGold = cfg.gold.item;
        try {
            cfg.gold.item = "minecraft:gold_ingot";
            for (int i = 0; i < player.getInventory().items.size(); i++)
                player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            player.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 2));
            SessionManager.openEntryScreen(player);
            SessionManager.handleEntryChoice(player, 1);
            helper.assertTrue(SessionManager.session(player).isEmpty() && player.getInventory().countItem(Items.GOLD_INGOT) == 2,
                    "full inventory refused before charging");
            player.getInventory().setItem(1, ItemStack.EMPTY);
            SessionManager.openEntryScreen(player);
            SessionManager.handleEntryChoice(player, 1);
            SafariSession visit = SessionManager.session(player).orElseThrow();
            visit.remainingMs = 100;
            visit.lastTickMs = System.currentTimeMillis() - 500;
            SessionManager.onDisconnect(player);
            SessionManager.onJoin(player);
            helper.assertTrue(!SafariWorld.isSafari(player.level()) && SessionManager.session(player).isEmpty()
                    && countIssued(player) == 0, "logging out cannot refill the last second");
            helper.succeed();
        } finally {
            cfg.gold.item = oldGold;
            cleanup(player);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_rules", timeoutTicks = 400)
    public void academyRules(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_rules", false);
        ServerLevel home = player.serverLevel();
        SessionManager.startSession(player, 600_000L);
        ServerLevel safari = player.serverLevel();
        helper.assertTrue(SafariWorld.isSafari(safari), "free session (admin grant) enters the Safari");
        try {
            // Only Safari Balls.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("cobblemon:poke_ball")));
            helper.assertTrue(UseItemCallback.EVENT.invoker().interact(player, safari, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL,
                    "a Poke Ball cannot be thrown in the Safari");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("cobblemon:safari_ball")));
            helper.assertTrue(UseItemCallback.EVENT.invoker().interact(player, safari, InteractionHand.MAIN_HAND).getResult() == InteractionResult.PASS,
                    "a Safari Ball can be thrown");

            // Protected terrain.
            BlockPos below = player.blockPosition().below();
            helper.assertFalse(PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(safari, player, below, safari.getBlockState(below), null),
                    "blocks cannot be broken in the Safari");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below), Direction.UP, below, false);
            helper.assertTrue(UseBlockCallback.EVENT.invoker().interact(player, safari, InteractionHand.MAIN_HAND, hit) == InteractionResult.FAIL,
                    "blocks cannot be placed in the Safari");

            // No battles: a real Cobblemon wild battle is refused by BATTLE_STARTED_PRE.
            Cobblemon.INSTANCE.getStorage().getParty(player).add(PokemonProperties.Companion.parse("pikachu level=10").create());
            PokemonEntity wild = PokemonProperties.Companion.parse("magikarp level=5").createEntity(safari);
            wild.moveTo(player.getX() + 2, player.getY(), player.getZ(), 0.0f, 0.0f);
            safari.addFreshEntity(wild);
            BattleBuilder.INSTANCE.pve(player, wild);
            helper.assertTrue(BattleRegistry.getBattleByParticipatingPlayer(player) == null, "battle was blocked");
            helper.assertTrue(player.saw("battles are not allowed", "cobblesafari.rule.no_battles"), "player told battles are not allowed");
            wild.discard();

            // A missed Safari Ball dropped as an item inside the Safari is re-marked as issued
            // (checked below, once the entity is tracked).
            ItemEntity dropped = new ItemEntity(safari, player.getX(), player.getY(), player.getZ(), new ItemStack(item("cobblemon:safari_ball")));
            dropped.setPickUpDelay(32767);
            safari.addFreshEntity(dropped);
            ItemEntity personal = new ItemEntity(safari, player.getX(), player.getY(), player.getZ(), new ItemStack(item("cobblemon:safari_ball")));
            personal.setThrower(player);
            personal.setPickUpDelay(32767);
            safari.addFreshEntity(personal);

            // The entity is only tracked once its chunk is ticking, which can take a while on a fresh world.
            awaitThen(helper, 200, () -> SessionManager.isIssued(dropped.getItem()), () -> {
                helper.assertTrue(SessionManager.isIssued(dropped.getItem()), "dropped Safari Ball re-marked as issued");
                helper.assertFalse(SessionManager.isIssued(personal.getItem()), "personal Safari Ball dropped by the player stays personal");
                personal.discard();
                dropped.discard();
                leaveSafariChecks(helper, player, home, safari);
            });
        } catch (RuntimeException e) {
            cleanup(player);
            throw e;
        }
    }

    private static void leaveSafariChecks(GameTestHelper helper, TestPlayer player, ServerLevel home, ServerLevel safari) {
        {
            // Leaving the Safari by another way ends the session.
            player.teleportTo(home, player.getX(), 0, player.getZ(), 0.0f, 0.0f);
            helper.assertTrue(SessionManager.session(player).isEmpty(), "leaving the dimension ends the session");

            // An issued ball smuggled out is confiscated when used.
            player.setItemInHand(InteractionHand.MAIN_HAND, SessionManager.markIssued(new ItemStack(item("cobblemon:safari_ball"), 3)));
            helper.assertTrue(UseItemCallback.EVENT.invoker().interact(player, home, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL,
                    "issued ball unusable outside");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "issued ball confiscated outside the Safari");

            // Without a session, a non-op player is sent out of the Safari.
            player.teleportTo(safari, 0.5, ZoneLayout.get().config().hub.groundY + 1, 0.5, 0.0f, 0.0f);
            helper.runAfterDelay(60, () -> {
                try {
                    helper.assertFalse(SafariWorld.isSafari(player.level()), "players without a session are sent back");
                    helper.succeed();
                } finally {
                    cleanup(player);
                }
            });
        }
    }

    /** Runs {@code then} as soon as {@code condition} holds, or after {@code maxTicks} at the latest. */
    static void awaitThen(GameTestHelper helper, int maxTicks, java.util.function.BooleanSupplier condition, Runnable then) {
        if (maxTicks <= 0 || condition.getAsBoolean()) {
            then.run();
            return;
        }
        helper.runAfterDelay(1, () -> awaitThen(helper, maxTicks - 1, condition, then));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_portal")
    public void creativeOnlyPortal(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_portal", false);
        try {
            helper.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
            BlockPos target = helper.absolutePos(new BlockPos(2, 1, 2));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SafariBlocks.SAFARI_PORTAL_ITEM));
            SafariBlocks.SAFARI_PORTAL_ITEM.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            helper.assertFalse(helper.getLevel().getBlockState(target.above()).is(SafariBlocks.SAFARI_PORTAL), "survival players cannot place the portal");

            player.getAbilities().instabuild = true;
            SafariBlocks.SAFARI_PORTAL_ITEM.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            helper.assertTrue(helper.getLevel().getBlockState(target.above()).is(SafariBlocks.SAFARI_PORTAL), "creative players can place the portal");
            player.getAbilities().instabuild = false;

            player.payloads(Object.class);
            BlockState portal = helper.getLevel().getBlockState(target.above());
            portal.entityInside(helper.getLevel(), target.above(), player);
            helper.assertTrue(player.payloads(OpenEntryPayload.class).size() == 1, "walking into the portal opens the gate screen");
            portal.entityInside(helper.getLevel(), target.above(), player);
            helper.assertTrue(player.payloads(OpenEntryPayload.class).isEmpty(), "standing in the portal does not re-open it");
            helper.succeed();
        } finally {
            cleanup(player);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_progress", timeoutTicks = 300)
    public void questProgress(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_quester", false);
        SessionManager.startSession(player, 600_000L);
        ServerLevel safari = player.serverLevel();
        try {
            SafariProgress.onCapture(player, "scyther", "forest", false);
            SafariProgress.onCapture(player, "caterpie", "forest", false);
            helper.assertTrue(stat(player, SafariProgress.CAPTURES) == 2, "capture stat counts every catch");
            helper.assertTrue(stat(player, SafariProgress.RARE_CAPTURES) == 1, "rare stat counts Scyther only");
            helper.assertTrue(advancementDone(player, "capture/any"), "capture/any advancement");
            helper.assertTrue(advancementDone(player, "capture/scyther"), "capture/scyther advancement");
            helper.assertTrue(advancementDone(player, "capture/rare"), "capture/rare advancement");
            helper.assertTrue(advancementDone(player, "capture/zone_forest"), "capture/zone_forest advancement");
            helper.assertFalse(advancementDone(player, "capture/snorlax"), "no Snorlax advancement");
            helper.assertTrue(stat(player, SafariProgress.VISITS) == 1, "visit stat");
        } catch (RuntimeException e) {
            cleanup(player);
            throw e;
        }
        // Walk into the Forest zone and let the once-per-second check notice.
        BlockPos forest = zonePoint(safari, 1, 200, 0.0);
        player.teleportTo(safari, forest.getX() + 0.5, forest.getY(), forest.getZ() + 0.5, 0.0f, 0.0f);
        helper.runAfterDelay(60, () -> {
            try {
                helper.assertTrue(SafariData.get(player.server).discovered(player.getUUID()).contains("forest"), "Forest discovered");
                helper.assertTrue(advancementDone(player, "explore/forest"), "explore/forest advancement");
                helper.assertTrue(stat(player, SafariProgress.ZONES_DISCOVERED) >= 1, "zones discovered stat");
                helper.succeed();
            } finally {
                cleanup(player);
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_npcs", timeoutTicks = 300)
    public void npcsOpenMenus(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_npcs", false);
        SessionManager.startSession(player, 600_000L);
        ServerLevel safari = player.serverLevel();
        int g = ZoneLayout.get().config().hub.groundY;
        safari.setChunkForced(0, 0, true);
        safari.setChunkForced(-1, -1, true);
        safari.setChunkForced(-1, 0, true);
        safari.setChunkForced(0, -1, true);
        helper.runAfterDelay(100, () -> {
            try {
                Predicate<Entity> hubNpc = e -> e.getTags().contains("cobblesafari_hub_npc");
                List<Entity> npcs = safari.getEntities((Entity) null, new AABB(-12, g - 2, -12, 12, g + 6, 12), hubNpc);
                helper.assertTrue(npcs.size() == 2, "found the hub NPCs: " + npcs.size());
                Entity guide = npcs.stream().min((a, b) -> Double.compare(a.getZ(), b.getZ())).orElseThrow(); // north one
                Entity ranger = npcs.stream().max((a, b) -> Double.compare(a.getZ(), b.getZ())).orElseThrow();

                player.payloads(Object.class);
                player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "cobblesafari menu");
                helper.assertTrue(player.payloads(OpenGuidePayload.class).size() == 1, "/cobblesafari menu opens the Safari screen");

                player.messages.clear();
                var interaction = guide.interact(player, InteractionHand.MAIN_HAND);
                List<OpenGuidePayload> menus = player.payloads(OpenGuidePayload.class);
                String npcInfo = guide instanceof com.cobblemon.mod.common.entity.npc.NPCEntity npc
                        ? npc.getNpc().getId() + " interaction=" + (npc.getNpc().getInteraction() == null ? "null" : npc.getNpc().getInteraction().getType())
                        : guide.getClass().getName();
                helper.assertTrue(menus.size() == 1, "Safari NPC -> MoLang script -> /cobblesafari menu -> Safari screen; result="
                        + interaction + " npc=" + npcInfo + " messages=" + player.messages + " in safari=" + SafariWorld.isSafari(player.level()));
                helper.assertTrue(menus.get(0).zones().size() == 8 && menus.get(0).totalMs() == 600_000L, "screen shows the 8 zones and the session");

                ranger.interact(player, InteractionHand.MAIN_HAND);
                if (FabricLoader.getInstance().isModLoaded("ftbquests")) {
                    try {
                        long id = Long.parseUnsignedLong(ConfigManager.config().questChapterId, 16);
                        Class<?> book = Class.forName("dev.ftb.mods.ftbquests.quest.ServerQuestFile");
                        Object file = book.getField("INSTANCE").get(null);
                        helper.assertTrue(book.getMethod("getChapter", long.class).invoke(file, id) != null,
                                "FTB loaded the Safari chapter");
                        Class<?> packet = Class.forName("dev.ftb.mods.ftbquests.net.OpenQuestBookMessage");
                        var type = (CustomPacketPayload.Type<?>) packet.getField("TYPE").get(null);
                        var sent = player.payloads(CustomPacketPayload.class);
                        CustomPacketPayload message = sent.stream().filter(p -> p.type().id().equals(type.id()))
                                .findFirst().orElseThrow(() -> new IllegalStateException("Ranger did not send " + type.id()
                                        + ", received " + sent.stream().map(p -> p.type().id()).toList() + " " + player.messages));
                        Object decoded = message;
                        if (!packet.isInstance(message)) {
                            // Architectury sends a BufCustomPacketPayload containing the encoded FTB message.
                            byte[] bytes = (byte[]) message.getClass().getMethod("payload").invoke(message);
                            @SuppressWarnings("unchecked")
                            var codec = (StreamCodec<FriendlyByteBuf, ?>) packet.getField("STREAM_CODEC").get(null);
                            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
                            try {
                                decoded = codec.decode(buffer);
                            } finally {
                                buffer.release();
                            }
                        }
                        helper.assertTrue((long) packet.getMethod("id").invoke(decoded) == id, "Ranger opened the Safari chapter");
                    } catch (ReflectiveOperationException error) {
                        throw new IllegalStateException("Cannot inspect FTB Quests", error);
                    }
                } else {
                    helper.assertTrue(player.saw("FTB Quests is not installed", "cobblesafari.quests.no_ftb"),
                            "Quest NPC -> /cobblesafari quests (FTB Quests is absent in the test server)");
                }
                helper.succeed();
            } finally {
                safari.setChunkForced(0, 0, false);
                safari.setChunkForced(-1, -1, false);
                safari.setChunkForced(-1, 0, false);
                safari.setChunkForced(0, -1, false);
                cleanup(player);
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_spawns", timeoutTicks = 1200)
    public void pokemonSpawnPerZone(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_spawns", false);
        SessionManager.startSession(player, 3_600_000L);
        ServerLevel safari = player.serverLevel();
        MinecraftServer server = player.server;
        Set<String> foreign = Set.of("pidgey", "rattata", "zubat", "spearow", "bidoof", "starly", "wurmple", "sentret");
        StringBuilder report = new StringBuilder();
        try {
            List<ZoneConfig.Zone> zones = ZoneLayout.get().config().zones;
            for (int i = 0; i < zones.size(); i++) {
                ZoneConfig.Zone zone = zones.get(i);
                BlockPos pos = zonePoint(safari, i, 250, 0.0);
                player.teleportTo(safari, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0f, 0.0f);
                player.messages.clear();
                for (String bucket : List.of("common", "uncommon", "rare", "ultra-rare")) {
                    server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "checkspawn " + bucket);
                }
                String all = String.join(" | ", player.messages).toLowerCase(Locale.ROOT);
                // Species ids are the names without spaces and punctuation (Iron Valiant: ironvaliant, Jangmo-o: jangmoo).
                String names = all.replaceAll("[ .'-]", "");
                Set<String> pool = poolSpecies(zone.id);
                List<String> seen = pool.stream().filter(names::contains).sorted().toList();
                List<String> leaked = foreign.stream().filter(names::contains).toList();
                report.append(zone.id).append(": ").append(seen).append("; ");
                helper.assertTrue(!seen.isEmpty(), zone.id + " should offer its own Pokemon, checkspawn said: " + all);
                helper.assertTrue(leaked.isEmpty(), zone.id + " leaked Pokemon from the main world: " + leaked);
            }
            CobbleSafari.LOGGER.info("[gametest] spawn report: {}", report);
            helper.succeed();
        } finally {
            cleanup(player);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "cobblesafari_fence", timeoutTicks = 200)
    public void edgeFenceAndDeath(GameTestHelper helper) {
        TestPlayer player = spawnTester(helper, "safari_fence", false);
        SessionManager.startSession(player, 600_000L);
        ServerLevel safari = player.serverLevel();
        ZoneConfig cfg = ZoneLayout.get().config();
        BlockPos edge = new BlockPos(cfg.outerRadius - 30, 0, 0);
        safari.getChunk(edge.getX() >> 4, 0);
        player.teleportTo(safari, edge.getX() + 0.5, safari.getHeight(Heightmap.Types.MOTION_BLOCKING, edge.getX(), 0) + 1, 0.5, 0.0f, 0.0f);
        helper.runAfterDelay(60, () -> {
            try {
                helper.assertTrue(SafariWorld.isSafari(player.level()), "still in the Safari");
                helper.assertTrue(player.getX() < cfg.outerRadius - cfg.borderWidth, "pushed back inside the fence, x=" + player.getX());
                helper.assertTrue(SessionManager.session(player).isPresent(), "session kept after the fence push");

                // Dying in the Safari ends the visit on respawn.
                player.kill();
                ServerPlayer respawned = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
                helper.assertFalse(SafariWorld.isSafari(respawned.level()), "respawned outside the Safari");
                helper.assertTrue(SafariData.get(player.server).sessions.get(player.getUUID()) == null, "death ended the session");
                helper.succeed();
            } finally {
                SafariData.get(player.server).sessions.remove(player.getUUID());
                ServerPlayer current = player.server.getPlayerList().getPlayer(player.getUUID());
                if (current != null) player.server.getPlayerList().remove(current);
            }
        });
    }
}
