package com.vagouuu.cobblesafari.net;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server: the payment method picked on the gate screen (0 = ticket, 1 = gold). */
public record EntryChoicePayload(int method) implements CustomPacketPayload {
    public static final Type<EntryChoicePayload> TYPE = new Type<>(CobbleSafari.id("entry_choice"));
    public static final StreamCodec<FriendlyByteBuf, EntryChoicePayload> CODEC =
            CustomPacketPayload.codec(EntryChoicePayload::write, EntryChoicePayload::read);

    private static EntryChoicePayload read(FriendlyByteBuf buf) {
        return new EntryChoicePayload(buf.readVarInt());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(method);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
