package com.vagouuu.cobblesafari.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Gameplay configuration, stored in {@code config/cobblesafari/config.json}.
 * Every item id here points at an item provided by another mod of the modpack;
 * this mod never registers its own ticket, currency or ball.
 */
public class SafariConfig {
    /** Set by the mod: older files are brought up to date on load (see ConfigManager). */
    public int configVersion = 0;

    /** Length of one Safari visit, in minutes of online play time. */
    public int sessionDurationMinutes = 30;

    public Ticket ticket = new Ticket();
    public Gold gold = new Gold();
    public SafariBalls safariBalls = new SafariBalls();
    public Rules rules = new Rules();

    /** Remaining-time thresholds (seconds) at which the player is warned. */
    public List<Integer> warningSeconds = new ArrayList<>(List.of(600, 300, 120, 60, 30, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1));

    /** How often (seconds) the server re-sends the authoritative remaining time to the HUD. */
    public int hudSyncIntervalSeconds = 15;

    /**
     * Species (Cobblemon ids, lowercase) that count as "rare" for quests, stats and announcements:
     * the rare and ultra-rare spawns of the Safari (printed by tools/gen_spawns.py).
     */
    public List<String> rarePokemon = new ArrayList<>(List.of(
            "absol", "aerodactyl", "arceus", "archaludon", "armarouge", "axew", "bagon", "beldum",
            "blacephalon", "blaziken", "blissey", "brutebonnet", "celebi", "deino", "deoxys", "diancie",
            "dragonite", "dreepy", "dusknoir", "frigibax", "gardevoir", "genesect", "gengar", "gholdengo",
            "gible", "goomy", "happiny", "hoopa", "ironleaves", "ironmoth", "ironvaliant", "jangmoo",
            "jirachi", "keldeo", "kingambit", "lucario", "luxray", "magcargo", "magearna", "mamoswine",
            "manaphy", "marshadow", "meltan", "mew", "milotic", "pecharunt", "phione", "ragingbolt",
            "sceptile", "screamtail", "scyther", "shaymin", "slitherwing", "snorlax", "spiritomb", "sylveon",
            "togekiss", "tyranitar", "ursaluna", "victini", "volcanion", "wailord", "walkingwake", "zeraora"));
    public boolean shinyCountsAsRare = true;
    /** Tell everyone inside the Safari when a rare Pokémon spawns, Academy style. */
    public boolean announceRareSpawns = true;

    /** FTB Quests chapter opened by the Quest NPC (hex id from the shipped chapter file). */
    public String questChapterId = "5AFA212C00000001";
    /**
     * Copy the bundled Safari chapter into config/ftbquests/quests/chapters if FTB Quests is present, and again
     * when an update of the mod changes it (the replaced file is kept as config/cobblesafari/safari_zone.snbt.bak).
     * Set to false to keep a chapter edited with FTB's editor across updates.
     */
    public boolean installFtbQuestsChapter = true;
    /** Set by the mod: fingerprint of the chapter it last installed. */
    public String ftbQuestsChapterVersion = "";

    /** Seconds before walking into a portal re-opens the entry screen. */
    public int portalScreenCooldownSeconds = 3;

    public static class Ticket {
        public boolean enabled = true;
        /** Safari Ticket from the "academy" mod. Check the id in-game with F3+H if it differs. */
        public String item = "academy:safari_ticket_base";
        public int cost = 1;
    }

    public static class Gold {
        public boolean enabled = true;
        /** Numismatic Overhaul gold coin. */
        public String item = "numismatic-overhaul:gold_coin";
        public int cost = 1;
        /** Also accept the equivalent value from the Numismatic Overhaul purse. */
        public boolean usePurse = true;
        /** Also accept any mix of Numismatic coins / money bags worth the same (change is given back). */
        public boolean acceptEquivalentCoins = true;
    }

    public static class SafariBalls {
        /** Cobblemon's Safari Ball. */
        public String item = "cobblemon:safari_ball";
        public int issuedOnEntry = 32;
        /** Balls handed out at the gate are taken back when the session ends. */
        public boolean removeIssuedOnExit = true;
        /** Ball items that may be thrown inside the Safari. */
        public List<String> allowedBalls = new ArrayList<>(List.of("cobblemon:safari_ball"));
    }

    public static class Rules {
        public boolean onlySafariBalls = true;
        public boolean blockBattles = true;
        /** Stop block breaking/placing so the hand-made Safari and hub stay intact. */
        public boolean protectTerrain = true;
        /** Creative / spectator players (and ops) ignore Safari restrictions and need no session. */
        public boolean creativeBypass = true;
    }
}
