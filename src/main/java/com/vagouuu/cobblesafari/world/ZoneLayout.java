package com.vagouuu.cobblesafari.world;

import com.vagouuu.cobblesafari.config.ZoneConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * Pure maths describing where everything is in the Safari: the flat hub at the origin,
 * the zones arranged as meandering wedges around it, the paths running down the middle
 * of each wedge and the cliff wall at the edge.
 * Shared by the biome source, the terrain density function, the path feature and the
 * server-side zone tracking, so all of them always agree.
 */
public final class ZoneLayout {
    public static final int HUB = -1;
    public static final int BORDER = -2;

    private static ZoneLayout active;

    private final ZoneConfig cfg;
    private final int zoneCount;
    private final double rotation;
    private final SimplexNoise warpNoise;
    private final SimplexNoise warpDetailNoise;
    private final SimplexNoise pathNoise;
    private final SimplexNoise[] terrainNoise;
    private final SimplexNoise[] detailNoise;

    private ZoneLayout(ZoneConfig cfg) {
        this.cfg = cfg;
        this.zoneCount = cfg.zones.size();
        this.rotation = Math.toRadians(cfg.rotationDegrees);
        this.warpNoise = new SimplexNoise(new XoroshiroRandomSource(cfg.seed));
        this.warpDetailNoise = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 1));
        this.pathNoise = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 2));
        this.terrainNoise = new SimplexNoise[zoneCount];
        this.detailNoise = new SimplexNoise[zoneCount];
        for (int i = 0; i < zoneCount; i++) {
            terrainNoise[i] = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 100 + i));
            detailNoise[i] = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 200 + i));
        }
    }

    public static void init(ZoneConfig cfg) {
        active = new ZoneLayout(cfg);
    }

    public static ZoneLayout get() {
        if (active == null) throw new IllegalStateException("Safari zone layout used before the config was loaded");
        return active;
    }

    public ZoneConfig config() {
        return cfg;
    }

    public int zoneCount() {
        return zoneCount;
    }

    // ------------------------------------------------------------------ zones

    /** Zone index at a block position, or {@link #HUB} / {@link #BORDER}. */
    public int zoneAt(double x, double z) {
        double r = Math.sqrt(x * x + z * z);
        if (r < cfg.hub.radius) return HUB;
        if (r > cfg.outerRadius - cfg.borderWidth * 0.35) return BORDER;
        return Math.floorMod((int) Math.floor(sectorCoordinate(x, z, r)), zoneCount);
    }

    /** Continuous sector coordinate: zone i spans [i, i + 1). */
    private double sectorCoordinate(double x, double z, double r) {
        double angle = Math.atan2(z, x) - rotation + warpAngle(x, z, r);
        double s = angle / (Math.PI * 2.0) * zoneCount;
        return s - Math.floor(s / zoneCount) * zoneCount;
    }

    /** Angular offset that makes zone borders meander instead of being straight spokes. */
    private double warpAngle(double x, double z, double r) {
        double n = warpNoise.getValue(x / 220.0, z / 220.0) + 0.35 * warpDetailNoise.getValue(x / 70.0, z / 70.0);
        return cfg.borderWarpBlocks * n / Math.max(r, cfg.hub.radius + 1.0);
    }

    /** Angle (radians) of the centre line of a zone, before warping. */
    public double zoneCentreAngle(int zone) {
        return rotation + (zone + 0.5) * (Math.PI * 2.0) / zoneCount;
    }

    // ---------------------------------------------------------------- terrain

    /** Height of the terrain surface (the top solid block is at {@code floor(height) - 1}). */
    public double surfaceHeight(int x, int z) {
        double r = Math.sqrt((double) x * x + (double) z * z);
        double hubTop = cfg.hub.groundY + 1.0;
        if (r <= cfg.hub.radius) return hubTop;

        double zonesHeight = blendedZoneHeight(x, z, r);
        double t = smoothstep(cfg.hub.radius, cfg.hub.radius + cfg.hub.blendRadius, r);
        double h = Mth.lerp(t, hubTop, zonesHeight);

        // Cliff wall at the edge of the Safari.
        double wallStart = cfg.outerRadius - cfg.borderWidth;
        if (r > wallStart) {
            double w = smoothstep(wallStart, cfg.outerRadius, r);
            double rough = 6.0 * warpDetailNoise.getValue(x / 24.0, z / 24.0);
            h = Math.max(h, Mth.lerp(w, h, 175.0 + rough));
        }
        return h;
    }

    private double blendedZoneHeight(int x, int z, double r) {
        double s = sectorCoordinate(x, z, r);
        int zone = (int) Math.floor(s);
        double f = s - zone;
        zone = Math.floorMod(zone, zoneCount);

        double arc = r * (Math.PI * 2.0) / zoneCount;
        double halfBlend = Math.min(0.5, cfg.terrainBlendBlocks / (2.0 * Math.max(arc, 1.0)));
        double own = zoneHeight(zone, x, z);
        if (f < halfBlend) {
            double w = 0.5 * smoothstep(0.0, 1.0, 1.0 - f / halfBlend);
            return Mth.lerp(w, own, zoneHeight(Math.floorMod(zone - 1, zoneCount), x, z));
        }
        if (f > 1.0 - halfBlend) {
            double w = 0.5 * smoothstep(0.0, 1.0, 1.0 - (1.0 - f) / halfBlend);
            return Mth.lerp(w, own, zoneHeight(Math.floorMod(zone + 1, zoneCount), x, z));
        }
        return own;
    }

    private double zoneHeight(int zone, int x, int z) {
        ZoneConfig.Terrain t = cfg.zones.get(zone).terrain;
        double scale = Math.max(8.0, t.scale);
        double nx = x / scale;
        double nz = z / scale;
        SimplexNoise noise = terrainNoise[zone];
        double detail = 1.5 * detailNoise[zone].getValue(x / 18.0, z / 18.0);
        String style = t.style == null ? "rolling" : t.style;
        return switch (style) {
            case "flat" -> t.baseHeight + detail * 0.5;
            case "hills" -> t.baseHeight + t.amplitude * fbm(noise, nx, nz, 5) + detail;
            case "ridged" -> {
                double n = 1.0 - Math.abs(fbm(noise, nx, nz, 5));
                yield t.baseHeight + t.amplitude * (n * n * n) + detail;
            }
            case "terraced" -> {
                double v = t.baseHeight + t.amplitude * fbm(noise, nx, nz, 4);
                double step = 7.0;
                double floor = Math.floor(v / step) * step;
                double frac = (v - floor) / step;
                yield floor + step * smoothstep(0.65, 1.0, frac) + detail * 0.3;
            }
            default -> t.baseHeight + t.amplitude * fbm(noise, nx, nz, 4) + detail * 0.6;
        };
    }

    private static double fbm(SimplexNoise noise, double x, double z, int octaves) {
        double sum = 0.0;
        double amp = 1.0;
        double freq = 1.0;
        double norm = 0.0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise.getValue(x * freq, z * freq);
            norm += amp;
            amp *= 0.5;
            freq *= 2.0;
        }
        return sum / norm;
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    // ------------------------------------------------------------------ paths

    /** Result of {@link #pathAt}: which zone's path covers a column, and whether it is a lantern post spot. */
    public record PathHit(int zone, boolean lantern) {
    }

    /**
     * Paths run from the hub down the (warped) centre line of every zone, so they wind
     * naturally and always stay inside their own zone.
     */
    public PathHit pathAt(int x, int z) {
        if (!cfg.paths.enabled) return null;
        double r = Math.sqrt((double) x * x + (double) z * z);
        double start = cfg.paths.startRadius;
        double end = cfg.outerRadius * cfg.paths.lengthFraction;
        if (r < start || r > end) return null;

        double s = sectorCoordinate(x, z, r);
        int zone = Math.floorMod((int) Math.floor(s), zoneCount);
        double wiggle = 0.18 * pathNoise.getValue(r / 90.0, zone * 17.0);
        double fromCentre = (s - Math.floor(s)) - 0.5 - wiggle;
        double lateral = fromCentre * r * (Math.PI * 2.0) / zoneCount;

        double halfWidth = cfg.paths.width / 2.0 + 0.4 * pathNoise.getValue(x / 9.0, z / 9.0);
        if (Math.abs(lateral) <= halfWidth) return new PathHit(zone, false);

        int spacing = cfg.paths.lanternSpacing;
        if (spacing > 0 && lateral > halfWidth + 0.5 && lateral <= halfWidth + 1.5
                && Math.floorMod((int) Math.floor(r), spacing) == 0) {
            return new PathHit(zone, true);
        }
        return null;
    }

    public boolean isOutsidePlayableArea(double x, double z) {
        return x * x + z * z > Math.pow(cfg.outerRadius - cfg.borderWidth * 0.6, 2);
    }
}
