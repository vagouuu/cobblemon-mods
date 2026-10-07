package com.vagouuu.cobblesafari.compat;

import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.SafariConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The Safari quests are an ordinary FTB Quests chapter (the modpack's existing quest system).
 * On first launch this copies the bundled chapter file into the FTB Quests folder once;
 * after that the chapter belongs to the pack and can be edited in FTB's own editor.
 */
public final class FtbQuestsChapterInstaller {
    private static final String RESOURCE = "/cobblesafari_extras/ftbquests/safari_zone.snbt";

    private FtbQuestsChapterInstaller() {
    }

    public static void installIfNeeded() {
        SafariConfig cfg = ConfigManager.config();
        if (!cfg.installFtbQuestsChapter || cfg.ftbQuestsChapterInstalled) return;
        if (!FabricLoader.getInstance().isModLoaded("ftbquests")) return;

        Path questsDir = FabricLoader.getInstance().getConfigDir().resolve("ftbquests").resolve("quests");
        if (!Files.isDirectory(questsDir)) {
            CobbleSafari.LOGGER.info("FTB Quests folder {} not found yet; Safari chapter will be installed on a later start.", questsDir);
            return;
        }
        Path target = questsDir.resolve("chapters").resolve("safari_zone.snbt");
        try (InputStream in = FtbQuestsChapterInstaller.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                CobbleSafari.LOGGER.error("Bundled Safari quest chapter is missing from the jar");
                return;
            }
            if (!Files.exists(target)) {
                Files.createDirectories(target.getParent());
                Files.copy(in, target);
                CobbleSafari.LOGGER.info("Installed the Safari Zone FTB Quests chapter to {}", target);
            }
            cfg.ftbQuestsChapterInstalled = true;
            ConfigManager.saveGameplay();
        } catch (IOException e) {
            CobbleSafari.LOGGER.error("Could not install the Safari quest chapter: {}", e.getMessage());
        }
    }
}
