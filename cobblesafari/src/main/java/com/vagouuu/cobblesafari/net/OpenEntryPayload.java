package com.vagouuu.cobblesafari.net;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: open the Safari gate screen (pay with a Safari Ticket or Gold). */
public record OpenEntryPayload(
        boolean ticketEnabled, String ticketItem, int ticketCost, int ticketsOwned, boolean canPayTicket,
        boolean goldEnabled, String goldItem, int goldCost, boolean canPayGold,
        int durationMinutes, int safariBalls, boolean extension) implements CustomPacketPayload {
    public static final Type<OpenEntryPayload> TYPE = new Type<>(CobbleSafari.id("open_entry"));
    public static final StreamCodec<FriendlyByteBuf, OpenEntryPayload> CODEC =
            CustomPacketPayload.codec(OpenEntryPayload::write, OpenEntryPayload::read);

    private static OpenEntryPayload read(FriendlyByteBuf buf) {
        return new OpenEntryPayload(buf.readBoolean(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                buf.readBoolean(), buf.readUtf(), buf.readVarInt(), buf.readBoolean(),
                buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBoolean(ticketEnabled);
        buf.writeUtf(ticketItem);
        buf.writeVarInt(ticketCost);
        buf.writeVarInt(ticketsOwned);
        buf.writeBoolean(canPayTicket);
        buf.writeBoolean(goldEnabled);
        buf.writeUtf(goldItem);
        buf.writeVarInt(goldCost);
        buf.writeBoolean(canPayGold);
        buf.writeVarInt(durationMinutes);
        buf.writeVarInt(safariBalls);
        buf.writeBoolean(extension);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
