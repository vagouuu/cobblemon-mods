package com.vagouuu.cobblesafari.client;

import com.vagouuu.cobblesafari.net.SessionSyncPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;

/**
 * Client copy of the server's Safari timer. Purely for display: the server owns the
 * clock and re-sends it regularly; between syncs the client counts down smoothly and
 * freezes while the game is paused.
 */
public final class ClientSafariState {
    private static boolean active;
    private static long remainingMs;
    private static long totalMs;
    private static String zoneName = "";
    private static int zoneColor = 0xFFFFFF;
    private static long lastTick;

    private ClientSafariState() {
    }

    public static void apply(SessionSyncPayload payload) {
        active = payload.active();
        remainingMs = payload.remainingMs();
        totalMs = Math.max(1, payload.totalMs());
        zoneName = payload.zoneName();
        zoneColor = payload.zoneColor();
        lastTick = Util.getMillis();
    }

    public static void tick(Minecraft client) {
        long now = Util.getMillis();
        if (active && !client.isPaused()) {
            remainingMs = Math.max(0, remainingMs - (now - lastTick));
        }
        lastTick = now;
    }

    public static void reset() {
        active = false;
        remainingMs = 0;
        zoneName = "";
    }

    public static boolean active() {
        return active;
    }

    public static long remainingMs() {
        return remainingMs;
    }

    public static long totalMs() {
        return totalMs;
    }

    public static String zoneName() {
        return zoneName;
    }

    public static int zoneColor() {
        return zoneColor;
    }

    public static String format(long ms) {
        long total = Math.max(0, (ms + 999) / 1000);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", total / 60, total % 60);
    }
}
