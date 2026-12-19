package com.vagouuu.cobblesafari.client;

import com.vagouuu.cobblesafari.world.SafariWorld;
import com.vagouuu.cobblesafari.config.ZoneText;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The Safari timer HUD:
 * <pre>
 *   SAFARI TIME
 *     29:42
 *   ● Forest
 * </pre>
 */
public final class SafariHud {
    private static final int WIDTH = 112;

    private SafariHud() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientSafariState.active() || mc.player == null || mc.level == null || mc.options.hideGui) return;
        if (mc.level.dimension() != SafariWorld.SAFARI) return;

        ClientConfig cfg = ClientConfig.get();
        Font font = mc.font;
        boolean showZone = cfg.showZoneName && !ClientSafariState.zoneName().isEmpty();
        int height = (showZone ? 48 : 36) + (cfg.showCounters ? 12 : 0);
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();
        int x = switch (cfg.hudAnchor) {
            case "TOP_LEFT", "BOTTOM_LEFT" -> 4;
            case "TOP_RIGHT", "BOTTOM_RIGHT" -> screenW - WIDTH - 4;
            default -> (screenW - WIDTH) / 2;
        } + cfg.hudOffsetX;
        int y = (cfg.hudAnchor.startsWith("BOTTOM") ? screenH - height - 40 : 0) + cfg.hudOffsetY;

        long remaining = ClientSafariState.remainingMs();
        int accent = 0xFF000000 | ClientSafariState.zoneColor();

        // Panel
        graphics.fill(x, y, x + WIDTH, y + height, 0xB0101418);
        graphics.fill(x, y, x + WIDTH, y + 1, accent);
        graphics.renderOutline(x, y, WIDTH, height, 0x60FFFFFF);

        // Label
        Component label = Component.translatable("cobblesafari.hud.title");
        graphics.drawString(font, label, x + (WIDTH - font.width(label)) / 2, y + 4, 0xFFF2D16B, true);

        // Time, drawn at 2x
        String time = ClientSafariState.format(remaining);
        int color = 0xFFFFFFFF;
        if (remaining <= 60_000L) {
            boolean blink = (Util.getMillis() / 500L) % 2 == 0;
            color = blink ? 0xFFFF5555 : 0xFFAA2222;
        } else if (remaining <= 300_000L) {
            color = 0xFFFFAA00;
        }
        graphics.pose().pushPose();
        graphics.pose().scale(2.0f, 2.0f, 1.0f);
        int timeX = (x + (WIDTH - font.width(time) * 2) / 2) / 2;
        graphics.drawString(font, time, timeX, (y + 14) / 2, color, true);
        graphics.pose().popPose();

        // Progress bar
        int barY = y + 32;
        double fraction = Math.min(1.0, remaining / (double) ClientSafariState.totalMs());
        graphics.fill(x + 6, barY, x + WIDTH - 6, barY + 2, 0xFF2A2F36);
        graphics.fill(x + 6, barY, x + 6 + (int) ((WIDTH - 12) * fraction), barY + 2, accent);

        if (showZone) {
            String zone = font.plainSubstrByWidth("● " + ZoneText.label(ClientSafariState.zoneName()).getString(), WIDTH - 6);
            graphics.drawString(font, zone, x + (WIDTH - font.width(zone)) / 2, barY + 5, accent, true);
        }
        if (cfg.showCounters) {
            Component counters = Component.translatable("cobblesafari.hud.counters",
                    ClientSafariState.ballsLeft(), ClientSafariState.captures());
            graphics.drawCenteredString(font, counters, x + WIDTH / 2, y + height - 11,
                    ClientSafariState.ballsLeft() == 0 ? 0xFFFF7777 : 0xFFE0E7DF);
        }
    }
}
