package com.vagouuu.cobblesafari.net;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server -> client: open the Safari NPC screen (time left, zones discovered, quests, leave). */
public record OpenGuidePayload(long remainingMs, long totalMs, int ballsLeft, List<Zone> zones, boolean questsAvailable,
                               boolean canExtend, int captures, int rareCaptures, int shinyCaptures)
        implements CustomPacketPayload {
    public static final Type<OpenGuidePayload> TYPE = new Type<>(CobbleSafari.id("open_guide"));
    public static final StreamCodec<FriendlyByteBuf, OpenGuidePayload> CODEC =
            CustomPacketPayload.codec(OpenGuidePayload::write, OpenGuidePayload::read);

    public record Zone(String name, String description, int color, boolean discovered, int bearing) {
    }

    private static OpenGuidePayload read(FriendlyByteBuf buf) {
        return new OpenGuidePayload(buf.readVarLong(), buf.readVarLong(), buf.readVarInt(),
                buf.readList(b -> new Zone(b.readUtf(), b.readUtf(), b.readInt(), b.readBoolean(), b.readUnsignedByte())),
                buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarLong(remainingMs);
        buf.writeVarLong(totalMs);
        buf.writeVarInt(ballsLeft);
        buf.writeCollection(zones, (b, zone) -> {
            b.writeUtf(zone.name());
            b.writeUtf(zone.description());
            b.writeInt(zone.color());
            b.writeBoolean(zone.discovered());
            b.writeByte(zone.bearing());
        });
        buf.writeBoolean(questsAvailable);
        buf.writeBoolean(canExtend);
        buf.writeVarInt(captures);
        buf.writeVarInt(rareCaptures);
        buf.writeVarInt(shinyCaptures);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
