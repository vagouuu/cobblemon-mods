package com.vagouuu.cobblesafari.compat;

import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.SafariConfig;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.CRC32;

/**
 * The Safari quests are an ordinary FTB Quests chapter (the modpack's existing quest system).
 * On launch this copies the bundled chapter file into the FTB Quests folder, once per version of the chapter:
 * after that it belongs to the pack and can be edited in FTB's own editor, until an update of the mod ships a
 * changed chapter (new Pokémon to catch...). The file it replaces is kept as config/cobblesafari/safari_zone.snbt.bak.
 */
public final class FtbQuestsChapterInstaller {
    private static final String RESOURCE = "/cobblesafari_extras/ftbquests/safari_zone.snbt";

    private FtbQuestsChapterInstaller() {
    }

    public static void installIfNeeded() {
        SafariConfig cfg = ConfigManager.config();
        if (!cfg.installFtbQuestsChapter) return;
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
            byte[] chapter = in.readAllBytes();
            String version = fingerprint(chapter);
            if (version.equals(cfg.ftbQuestsChapterVersion)) return;

            boolean present = Files.exists(target);
            if (!present || !Arrays.equals(Files.readAllBytes(target), chapter)) {
                if (present) {
                    Path backup = FabricLoader.getInstance().getConfigDir().resolve(CobbleSafari.MOD_ID).resolve("safari_zone.snbt.bak");
                    Files.createDirectories(backup.getParent());
                    Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
                    CobbleSafari.LOGGER.info("Updating the Safari Zone FTB Quests chapter; the previous file was saved to {}", backup);
                }
                Files.createDirectories(target.getParent());
                Files.write(target, chapter);
                CobbleSafari.LOGGER.info("Installed the Safari Zone FTB Quests chapter to {}", target);
            }
            cfg.ftbQuestsChapterVersion = version;
            ConfigManager.saveGameplay();
        } catch (IOException e) {
            CobbleSafari.LOGGER.error("Could not install the Safari quest chapter: {}", e.getMessage());
        }
    }

    private static String fingerprint(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data);
        return Long.toHexString(crc.getValue());
    }
}
