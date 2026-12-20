package com.vagouuu.cobblesafari.config;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.HashMap;
import java.util.Map;

/** Translate the built-in labels while preserving names and descriptions chosen by the server. */
public final class ZoneText {
    private static final Map<String, String> LABELS = new HashMap<>();
    static {
        LABELS.put("Safari Hub", "cobblesafari.zone.hub");
        for (ZoneConfig.Zone zone : new ZoneConfig().zones) {
            LABELS.put(zone.name, "cobblesafari.zone." + zone.id);
            LABELS.put(zone.description, "cobblesafari.zone." + zone.id + ".description");
        }
    }

    private ZoneText() {}

    public static MutableComponent label(String text) {
        String key = LABELS.get(text);
        return key == null ? Component.literal(text) : Component.translatableWithFallback(key, text);
    }
}
