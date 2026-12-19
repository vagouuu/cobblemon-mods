package com.vagouuu.cobblesafari.devclient;

import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import com.vagouuu.cobblesafari.session.SessionManager;
import com.vagouuu.cobblesafari.world.SafariWorld;
import com.vagouuu.cobblesafari.world.ZoneLayout;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Dev-only screenshot tour (run with ./gradlew runAutoshot): creates a world, enters the Safari and
 * photographs the hub, every zone, the HUD and the two screens, then quits.
 */
public class AutoShot implements ClientModInitializer {
    private final List<Runnable> plan = new ArrayList<>();
    private int step;
    private int wait;
    private boolean worldRequested;
    private boolean planned;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("cobblesafari.autoshot")) return;
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc) {
        if (!worldRequested && mc.screen instanceof TitleScreen) {
            worldRequested = true;
            mc.options.pauseOnLostFocus = false;
            mc.createWorldOpenFlows().createFreshLevel("SafariShots-" + UUID.randomUUID(),
                    new LevelSettings("SafariShots", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                            new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(20261007L, false, false),
                    registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                    mc.screen);
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (!planned) {
            planned = true;
            buildPlan(mc);
            wait = 100;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (step < plan.size()) plan.get(step++).run();
    }

    private void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        IntegratedServer server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) action.accept(player);
        });
    }

    private void shot(Minecraft mc, String name, int thenWait) {
        plan.add(() -> {
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {
            });
            wait = thenWait;
        });
    }

    private void then(Runnable action, int thenWait) {
        plan.add(() -> {
            action.run();
            wait = thenWait;
        });
    }

    private void buildPlan(Minecraft mc) {
        // Midday, clear weather, and stand-ins for the Academy ticket / Numismatic coin (not in the dev env).
        then(() -> onServer(mc, player -> {
            ConfigManager.config().ticket.item = "minecraft:paper";
            ConfigManager.config().gold.item = "minecraft:gold_nugget";
            player.server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, player.server);
            player.server.overworld().setDayTime(6000);
            player.server.overworld().setWeatherParameters(12000, 0, false, false);
            SessionManager.startSession(player, 30L * 60_000L);
        }), "menus".equals(System.getenv("AUTOSHOT_ONLY")) ? 120 : 500);
        if ("menus".equals(System.getenv("AUTOSHOT_ONLY"))) {
            then(() -> {
                mc.gui.getChat().clearMessages(false);
                mc.getToasts().clear();
            }, 10);
            shot(mc, "hud", 5);
            then(() -> mc.player.connection.sendCommand("cobblesafari menu"), 30);
            shot(mc, "warden", 5);
            then(() -> {
                mc.setScreen(null);
                mc.player.connection.sendCommand("cobblesafari extend");
            }, 30);
            shot(mc, "extend", 5);
            then(() -> {
                mc.setScreen(null);
                onServer(mc, player -> {
                    SessionManager.endSession(player, true, "left");
                    SessionManager.openEntryScreen(player);
                });
            }, 95);
            then(() -> {
                mc.gui.getChat().clearMessages(false);
                mc.getToasts().clear();
            }, 5);
            shot(mc, "gate", 10);
            then(mc::stop, 1000);
            return;
        }
        if ("peak".equals(System.getenv("AUTOSHOT_ONLY"))) {
            then(() -> onServer(mc, player -> {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            }), 5);
            peakShots(mc, ZoneLayout.get().config().zones);
            then(mc::stop, 1000);
            return;
        }
        then(() -> mc.gui.getChat().clearMessages(false), 5);
        shot(mc, "01_hub_arrival", 5);

        // The lodge seen from the plaza.
        then(() -> onServer(mc, player -> {
            ServerLevel safari = SafariWorld.level(player.server);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(safari, 0.5, ZoneLayout.get().config().hub.groundY + 6, 21.5, 180.0f, 12.0f);
        }), 400);
        shot(mc, "02_hub_lodge", 5);
        then(() -> onServer(mc, player -> player.teleportTo(SafariWorld.level(player.server), 0.5,
                ZoneLayout.get().config().hub.groundY + 40, 0.5, 180.0f, 90.0f)), 400);
        shot(mc, "03_hub_from_above", 5);

        // Every zone: hover above the centre line, looking outwards along the path.
        List<ZoneConfig.Zone> zones = ZoneLayout.get().config().zones;
        for (int i = 0; i < zones.size(); i++) {
            int zone = i;
            then(() -> onServer(mc, player -> {
                ServerLevel safari = SafariWorld.level(player.server);
                double angle = ZoneLayout.get().zoneCentreAngle(zone);
                int x = (int) Math.round(Math.cos(angle) * 160);
                int z = (int) Math.round(Math.sin(angle) * 160);
                safari.getChunk(x >> 4, z >> 4);
                int y = safari.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                float yaw = (float) Math.toDegrees(angle) - 90.0f;
                player.teleportTo(safari, x + 0.5, y + 14, z + 0.5, yaw, 18.0f);
            }), 500);
            then(() -> mc.gui.getChat().clearMessages(false), 5);
            shot(mc, String.format("10_zone_%d_%s", i + 1, zones.get(i).id), 5);
        }

        // Every trail, at player height, looking along it.
        for (int i = 0; i < zones.size(); i++) {
            int zone = i;
            then(() -> onServer(mc, player -> {
                ServerLevel safari = SafariWorld.level(player.server);
                double[][] trail = ZoneLayout.get().trailPoints(zone);
                int k = Math.min(trail[0].length - 20, 230);
                double x = trail[0][k], z = trail[1][k];
                double ax = trail[0][k + 12] - x, az = trail[1][k + 12] - z;
                safari.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
                int y = safari.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
                float yaw = (float) Math.toDegrees(Math.atan2(-ax, az));
                player.teleportTo(safari, x, y + 0.5, z, yaw, 6.0f);
            }), 500);
            then(() -> mc.gui.getChat().clearMessages(false), 5);
            shot(mc, String.format("11_trail_%d_%s", i + 1, zones.get(i).id), 5);
        }

        peakShots(mc, zones);

        // Safari NPC screen and the gate screen.
        then(() -> mc.player.connection.sendCommand("cobblesafari menu"), 60);
        shot(mc, "20_safari_warden_screen", 5);
        then(() -> {
            mc.setScreen(null);
            onServer(mc, SessionManager::openEntryScreen);
        }, 60);
        shot(mc, "21_gate_screen", 5);

        // Last minute: the HUD turns red.
        then(() -> {
            mc.setScreen(null);
            onServer(mc, player -> SessionManager.session(player).ifPresent(session -> {
                session.remainingMs = 45_000L;
                SessionManager.sync(player, session);
            }));
        }, 30);
        shot(mc, "22_hud_last_minute", 20);
        then(mc::stop, 1000);
    }

    /** Landmark peaks (the volcano): from above the flank, looking down into the crater. */
    private void peakShots(Minecraft mc, List<ZoneConfig.Zone> zones) {
        for (int i = 0; i < zones.size(); i++) {
            double[] peak = ZoneLayout.get().peakCentre(i);
            if (peak == null) continue;
            then(() -> onServer(mc, player -> {
                ServerLevel safari = SafariWorld.level(player.server);
                double r = Math.hypot(peak[0], peak[1]);
                double x = peak[0] - peak[0] / r * 70.0, z = peak[1] - peak[1] / r * 70.0;
                safari.getChunk((int) Math.floor(peak[0]) >> 4, (int) Math.floor(peak[1]) >> 4);
                int lava = ZoneLayout.get().craterLavaLevel((int) Math.floor(peak[0]), (int) Math.floor(peak[1]));
                double y = Math.max(lava, 100) + 38.0;
                float yaw = (float) Math.toDegrees(Math.atan2(-(peak[0] - x), peak[1] - z));
                float pitch = (float) Math.toDegrees(Math.atan2(y - lava, 70.0));
                // Spectator: the camera hangs in the air above the slope instead of falling onto it.
                player.setGameMode(GameType.SPECTATOR);
                player.teleportTo(safari, x, y, z, yaw, pitch);
            }), 700);
            then(() -> mc.gui.getChat().clearMessages(false), 5);
            shot(mc, "12_" + zones.get(i).id + "_peak", 5);
            then(() -> onServer(mc, player -> player.setGameMode(GameType.CREATIVE)), 20);
        }
    }
}
