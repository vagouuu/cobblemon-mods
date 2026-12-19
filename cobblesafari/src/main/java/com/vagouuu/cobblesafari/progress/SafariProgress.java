package com.vagouuu.cobblesafari.progress;

import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.session.SafariData;
import com.vagouuu.cobblesafari.session.SafariSession;
import com.vagouuu.cobblesafari.session.SessionManager;
import com.vagouuu.cobblesafari.world.SafariWorld;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;

import java.util.Locale;

/**
 * Exposes Safari progress through vanilla mechanisms that FTB Quests already understands,
 * so no quest system is duplicated:
 * <ul>
 *     <li>custom statistics (FTB "stat" task) for counts,</li>
 *     <li>advancement triggers (FTB "advancement" task) for zones, species and rare catches.</li>
 * </ul>
 */
public final class SafariProgress {
    public static final ResourceLocation VISITS = CobbleSafari.id("safari_visits");
    public static final ResourceLocation CAPTURES = CobbleSafari.id("safari_captures");
    public static final ResourceLocation RARE_CAPTURES = CobbleSafari.id("safari_rare_captures");
    public static final ResourceLocation ZONES_DISCOVERED = CobbleSafari.id("safari_zones_discovered");

    public static final SafariCaptureTrigger CAPTURE = new SafariCaptureTrigger();
    public static final ZoneEnteredTrigger ZONE_ENTERED = new ZoneEnteredTrigger();

    private SafariProgress() {
    }

    public static void register() {
        for (ResourceLocation stat : new ResourceLocation[]{VISITS, CAPTURES, RARE_CAPTURES, ZONES_DISCOVERED}) {
            Registry.register(BuiltInRegistries.CUSTOM_STAT, stat, stat);
            Stats.CUSTOM.get(stat, StatFormatter.DEFAULT);
        }
        Registry.register(BuiltInRegistries.TRIGGER_TYPES, CobbleSafari.id("safari_capture"), CAPTURE);
        Registry.register(BuiltInRegistries.TRIGGER_TYPES, CobbleSafari.id("zone_entered"), ZONE_ENTERED);
    }

    public static void onSafariVisit(ServerPlayer player) {
        player.awardStat(VISITS);
    }

    public static void onZoneEntered(ServerPlayer player, String zoneId, boolean firstTime) {
        if (firstTime) player.awardStat(ZONES_DISCOVERED);
        ZONE_ENTERED.fire(player, zoneId);
    }

    public static boolean isRare(String species, boolean shiny) {
        if (shiny && ConfigManager.config().shinyCountsAsRare) return true;
        String id = species.toLowerCase(Locale.ROOT);
        return ConfigManager.config().rarePokemon.stream().anyMatch(id::equalsIgnoreCase);
    }

    public static void onCapture(ServerPlayer player, String species, String zone, boolean shiny) {
        SafariSession visit = SessionManager.session(player).orElse(null);
        if (visit == null || !SafariWorld.isSafari(player.level()) || visit.remainingMs <= 0) return;
        boolean rare = isRare(species, shiny);
        visit.captures++;
        if (rare) visit.rareCaptures++;
        if (shiny) visit.shinyCaptures++;
        SafariData.get(player.server).setDirty();
        SessionManager.sync(player, visit);
        player.awardStat(CAPTURES);
        if (rare) player.awardStat(RARE_CAPTURES);
        CAPTURE.fire(player, species.toLowerCase(Locale.ROOT), zone, rare, shiny);
    }
}
