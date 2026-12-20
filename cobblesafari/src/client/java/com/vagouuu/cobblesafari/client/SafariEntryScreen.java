package com.vagouuu.cobblesafari.client;

import com.vagouuu.cobblesafari.net.EntryChoicePayload;
import com.vagouuu.cobblesafari.net.OpenEntryPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Safari gate: choose to pay with a Safari Ticket or with Gold. */
public class SafariEntryScreen extends Screen {
    private static final int PANEL_W = 280;
    private static final int PANEL_H = 176;
    private static final int CARD_W = 124;
    private static final int CARD_H = 92;

    private final OpenEntryPayload data;
    private final ItemStack ticketIcon;
    private final ItemStack goldIcon;
    private int left;
    private int top;

    public SafariEntryScreen(OpenEntryPayload data) {
        super(Component.translatable(data.extension() ? "cobblesafari.entry.extend" : "cobblesafari.entry.title"));
        this.data = data;
        this.ticketIcon = icon(data.ticketItem(), data.ticketCost());
        this.goldIcon = icon(data.goldItem(), data.goldCost());
    }

    public boolean isExtension() { return data.extension(); }

    private static ItemStack icon(String id, int count) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        var item = key == null ? Items.BARRIER : BuiltInRegistries.ITEM.getOptional(key).orElse(Items.BARRIER);
        return new ItemStack(item, Math.max(1, count));
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        int cardY = top + 44;

        Button ticket = Button.builder(Component.translatable("cobblesafari.entry.use_ticket"), b -> choose(0))
                .bounds(left + 12, cardY + CARD_H - 24, CARD_W - 8, 20).build();
        ticket.active = data.ticketEnabled() && data.canPayTicket();
        addRenderableWidget(ticket);

        Button gold = Button.builder(Component.translatable("cobblesafari.entry.pay_gold"), b -> choose(1))
                .bounds(left + PANEL_W - CARD_W - 4, cardY + CARD_H - 24, CARD_W - 8, 20).build();
        gold.active = data.goldEnabled() && data.canPayGold();
        addRenderableWidget(gold);

        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + (PANEL_W - 80) / 2, top + PANEL_H - 28, 80, 20).build());
    }

    private void choose(int method) {
        ClientPlayNetworking.send(new EntryChoicePayload(method));
        onClose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xE0141A16);
        graphics.fill(left, top, left + PANEL_W, top + 2, 0xFF7BC25B);
        graphics.renderOutline(left, top, PANEL_W, PANEL_H, 0x80FFFFFF);
        int cardY = top + 44;
        drawCard(graphics, left + 8, cardY, data.ticketEnabled());
        drawCard(graphics, left + PANEL_W - CARD_W - 8, cardY, data.goldEnabled());
    }

    private static void drawCard(GuiGraphics graphics, int x, int y, boolean enabled) {
        graphics.fill(x, y, x + CARD_W, y + CARD_H, enabled ? 0x90263024 : 0x60202020);
        graphics.renderOutline(x, y, CARD_W, CARD_H, 0x50FFFFFF);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(font, getTitle().copy().withStyle(ChatFormatting.BOLD),
                width / 2, top + 10, 0xFFF2D16B);
        graphics.drawCenteredString(font, Component.translatable("cobblesafari.entry.subtitle", data.durationMinutes()),
                width / 2, top + 22, 0xFFDDDDDD);
        if (data.extension()) {
            graphics.drawCenteredString(font, Component.translatable("cobblesafari.entry.keep_balls"),
                    width / 2, top + 32, 0xFFF2D16B);
        } else if (data.safariBalls() > 0) {
            graphics.drawCenteredString(font, Component.translatable("cobblesafari.entry.balls", data.safariBalls()),
                    width / 2, top + 32, 0xFFA8D88A);
        }

        int cardY = top + 44;
        int ticketX = left + 8;
        graphics.renderItem(ticketIcon, ticketX + 8, cardY + 8);
        graphics.renderItemDecorations(font, ticketIcon, ticketX + 8, cardY + 8);
        graphics.drawString(font, Component.translatable("cobblesafari.entry.ticket_cost", data.ticketCost()), ticketX + 30, cardY + 8, 0xFFFFFFFF, false);
        graphics.drawString(font, font.plainSubstrByWidth(ticketIcon.getHoverName().getString(), CARD_W - 34), ticketX + 30, cardY + 19, 0xFF9AA0A6, false);
        graphics.drawString(font, data.ticketEnabled() ? Component.translatable("cobblesafari.entry.owned", data.ticketsOwned())
                : Component.translatable("cobblesafari.entry.unavailable"), ticketX + 8, cardY + 34,
                data.canPayTicket() ? 0xFF8BE07A : 0xFFFF6B6B, false);

        int goldX = left + PANEL_W - CARD_W - 8;
        graphics.renderItem(goldIcon, goldX + 8, cardY + 8);
        graphics.renderItemDecorations(font, goldIcon, goldX + 8, cardY + 8);
        graphics.drawString(font, Component.translatable("cobblesafari.entry.gold_cost", data.goldCost()), goldX + 30, cardY + 8, 0xFFFFFFFF, false);
        graphics.drawString(font, font.plainSubstrByWidth(goldIcon.getHoverName().getString(), CARD_W - 34), goldX + 30, cardY + 19, 0xFF9AA0A6, false);
        graphics.drawString(font, Component.translatable(!data.goldEnabled() ? "cobblesafari.entry.unavailable"
                : data.canPayGold() ? "cobblesafari.entry.gold_ok" : "cobblesafari.entry.gold_missing"),
                goldX + 8, cardY + 34, data.canPayGold() ? 0xFF8BE07A : 0xFFFF6B6B, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
