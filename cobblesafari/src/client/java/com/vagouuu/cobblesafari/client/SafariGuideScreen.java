package com.vagouuu.cobblesafari.client;

import com.vagouuu.cobblesafari.net.OpenGuidePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screen opened by the Safari NPC: time left, Safari Balls, zones discovered, quests and early exit. */
public class SafariGuideScreen extends Screen {
    private static final int PANEL_W = 300;
    private static final int PANEL_H = 214;

    private final OpenGuidePayload data;
    private int left;
    private int top;
    private Button leaveButton;
    private boolean confirmLeave;

    public SafariGuideScreen(OpenGuidePayload data) {
        super(Component.translatable("cobblesafari.guide.title"));
        this.data = data;
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        int y = top + PANEL_H - 28;

        Button quests = Button.builder(Component.translatable("cobblesafari.guide.quests"), b -> command("cobblesafari quests"))
                .bounds(left + 10, y, 90, 20).build();
        quests.active = data.questsAvailable();
        addRenderableWidget(quests);

        leaveButton = Button.builder(Component.translatable("cobblesafari.guide.leave"), b -> {
            if (!confirmLeave) {
                confirmLeave = true;
                b.setMessage(Component.translatable("cobblesafari.guide.leave_confirm").withStyle(ChatFormatting.RED));
                return;
            }
            command("cobblesafari leave");
        }).bounds(left + 105, y, 90, 20).build();
        leaveButton.active = data.totalMs() > 0;
        addRenderableWidget(leaveButton);

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + 200, y, 90, 20).build());
    }

    private void command(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand(command);
        onClose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xE0141A16);
        graphics.fill(left, top, left + PANEL_W, top + 2, 0xFFF2D16B);
        graphics.renderOutline(left, top, PANEL_W, PANEL_H, 0x80FFFFFF);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, Component.translatable("cobblesafari.guide.title").withStyle(ChatFormatting.BOLD),
                width / 2, top + 9, 0xFFF2D16B);

        // Session status (live countdown from the synced HUD state).
        long remaining = ClientSafariState.active() ? ClientSafariState.remainingMs() : data.remainingMs();
        long total = ClientSafariState.active() ? ClientSafariState.totalMs() : Math.max(1, data.totalMs());
        Component time = data.totalMs() > 0
                ? Component.translatable("cobblesafari.guide.time", ClientSafariState.format(remaining))
                : Component.translatable("cobblesafari.guide.no_session");
        graphics.drawString(font, time, left + 12, top + 26, 0xFFFFFFFF, false);
        Component balls = Component.translatable("cobblesafari.guide.balls", data.ballsLeft());
        graphics.drawString(font, balls, left + PANEL_W - 12 - font.width(balls), top + 26, 0xFFA8D88A, false);
        int barW = PANEL_W - 24;
        graphics.fill(left + 12, top + 38, left + 12 + barW, top + 41, 0xFF2A2F36);
        graphics.fill(left + 12, top + 38, left + 12 + (int) (barW * Math.min(1.0, remaining / (double) total)), top + 41, 0xFF7BC25B);

        // Zones
        long found = data.zones().stream().filter(OpenGuidePayload.Zone::discovered).count();
        graphics.drawString(font, Component.translatable("cobblesafari.guide.zones", found, data.zones().size()),
                left + 12, top + 50, 0xFFF2D16B, false);
        OpenGuidePayload.Zone hovered = null;
        int colW = (PANEL_W - 24) / 2;
        for (int i = 0; i < data.zones().size(); i++) {
            OpenGuidePayload.Zone zone = data.zones().get(i);
            int zx = left + 12 + (i % 2) * colW;
            int zy = top + 64 + (i / 2) * 18;
            int color = 0xFF000000 | zone.color();
            graphics.fill(zx, zy, zx + colW - 6, zy + 15, zone.discovered() ? 0x30FFFFFF : 0x30000000);
            graphics.fill(zx, zy, zx + 3, zy + 15, zone.discovered() ? color : 0xFF555555);
            String mark = zone.discovered() ? "✔ " : "? ";
            graphics.drawString(font, mark + (zone.discovered() ? zone.name() : "???"), zx + 7, zy + 4,
                    zone.discovered() ? color : 0xFF808080, false);
            if (mouseX >= zx && mouseX < zx + colW - 6 && mouseY >= zy && mouseY < zy + 15) hovered = zone;
        }

        Component hint = hovered != null && hovered.discovered()
                ? Component.literal(hovered.description()).withStyle(ChatFormatting.GRAY)
                : Component.translatable("cobblesafari.guide.hint").withStyle(ChatFormatting.DARK_GRAY);
        graphics.drawCenteredString(font, hint, width / 2, top + PANEL_H - 44, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
