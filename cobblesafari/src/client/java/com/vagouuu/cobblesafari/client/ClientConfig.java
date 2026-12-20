package com.vagouuu.cobblesafari.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Per-player HUD placement, stored in config/cobblesafari/client.json. */
public class ClientConfig {
    /** TOP_CENTER, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT or BOTTOM_RIGHT */
    public String hudAnchor = "TOP_CENTER";
    public int hudOffsetX = 0;
    public int hudOffsetY = 4;
    public boolean showZoneName = true;
    public boolean showCounters = true;

    private static ClientConfig instance = new ClientConfig();

    public static ClientConfig get() {
        return instance;
    }

    public static void load() {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        Path file = FabricLoader.getInstance().getConfigDir().resolve("cobblesafari").resolve("client.json");
        try {
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    ClientConfig read = gson.fromJson(reader, ClientConfig.class);
                    if (read != null) instance = read;
                }
            }
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                gson.toJson(instance, writer);
            }
        } catch (Exception ignored) {
            // A broken client config only affects HUD placement; fall back to defaults.
        }
    }
}
