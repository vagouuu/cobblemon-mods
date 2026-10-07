package com.vagouuu.cobblesafari.session;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** World save data (data/cobblesafari.dat in the overworld folder). */
public class SafariData extends SavedData {
    private static final SavedData.Factory<SafariData> FACTORY =
            new SavedData.Factory<>(SafariData::new, SafariData::load, null);

    public final Map<UUID, SafariSession> sessions = new HashMap<>();
    /** Zones each player has ever discovered (for stats and the guide screen). */
    public final Map<UUID, Set<String>> discoveredZones = new HashMap<>();
    public int hubVersion;

    public static SafariData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "cobblesafari");
    }

    public Set<String> discovered(UUID player) {
        return discoveredZones.computeIfAbsent(player, k -> new HashSet<>());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (SafariSession session : sessions.values()) list.add(session.save());
        tag.put("sessions", list);

        CompoundTag zones = new CompoundTag();
        discoveredZones.forEach((uuid, set) -> {
            ListTag ids = new ListTag();
            for (String id : set) ids.add(StringTag.valueOf(id));
            zones.put(uuid.toString(), ids);
        });
        tag.put("discovered", zones);
        tag.putInt("hubVersion", hubVersion);
        return tag;
    }

    private static SafariData load(CompoundTag tag, HolderLookup.Provider registries) {
        SafariData data = new SafariData();
        for (Tag t : tag.getList("sessions", Tag.TAG_COMPOUND)) {
            SafariSession session = SafariSession.load((CompoundTag) t);
            data.sessions.put(session.player, session);
        }
        CompoundTag zones = tag.getCompound("discovered");
        for (String key : zones.getAllKeys()) {
            Set<String> set = new HashSet<>();
            for (Tag t : zones.getList(key, Tag.TAG_STRING)) set.add(t.getAsString());
            data.discoveredZones.put(UUID.fromString(key), set);
        }
        data.hubVersion = tag.getInt("hubVersion");
        return data;
    }
}
