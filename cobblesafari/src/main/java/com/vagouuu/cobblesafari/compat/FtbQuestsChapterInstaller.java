package com.vagouuu.cobblesafari.compat;

import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.config.SafariConfig;
import com.vagouuu.cobblesafari.session.SafariPayment;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.CRC32;

/**
 * The Safari quests are an ordinary FTB Quests chapter (the modpack's existing quest system).
 * On launch this copies the bundled chapter file into the FTB Quests folder, once per version of the chapter:
 * customized chapters are preserved. An unchanged installed chapter can be updated by a new bundled template;
 * the file it replaces is kept as config/cobblesafari/safari_zone.snbt.bak.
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
        Path target = questsDir.resolve("chapters").resolve("safari_zone.snbt");
        try (InputStream in = FtbQuestsChapterInstaller.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                CobbleSafari.LOGGER.error("Bundled Safari quest chapter is missing from the jar");
                return;
            }
            byte[] chapter = resolveTicketRewards(in.readAllBytes(), cfg);
            String version = fingerprint(chapter);
            boolean present = Files.exists(target);
            byte[] existing = present ? Files.readAllBytes(target) : null;
            if (present && !Arrays.equals(existing, chapter)
                    && !fingerprint(existing).equals(cfg.ftbQuestsChapterVersion)) {
                CobbleSafari.LOGGER.info("Keeping the customized Safari chapter at {}. The bundled chapter is available in the mod jar at {}.", target, RESOURCE);
                return;
            }
            if (!present || !Arrays.equals(existing, chapter)) {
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
            if (!version.equals(cfg.ftbQuestsChapterVersion)) {
                cfg.ftbQuestsChapterVersion = version;
                ConfigManager.saveGameplay();
            }
        } catch (IOException e) {
            CobbleSafari.LOGGER.error("Could not install the Safari quest chapter: {}", e.getMessage());
        }
    }

    /** Only adapt the bundled template. Never rewrite a pack author's quest definitions. */
    private static byte[] resolveTicketRewards(byte[] template, SafariConfig cfg) {
        String ticket = SafariPayment.ticketId();
        String reward;
        if (cfg.ticket.enabled && SafariPayment.item(ticket).isPresent()) {
            reward = "id: \"" + ticket + "\"";
            if ("academy:safari_ticket".equals(ticket)) {
                reward += "\n\t\t\t\t\t\tcomponents: { \"academy:safari_ticket_entry\": \"base\" }";
            }
        } else if (cfg.gold.enabled && SafariPayment.item(cfg.gold.item).isPresent()) {
            reward = "id: \"" + cfg.gold.item + "\"";
            CobbleSafari.LOGGER.info("No active Academy ticket. Using {} for the bundled Safari ticket rewards.", cfg.gold.item);
        } else {
            return template;
        }
        String snbt = new String(template, StandardCharsets.UTF_8);
        return snbt.replace("id: \"academy:safari_ticket_base\"", reward).getBytes(StandardCharsets.UTF_8);
    }

    private static String fingerprint(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data);
        return Long.toHexString(crc.getValue());
    }
}
