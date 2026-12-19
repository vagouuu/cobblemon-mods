package com.vagouuu.cobblesafari.client;

import com.vagouuu.cobblesafari.block.SafariBlocks;
import com.vagouuu.cobblesafari.net.OpenEntryPayload;
import com.vagouuu.cobblesafari.net.OpenGuidePayload;
import com.vagouuu.cobblesafari.net.SessionSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.renderer.RenderType;

public class CobbleSafariClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientConfig.load();
        BlockRenderLayerMap.INSTANCE.putBlock(SafariBlocks.SAFARI_PORTAL, RenderType.translucent());

        ClientPlayNetworking.registerGlobalReceiver(SessionSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    ClientSafariState.apply(payload);
                    var screen = context.client().screen;
                    if (!payload.active() && (screen instanceof SafariGuideScreen
                            || screen instanceof SafariEntryScreen entry && entry.isExtension())) {
                        context.client().setScreen(null);
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(OpenEntryPayload.TYPE,
                (payload, context) -> context.client().execute(() -> context.client().setScreen(new SafariEntryScreen(payload))));
        ClientPlayNetworking.registerGlobalReceiver(OpenGuidePayload.TYPE,
                (payload, context) -> context.client().execute(() -> context.client().setScreen(new SafariGuideScreen(payload))));

        ClientTickEvents.END_CLIENT_TICK.register(ClientSafariState::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientSafariState.reset());
        HudRenderCallback.EVENT.register(SafariHud::render);
    }
}
