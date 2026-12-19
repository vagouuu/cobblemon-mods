package com.vagouuu.cobblesafari.client;

import com.vagouuu.cobblesafari.net.SessionSyncPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import com.vagouuu.cobblesafari.session.SafariPayment;
import net.minecraft.world.item.Item;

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
    private static Item ball;
    private static int ballsLeft;
    private static int captures;

    private ClientSafariState() {
    }

    public static void apply(SessionSyncPayload payload) {
        active = payload.active();
        remainingMs = payload.remainingMs();
        totalMs = Math.max(1, payload.totalMs());
        zoneName = payload.zoneName();
        zoneColor = payload.zoneColor();
        ball = active ? SafariPayment.item(payload.ballItem()).orElse(null) : null;
        captures = payload.captures();
        updateBalls(Minecraft.getInstance());
        lastTick = Util.getMillis();
    }

    public static void tick(Minecraft client) {
        long now = Util.getMillis();
        if (active && !client.isPaused()) {
            remainingMs = Math.max(0, remainingMs - Math.clamp(now - lastTick, 0L, 2000L));
            if (client.player != null && client.player.tickCount % 5 == 0) updateBalls(client);
        }
        lastTick = now;
    }

    public static void reset() {
        active = false;
        ball = null;
        captures = ballsLeft = 0;
        remainingMs = 0;
        zoneName = "";
    }

    private static void updateBalls(Minecraft client) {
        ballsLeft = ball == null || client.player == null ? 0 : client.player.getInventory().countItem(ball);
    }

    public static int ballsLeft() { return ballsLeft; }
    public static int captures() { return captures; }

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
