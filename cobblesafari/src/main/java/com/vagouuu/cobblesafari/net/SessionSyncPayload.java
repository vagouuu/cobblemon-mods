package com.vagouuu.cobblesafari.net;

import com.vagouuu.cobblesafari.CobbleSafari;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: authoritative Safari timer state for the HUD. */
public record SessionSyncPayload(boolean active, long remainingMs, long totalMs, String zoneName, int zoneColor)
        implements CustomPacketPayload {
    public static final Type<SessionSyncPayload> TYPE = new Type<>(CobbleSafari.id("session_sync"));
    public static final StreamCodec<FriendlyByteBuf, SessionSyncPayload> CODEC =
            CustomPacketPayload.codec(SessionSyncPayload::write, SessionSyncPayload::read);

    public static final SessionSyncPayload INACTIVE = new SessionSyncPayload(false, 0, 0, "", 0);

    private static SessionSyncPayload read(FriendlyByteBuf buf) {
        return new SessionSyncPayload(buf.readBoolean(), buf.readVarLong(), buf.readVarLong(), buf.readUtf(), buf.readInt());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeBoolean(active);
        buf.writeVarLong(remainingMs);
        buf.writeVarLong(totalMs);
        buf.writeUtf(zoneName);
        buf.writeInt(zoneColor);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
