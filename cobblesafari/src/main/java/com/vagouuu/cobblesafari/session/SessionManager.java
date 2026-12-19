package com.vagouuu.cobblesafari.session;

import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.SafariConfig;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import com.vagouuu.cobblesafari.config.ZoneText;
import com.vagouuu.cobblesafari.net.OpenEntryPayload;
import com.vagouuu.cobblesafari.net.OpenGuidePayload;
import com.vagouuu.cobblesafari.net.SessionSyncPayload;
import com.vagouuu.cobblesafari.progress.SafariProgress;
import com.vagouuu.cobblesafari.world.SafariWorld;
import com.vagouuu.cobblesafari.world.ZoneLayout;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative Safari sessions.
 * <p>
 * Work is done once per second and only for players standing in the Safari dimension
 * (plus event hooks for joins, leaves, deaths and dimension changes), so the cost is
 * independent of how many players are elsewhere on the server.
 */
public final class SessionManager {
    public static final String ISSUED_TAG = "cobblesafari_issued";
    /** Never count more than this much wall-clock time per step (server pause / lag spike protection). */
    private static final long MAX_STEP_MS = 2_000L;

    private static int tickCounter;
    /** Players who opened the gate screen recently (anti-spoofing for the payment packet). */
    private record Offer(long expires, ServerLevel level, BlockPos origin, SafariConfig config, SafariSession visit) {}
    private static final Map<UUID, Offer> pendingEntry = new HashMap<>();
    private static final Map<UUID, Long> portalCooldown = new HashMap<>();
    /** Last tick (wall-clock) each player was seen inside a portal block. */
    private static final Map<UUID, Long> portalContact = new HashMap<>();

    private SessionManager() {
    }

    // ------------------------------------------------------------------ queries

    public static Optional<SafariSession> session(ServerPlayer player) {
        return Optional.ofNullable(SafariData.get(player.server).sessions.get(player.getUUID()));
    }

    public static boolean isExempt(ServerPlayer player) {
        return ConfigManager.config().rules.creativeBypass && (player.isCreative() || player.isSpectator());
    }

    // ------------------------------------------------------------- gate screen

    /**
     * Called every tick a player stands in a Safari Portal ({@code walkedIn}) or when they use it.
     * Walking in only opens the screen on first contact, so closing it while still standing in
     * the portal does not immediately re-open it.
     */
    public static void onPortal(ServerPlayer player, boolean walkedIn) {
        long now = System.currentTimeMillis();
        if (walkedIn) {
            Long lastContact = portalContact.put(player.getUUID(), now);
            if (lastContact != null && now - lastContact < 1_000L) return;
        }
        Long until = portalCooldown.get(player.getUUID());
        if (until != null && until > now) return;
        portalCooldown.put(player.getUUID(), now + ConfigManager.config().portalScreenCooldownSeconds * 1000L);

        if (SafariWorld.isSafari(player.level())) {
            openGuide(player);
        } else {
            openEntryScreen(player);
        }
    }

    public static void openEntryScreen(ServerPlayer player) {
        openPaymentScreen(player, null);
    }

    public static boolean openExtensionScreen(ServerPlayer player) {
        SafariSession visit = session(player).orElse(null);
        if (visit == null || !SafariWorld.isSafari(player.level())) {
            player.displayClientMessage(Component.translatable("cobblesafari.command.no_session"), false);
            return false;
        }
        if (!ConfigManager.config().allowTimeExtension) {
            player.displayClientMessage(Component.translatable("cobblesafari.entry.extension_disabled"), false);
            return false;
        }
        openPaymentScreen(player, visit);
        return true;
    }

    private static void openPaymentScreen(ServerPlayer player, SafariSession visit) {
        SafariConfig cfg = ConfigManager.config();
        pendingEntry.put(player.getUUID(), new Offer(System.currentTimeMillis() + 120_000L,
                player.serverLevel(), player.blockPosition(), cfg, visit));
        ServerPlayNetworking.send(player, new OpenEntryPayload(
                cfg.ticket.enabled && (isExempt(player) || SafariPayment.item(SafariPayment.ticketId()).isPresent()),
                SafariPayment.ticketId(), cfg.ticket.cost, SafariPayment.ticketCount(player),
                SafariPayment.canPayTicket(player) || isExempt(player),
                cfg.gold.enabled && (isExempt(player) || SafariPayment.item(cfg.gold.item).isPresent()
                        || com.vagouuu.cobblesafari.compat.NumismaticCompat.available()), cfg.gold.item, cfg.gold.cost,
                SafariPayment.canPayGold(player) || isExempt(player),
                cfg.sessionDurationMinutes, visit == null ? cfg.safariBalls.issuedOnEntry : 0, visit != null));
    }

    /** Payment packet from the gate screen. */
    public static void handleEntryChoice(ServerPlayer player, int method) {
        Offer offer = pendingEntry.remove(player.getUUID());
        if (offer == null || !player.isAlive()) return;
        SafariConfig cfg = ConfigManager.config();
        boolean extension = offer.visit != null;
        if (offer.expires < System.currentTimeMillis() || offer.level != player.level()
                || !offer.origin.closerThan(player.blockPosition(), 8) || offer.config != cfg
                || extension != SafariWorld.isSafari(player.level()) || session(player).orElse(null) != offer.visit
                || (extension && (!cfg.allowTimeExtension || offer.visit.remainingMs <= 0))) {
            player.displayClientMessage(Component.translatable("cobblesafari.entry.expired").withStyle(ChatFormatting.RED), false);
            return;
        }
        if (method < 0 || method >= SafariPayment.Method.values().length) return;
        if (SafariWorld.level(player.server) == null) {
            // Never take payment for a Safari that cannot be entered.
            player.displayClientMessage(Component.translatable("cobblesafari.error.no_dimension").withStyle(ChatFormatting.RED), false);
            return;
        }

        if (!extension && !canReceiveBalls(player)) return;
        Component error = SafariPayment.charge(player, SafariPayment.Method.values()[method]);
        if (error != null) {
            player.displayClientMessage(error.copy().withStyle(ChatFormatting.RED), false);
            return;
        }
        long duration = cfg.sessionDurationMinutes * 60_000L;
        if (extension) {
            addTime(player, duration);
            player.displayClientMessage(Component.translatable("cobblesafari.message.extended",
                    cfg.sessionDurationMinutes, formatTime(offer.visit.remainingMs)).withStyle(ChatFormatting.GREEN), false);
        } else {
            startSession(player, duration);
        }
    }

    // ----------------------------------------------------------- start / stop

    /** Creates a session (payment already taken) and teleports the player to the hub. */
    public static boolean startSession(ServerPlayer player, long durationMs) {
        if (!player.isAlive() || durationMs <= 0 || session(player).isPresent()
                || SafariWorld.isSafari(player.level()) || !canReceiveBalls(player)) return false;
        pendingEntry.remove(player.getUUID());
        MinecraftServer server = player.server;
        ServerLevel safari = SafariWorld.level(server);
        if (safari == null) {
            player.displayClientMessage(Component.translatable("cobblesafari.error.no_dimension").withStyle(ChatFormatting.RED), false);
            return false;
        }
        SafariData data = SafariData.get(server);
        SafariSession session = new SafariSession(player.getUUID());
        session.totalMs = durationMs;
        session.remainingMs = durationMs;
        for (int seconds : ConfigManager.config().warningSeconds) {
            if (seconds * 1000L > durationMs) session.warningsSent.add(seconds);
        }
        session.startedAtEpochMs = System.currentTimeMillis();
        session.returnDimension = player.level().dimension().location().toString();
        session.returnX = player.getX();
        session.returnY = player.getY();
        session.returnZ = player.getZ();
        session.returnYaw = player.getYRot();
        session.returnPitch = player.getXRot();
        session.lastTickMs = System.currentTimeMillis();
        data.sessions.put(player.getUUID(), session);
        data.setDirty();

        ZoneConfig.Hub hub = ZoneLayout.get().config().hub;
        player.stopRiding();
        player.teleportTo(safari,
                hub.arrival[0] + 0.5, hub.groundY + hub.arrival[1], hub.arrival[2] + 0.5,
                hub.arrivalYaw, 0.0f);

        giveSafariBalls(player);
        SafariProgress.onSafariVisit(player);
        sync(player, session);
        title(player, Component.translatable("cobblesafari.title.welcome").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.translatable("cobblesafari.title.welcome_sub", durationMs / 60_000L));
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.8f, 1.2f);
        player.displayClientMessage(Component.translatable("cobblesafari.message.rules").withStyle(ChatFormatting.YELLOW), false);
        return true;
    }

    /**
     * Ends a session. If {@code teleport} is true the player is returned to where they entered from.
     * {@code reason} is a translation key suffix: expired / left / exited / admin.
     */
    public static void endSession(ServerPlayer player, boolean teleport, String reason) {
        SafariData data = SafariData.get(player.server);
        SafariSession session = data.sessions.remove(player.getUUID());
        data.setDirty();
        if (session == null) return;

        pendingEntry.remove(player.getUUID());
        removeIssuedBalls(player);
        if (teleport) returnPlayer(player, session);

        ServerPlayNetworking.send(player, SessionSyncPayload.INACTIVE);
        title(player, Component.translatable("cobblesafari.title.end").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.translatable("cobblesafari.title.end_" + reason));
        player.displayClientMessage(Component.translatable("cobblesafari.message.end_" + reason).withStyle(ChatFormatting.YELLOW), false);
        player.displayClientMessage(Component.translatable("cobblesafari.message.summary",
                session.captures, session.rareCaptures, session.shinyCaptures, session.newZones).withStyle(ChatFormatting.AQUA), false);
        player.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.MASTER, 1.0f, 1.0f);
    }

    private static void returnPlayer(ServerPlayer player, SafariSession session) {
        MinecraftServer server = player.server;
        ResourceLocation dim = ResourceLocation.tryParse(session.returnDimension);
        ServerLevel target = dim == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        player.stopRiding();
        if (target == null || SafariWorld.isSafari(target)) {
            sendToWorldSpawn(player);
            return;
        }
        player.teleportTo(target, session.returnX, session.returnY, session.returnZ, session.returnYaw, session.returnPitch);
        // The return spot may be the portal itself. Wait until the player steps out before reopening.
        portalContact.put(player.getUUID(), System.currentTimeMillis());
    }

    private static void sendToWorldSpawn(ServerPlayer player) {
        ServerLevel overworld = player.server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot(), 0.0f);
    }

    /** Adds (or removes, with a negative value) time to an active session. */
    public static boolean addTime(ServerPlayer player, long deltaMs) {
        Optional<SafariSession> opt = session(player);
        if (opt.isEmpty()) return false;
        SafariSession session = opt.get();
        if (session.remainingMs + deltaMs <= 0) {
            endSession(player, true, "expired");
            return true;
        }
        session.remainingMs += deltaMs;
        session.totalMs = Math.max(session.totalMs, session.remainingMs);
        session.warningsSent.removeIf(seconds -> seconds * 1000L < session.remainingMs);
        SafariData.get(player.server).setDirty();
        sync(player, session);
        return true;
    }

    // -------------------------------------------------------------- Safari Balls

    private static boolean canReceiveBalls(ServerPlayer player) {
        SafariConfig cfg = ConfigManager.config();
        if (cfg.safariBalls.issuedOnEntry <= 0) return true;
        Item ball = SafariPayment.item(cfg.safariBalls.item).orElse(null);
        if (!(ball instanceof com.cobblemon.mod.common.item.PokeBallItem)
                || (cfg.rules.onlySafariBalls && !cfg.safariBalls.allowedBalls.contains(cfg.safariBalls.item))) {
            player.displayClientMessage(Component.translatable("cobblesafari.entry.balls_unavailable").withStyle(ChatFormatting.RED), false);
            return false;
        }
        int needed = (cfg.safariBalls.issuedOnEntry - 1) / ball.getDefaultMaxStackSize() + 1;
        long free = player.getInventory().items.stream().filter(ItemStack::isEmpty).count();
        if (free >= needed) return true;
        player.displayClientMessage(Component.translatable("cobblesafari.entry.inventory_full", needed - free)
                .withStyle(ChatFormatting.RED), false);
        return false;
    }

    private static void giveSafariBalls(ServerPlayer player) {
        SafariConfig.SafariBalls cfg = ConfigManager.config().safariBalls;
        Optional<Item> ball = SafariPayment.item(cfg.item);
        if (ball.isEmpty() || cfg.issuedOnEntry <= 0) return;
        int left = cfg.issuedOnEntry;
        while (left > 0) {
            int count = Math.min(left, ball.get().getDefaultMaxStackSize());
            player.getInventory().placeItemBackInInventory(markIssued(new ItemStack(ball.get(), count)));
            left -= count;
        }
    }

    /** Tags a Safari Ball as handed out at the gate (taken back on exit, unusable outside the Safari). */
    public static ItemStack markIssued(ItemStack stack) {
        CompoundTag marker = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        marker.putBoolean(ISSUED_TAG, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(marker));
        ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        if (lore.lines().size() < ItemLore.MAX_LINES) {
            stack.set(DataComponents.LORE, lore.withLineAdded(
                    Component.translatable("cobblesafari.item.issued_lore").withStyle(ChatFormatting.GOLD)));
        }
        return stack;
    }

    public static boolean isIssued(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(ISSUED_TAG);
    }

    public static int countSafariBalls(ServerPlayer player) {
        Optional<Item> ball = SafariPayment.item(ConfigManager.config().safariBalls.item);
        return ball.isPresent() ? player.getInventory().countItem(ball.get()) : 0;
    }

    private static void removeIssuedBalls(ServerPlayer player) {
        if (!ConfigManager.config().safariBalls.removeIssuedOnExit) return;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isIssued(inventory.getItem(i))) inventory.setItem(i, ItemStack.EMPTY);
        }
        var craftSlots = player.inventoryMenu.getCraftSlots();
        for (int i = 0; i < craftSlots.getContainerSize(); i++) {
            if (isIssued(craftSlots.getItem(i))) craftSlots.setItem(i, ItemStack.EMPTY);
        }
        if (isIssued(player.containerMenu.getCarried())) player.containerMenu.setCarried(ItemStack.EMPTY);
        player.inventoryMenu.broadcastChanges();
    }

    // -------------------------------------------------------------------- ticking

    /** END_SERVER_TICK: does real work once per second. */
    public static void tick(MinecraftServer server) {
        if (++tickCounter % 20 != 0) return;
        ServerLevel safari = SafariWorld.level(server);
        if (safari == null || safari.players().isEmpty()) return;

        SafariData data = SafariData.get(server);
        SafariConfig cfg = ConfigManager.config();
        boolean resync = tickCounter % (20 * Math.max(1, cfg.hudSyncIntervalSeconds)) == 0;
        long now = System.currentTimeMillis();
        ZoneLayout layout = ZoneLayout.get();

        // Copy: ending a session teleports the player out of this list.
        for (ServerPlayer player : new ArrayList<>(safari.players())) {
            // On the death screen: the respawn handler ends the visit, so don't count time or teleport.
            if (!player.isAlive()) continue;
            SafariSession session = data.sessions.get(player.getUUID());
            if (session == null) {
                if (!isExempt(player) && !player.hasPermissions(2)) {
                    player.displayClientMessage(Component.translatable("cobblesafari.message.no_session").withStyle(ChatFormatting.RED), false);
                    sendToWorldSpawn(player);
                }
                continue;
            }

            if (session.lastTickMs == 0) session.lastTickMs = now;
            long step = Math.min(MAX_STEP_MS, Math.max(0, now - session.lastTickMs));
            session.lastTickMs = now;
            session.remainingMs -= step;
            data.setDirty();

            if (session.remainingMs <= 0) {
                endSession(player, true, "expired");
                continue;
            }

            warnings(player, session, cfg);
            keepInsideFence(player, layout);
            boolean zoneChanged = trackZone(player, session, layout, data);
            if (resync || zoneChanged) sync(player, session);
        }
    }

    private static void warnings(ServerPlayer player, SafariSession session, SafariConfig cfg) {
        Integer fire = null;
        for (int seconds : cfg.warningSeconds) {
            if (session.remainingMs <= seconds * 1000L && !session.warningsSent.contains(seconds)) {
                session.warningsSent.add(seconds);
                if (fire == null || seconds < fire) fire = seconds;
            }
        }
        if (fire == null) return;
        int seconds = fire;
        Component time = Component.literal(formatTime(seconds * 1000L)).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
        if (seconds <= 10) {
            title(player, Component.literal(String.valueOf(seconds)).withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.translatable("cobblesafari.title.hurry"));
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 0.7f, 0.6f);
        } else {
            player.displayClientMessage(Component.translatable("cobblesafari.message.warning", time).withStyle(ChatFormatting.GOLD), false);
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 0.8f, 1.0f);
        }
        sync(player, session);
    }

    private static void keepInsideFence(ServerPlayer player, ZoneLayout layout) {
        if (!layout.isOutsidePlayableArea(player.getX(), player.getZ())) return;
        double r = Math.sqrt(player.getX() * player.getX() + player.getZ() * player.getZ());
        double target = layout.config().outerRadius - layout.config().borderWidth - 8.0;
        double scale = target / Math.max(1.0, r);
        double x = player.getX() * scale;
        double z = player.getZ() * scale;
        ServerLevel level = player.serverLevel();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
        player.stopRiding();
        player.teleportTo(level, x, y + 1, z, player.getYRot(), player.getXRot());
        player.displayClientMessage(Component.translatable("cobblesafari.message.fence").withStyle(ChatFormatting.YELLOW), true);
    }

    /** Detects zone changes; returns true if the HUD should be refreshed. */
    private static boolean trackZone(ServerPlayer player, SafariSession session, ZoneLayout layout, SafariData data) {
        int zone = layout.zoneAt(player.getX(), player.getZ());
        if (zone == session.lastZone) return false;
        boolean firstCheck = session.lastZone == Integer.MIN_VALUE;
        session.lastZone = zone;
        if (zone < 0) return true;

        ZoneConfig.Zone cfg = layout.config().zones.get(zone);
        Set<String> discovered = data.discovered(player.getUUID());
        boolean isNew = discovered.add(cfg.id);
        if (isNew) {
            session.newZones++;
            data.setDirty();
        }
        SafariProgress.onZoneEntered(player, cfg.id, isNew);

        if (!firstCheck || isNew) {
            title(player, ZoneText.label(cfg.name).withStyle(style -> style.withColor(cfg.color).withBold(true)),
                    ZoneText.label(cfg.description == null ? "" : cfg.description).withStyle(ChatFormatting.GRAY));
            if (isNew) {
                player.displayClientMessage(Component.translatable("cobblesafari.message.zone_discovered",
                        ZoneText.label(cfg.name).withStyle(style -> style.withColor(cfg.color)),
                        discovered.size(), layout.zoneCount()).withStyle(ChatFormatting.GREEN), false);
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.MASTER, 1.0f, 1.0f);
            }
        }
        return true;
    }

    // --------------------------------------------------------------- lifecycle

    /** Player joined: resume their paused session (or clean up). */
    public static void onJoin(ServerPlayer player) {
        SafariData data = SafariData.get(player.server);
        SafariSession session = data.sessions.get(player.getUUID());
        if (session != null) {
            if (SafariWorld.isSafari(player.level())) {
                if (session.remainingMs <= 0) {
                    endSession(player, true, "expired");
                    return;
                }
                session.lastTickMs = System.currentTimeMillis();
                session.lastZone = Integer.MIN_VALUE;
                sync(player, session);
                player.displayClientMessage(Component.translatable("cobblesafari.message.resumed",
                        Component.literal(formatTime(session.remainingMs)).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GOLD), false);
            } else {
                // Left the Safari in some way we did not see (e.g. a crash during teleport).
                data.sessions.remove(player.getUUID());
                data.setDirty();
                removeIssuedBalls(player);
                ServerPlayNetworking.send(player, SessionSyncPayload.INACTIVE);
            }
        } else {
            ServerPlayNetworking.send(player, SessionSyncPayload.INACTIVE);
        }
    }

    /** Player left: settle the clock and pause it until they come back. */
    public static void onDisconnect(ServerPlayer player) {
        pendingEntry.remove(player.getUUID());
        portalCooldown.remove(player.getUUID());
        portalContact.remove(player.getUUID());
        SafariData data = SafariData.get(player.server);
        SafariSession session = data.sessions.get(player.getUUID());
        if (session == null) return;
        if (session.lastTickMs != 0) {
            long step = Math.min(MAX_STEP_MS, Math.max(0, System.currentTimeMillis() - session.lastTickMs));
            session.remainingMs = Math.max(0L, session.remainingMs - step);
        }
        session.lastTickMs = 0;
        data.setDirty();
    }

    /** Player changed dimension by any means: leaving the Safari ends the session. */
    public static void onChangeDimension(ServerPlayer player, ServerLevel origin, ServerLevel destination) {
        pendingEntry.remove(player.getUUID());
        if (SafariWorld.isSafari(origin) && !SafariWorld.isSafari(destination) && session(player).isPresent()) {
            endSession(player, false, "exited");
        }
    }

    /** Respawned (e.g. after dying in the Safari): if no longer in the Safari, the visit is over. */
    public static void onRespawn(ServerPlayer player) {
        if (!SafariWorld.isSafari(player.level()) && session(player).isPresent()) {
            endSession(player, false, "exited");
        }
    }

    // ------------------------------------------------------------- client views

    public static void sync(ServerPlayer player, SafariSession session) {
        String zoneName = "";
        int zoneColor = 0xFFFFFF;
        int zone = session.lastZone;
        ZoneLayout layout = ZoneLayout.get();
        if (zone == Integer.MIN_VALUE) zone = layout.zoneAt(player.getX(), player.getZ());
        if (zone >= 0) {
            ZoneConfig.Zone z = layout.config().zones.get(zone);
            zoneName = z.name;
            zoneColor = z.color;
        } else if (zone == ZoneLayout.HUB) {
            zoneName = "Safari Hub";
            zoneColor = 0xF2D16B;
        }
        ServerPlayNetworking.send(player, new SessionSyncPayload(true, session.remainingMs, session.totalMs, zoneName, zoneColor,
                ConfigManager.config().safariBalls.item, session.captures));
    }

    public static void openGuide(ServerPlayer player) {
        Optional<SafariSession> session = session(player);
        SafariData data = SafariData.get(player.server);
        Set<String> discovered = data.discovered(player.getUUID());
        List<OpenGuidePayload.Zone> zones = new ArrayList<>();
        ZoneLayout layout = ZoneLayout.get();
        for (int i = 0; i < layout.zoneCount(); i++) {
            ZoneConfig.Zone zone = layout.config().zones.get(i);
            // Same angle as the signpost. Compass points start at north (-Z), clockwise.
            int bearing = Math.floorMod((int) Math.round(layout.zoneCentreAngle(i) * 8 / Math.PI) + 4, 16);
            zones.add(new OpenGuidePayload.Zone(zone.name, zone.description == null ? "" : zone.description,
                    zone.color, discovered.contains(zone.id), bearing));
        }
        ServerPlayNetworking.send(player, new OpenGuidePayload(
                session.map(s -> s.remainingMs).orElse(0L), session.map(s -> s.totalMs).orElse(0L),
                countSafariBalls(player), zones, FabricLoader.getInstance().isModLoaded("ftbquests"),
                session.isPresent() && ConfigManager.config().allowTimeExtension,
                session.map(s -> s.captures).orElse(0), session.map(s -> s.rareCaptures).orElse(0),
                session.map(s -> s.shinyCaptures).orElse(0)));
    }

    private static void title(ServerPlayer player, Component title, Component subtitle) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 15));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    public static String formatTime(long ms) {
        long total = Math.max(0, (ms + 999) / 1000);
        return String.format(Locale.ROOT, "%02d:%02d", total / 60, total % 60);
    }

    public static void clearRuntime() {
        pendingEntry.clear();
        portalCooldown.clear();
        portalContact.clear();
        tickCounter = 0;
        CobbleSafari.LOGGER.debug("Safari session runtime state cleared");
    }
}
