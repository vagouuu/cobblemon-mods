package com.vagouuu.cobblesafari.session;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.Tag;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * One player's Safari visit. The remaining time only counts down while the player is
 * online, so it is stored as "milliseconds left" rather than an end timestamp.
 */
public class SafariSession {
    public final UUID player;
    public long remainingMs;
    public long totalMs;
    public long startedAtEpochMs;
    public int captures;
    public int rareCaptures;
    public int shinyCaptures;
    public int newZones;

    /** Where to send the player back to. */
    public String returnDimension;
    public double returnX;
    public double returnY;
    public double returnZ;
    public float returnYaw;
    public float returnPitch;

    /** Warning thresholds (seconds) already announced. */
    public final Set<Integer> warningsSent = new HashSet<>();

    // Runtime only.
    /** Wall-clock time of the last countdown step; 0 while the player is offline (paused). */
    public transient long lastTickMs;
    /** Index of the zone the player was last seen in (for "entering zone" titles). */
    public transient int lastZone = Integer.MIN_VALUE;

    public SafariSession(UUID player) {
        this.player = player;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("player", player);
        tag.putLong("remaining", remainingMs);
        tag.putLong("total", totalMs);
        tag.putLong("started", startedAtEpochMs);
        tag.putInt("captures", captures);
        tag.putInt("rareCaptures", rareCaptures);
        tag.putInt("shinyCaptures", shinyCaptures);
        tag.putInt("newZones", newZones);
        tag.putString("returnDim", returnDimension == null ? "minecraft:overworld" : returnDimension);
        tag.putDouble("returnX", returnX);
        tag.putDouble("returnY", returnY);
        tag.putDouble("returnZ", returnZ);
        tag.putFloat("returnYaw", returnYaw);
        tag.putFloat("returnPitch", returnPitch);
        tag.putIntArray("warnings", warningsSent.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }

    public static SafariSession load(CompoundTag tag) {
        SafariSession s = new SafariSession(tag.getUUID("player"));
        s.remainingMs = tag.getLong("remaining");
        s.totalMs = tag.getLong("total");
        s.startedAtEpochMs = tag.getLong("started");
        s.captures = tag.getInt("captures");
        s.rareCaptures = tag.getInt("rareCaptures");
        s.shinyCaptures = tag.getInt("shinyCaptures");
        s.newZones = tag.getInt("newZones");
        s.returnDimension = tag.getString("returnDim");
        s.returnX = tag.getDouble("returnX");
        s.returnY = tag.getDouble("returnY");
        s.returnZ = tag.getDouble("returnZ");
        s.returnYaw = tag.getFloat("returnYaw");
        s.returnPitch = tag.getFloat("returnPitch");
        if (tag.contains("warnings", Tag.TAG_INT_ARRAY)) {
            for (int w : ((IntArrayTag) tag.get("warnings")).getAsIntArray()) s.warningsSent.add(w);
        }
        return s;
    }
}
