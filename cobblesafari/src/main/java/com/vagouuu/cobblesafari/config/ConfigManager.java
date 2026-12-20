package com.vagouuu.cobblesafari.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.vagouuu.cobblesafari.CobbleSafari;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve(CobbleSafari.MOD_ID);
    /** Current {@link SafariConfig#configVersion}; bump it with a new step in {@link #migrate}. */
    private static final int CONFIG_VERSION = 3;

    private static SafariConfig config = new SafariConfig();
    private static ZoneConfig zones = new ZoneConfig();

    private ConfigManager() {
    }

    public static SafariConfig config() {
        return config;
    }

    public static ZoneConfig zones() {
        return zones;
    }

    /** Loads both files, writing defaults for anything missing. */
    public static void loadAll() {
        reloadGameplay();
        zones = load("zones.json", ZoneConfig.class, new ZoneConfig());
        validateZones(zones);
    }

    /** Gameplay settings can be reloaded live; the zone layout cannot (it drives world generation). */
    public static boolean reloadGameplay() {
        Path file = DIR.resolve("config.json");
        SafariConfig candidate = new SafariConfig();
        candidate.configVersion = CONFIG_VERSION;
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                candidate = GSON.fromJson(reader, SafariConfig.class);
                if (candidate == null || candidate.ticket == null || candidate.gold == null
                        || candidate.rules == null || candidate.safariBalls == null
                        || candidate.ticket.item == null || candidate.gold.item == null || candidate.safariBalls.item == null
                        || candidate.safariBalls.allowedBalls == null || candidate.rarePokemon == null
                        || candidate.warningSeconds == null || candidate.warningSeconds.stream().anyMatch(s -> s == null || s <= 0)
                        || candidate.sessionDurationMinutes < 1 || candidate.hudSyncIntervalSeconds < 1
                        || candidate.safariBalls.issuedOnEntry < 0
                        || (candidate.ticket.enabled && candidate.ticket.cost < 1)
                        || (candidate.gold.enabled && candidate.gold.cost < 1)) {
                    throw new IllegalArgumentException("Invalid Safari settings. Check the payment costs, duration, balls and warnings.");
                }
            } catch (Exception e) {
                CobbleSafari.LOGGER.error("Keeping previous Safari settings. Cannot load {}: {}", file, e.getMessage());
                return false;
            }
        }
        migrate(candidate);
        config = candidate;
        saveGameplay();
        return true;
    }

    public static void saveGameplay() {
        write(DIR.resolve("config.json"), config);
    }

    private static <T> T load(String name, Class<T> type, T defaults) {
        Path file = DIR.resolve(name);
        T value = defaults;
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                T read = GSON.fromJson(reader, type);
                if (read != null) value = read;
            } catch (Exception e) {
                CobbleSafari.LOGGER.error("Could not read {}, using defaults: {}", file, e.getMessage());
                return defaults;
            }
        }
        // Re-write so that newly added options appear in existing files.
        write(file, value);
        return value;
    }

    private static void write(Path file, Object value) {
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                GSON.toJson(value, writer);
            }
        } catch (IOException e) {
            CobbleSafari.LOGGER.error("Could not write {}: {}", file, e.getMessage());
        }
    }

    /** Brings a config.json written by an older version of the mod up to date. */
    private static void migrate(SafariConfig cfg) {
        if (cfg.configVersion >= CONFIG_VERSION) return;
        SafariConfig defaults = new SafariConfig();
        if (cfg.configVersion < 2 && !defaults.rarePokemon.equals(cfg.rarePokemon)) {
            // 2: new spawn pools; the old rare list named Pokémon that no longer spawn in the Safari.
            CobbleSafari.LOGGER.info("Safari spawn pools changed: rarePokemon reset to the new defaults (was {})", cfg.rarePokemon);
            cfg.rarePokemon = defaults.rarePokemon;
        }
        if (cfg.configVersion < 3 && cfg.ticket != null && "academy:safari_ticket".equals(cfg.ticket.item)) {
            // 3: the Academy's Safari Ticket item is academy:safari_ticket_base.
            CobbleSafari.LOGGER.info("Safari Ticket item changed from {} to {}", cfg.ticket.item, defaults.ticket.item);
            cfg.ticket.item = defaults.ticket.item;
        }
        cfg.configVersion = CONFIG_VERSION;
    }

    private static void validateZones(ZoneConfig cfg) {
        if (cfg.zones == null || cfg.zones.size() < 2) {
            throw new IllegalStateException("cobblesafari zones.json must define at least 2 zones");
        }
        for (ZoneConfig.Zone zone : cfg.zones) {
            if (zone.id == null || zone.biome == null) {
                throw new IllegalStateException("cobblesafari zones.json: every zone needs an id and a biome");
            }
            if (zone.terrain == null) zone.terrain = new ZoneConfig.Terrain();
            if (zone.name == null) zone.name = zone.id;
            if (zone.pathBlock == null) zone.pathBlock = "minecraft:dirt_path";
            if (zone.bridgeBlock == null) zone.bridgeBlock = "minecraft:spruce_planks";
        }
        if (cfg.hub == null) cfg.hub = new ZoneConfig.Hub();
        if (cfg.paths == null) cfg.paths = new ZoneConfig.Paths();
    }
}
