package com.vagouuu.cobblesafari;

import com.vagouuu.cobblesafari.block.SafariBlocks;
import com.vagouuu.cobblesafari.command.SafariCommands;
import com.vagouuu.cobblesafari.compat.FtbQuestsChapterInstaller;
import com.vagouuu.cobblesafari.compat.NumismaticCompat;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.net.EntryChoicePayload;
import com.vagouuu.cobblesafari.net.OpenEntryPayload;
import com.vagouuu.cobblesafari.net.OpenGuidePayload;
import com.vagouuu.cobblesafari.net.SessionSyncPayload;
import com.vagouuu.cobblesafari.progress.SafariProgress;
import com.vagouuu.cobblesafari.rules.SafariRules;
import com.vagouuu.cobblesafari.session.SafariPayment;
import com.vagouuu.cobblesafari.session.SessionManager;
import com.vagouuu.cobblesafari.world.HubBuilder;
import com.vagouuu.cobblesafari.world.SafariWorld;
import com.vagouuu.cobblesafari.world.DecorReport;
import com.vagouuu.cobblesafari.world.ZoneLayout;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CobbleSafari implements ModInitializer {
    public static final String MOD_ID = "cobblesafari";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ConfigManager.loadAll();
        ZoneLayout.init(ConfigManager.zones());

        SafariWorld.register();
        SafariBlocks.register();
        SafariProgress.register();
        NumismaticCompat.init();

        PayloadTypeRegistry.playS2C().register(SessionSyncPayload.TYPE, SessionSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenEntryPayload.TYPE, OpenEntryPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenGuidePayload.TYPE, OpenGuidePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(EntryChoicePayload.TYPE, EntryChoicePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EntryChoicePayload.TYPE,
                (payload, context) -> SessionManager.handleEntryChoice(context.player(), payload.method()));

        SafariRules.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> SafariCommands.register(dispatcher));

        // Route the Safari trails before any chunk generation needs them.
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            // Items from all mods are registered by now, before FTB reads its chapters.
            FtbQuestsChapterInstaller.installIfNeeded();
            ZoneLayout.get().warmUp();
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            SafariPayment.validate();
            DecorReport.log(server);
            HubBuilder.ensureBuilt(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SessionManager.clearRuntime());
        ServerTickEvents.END_SERVER_TICK.register(SessionManager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> SessionManager.onJoin(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SessionManager.onDisconnect(handler.getPlayer()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(SessionManager::onChangeDimension);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> SessionManager.onRespawn(newPlayer));

        LOGGER.info("Cobble Safari Zone loaded with {} zones", ConfigManager.zones().zones.size());
    }
}
