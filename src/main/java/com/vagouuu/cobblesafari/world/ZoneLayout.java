package com.vagouuu.cobblesafari.world;

import com.vagouuu.cobblesafari.config.ZoneConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * Pure maths describing where everything is in the Safari: the flat hub at the origin,
 * the zones arranged as meandering wedges around it, the trails into each zone (see
 * {@link SafariTrails}) and the cliff wall at the edge.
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
    private volatile SafariTrails trails;
    /** Centre of each zone's landmark peak (NaN when the zone has none). */
    private final double[] peakX;
    private final double[] peakZ;

    private ZoneLayout(ZoneConfig cfg) {
        this.cfg = cfg;
        this.zoneCount = cfg.zones.size();
        this.rotation = Math.toRadians(cfg.rotationDegrees);
        this.warpNoise = new SimplexNoise(new XoroshiroRandomSource(cfg.seed));
        this.warpDetailNoise = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 1));
        this.pathNoise = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 2));
        this.terrainNoise = new SimplexNoise[zoneCount];
        this.detailNoise = new SimplexNoise[zoneCount];
        this.peakX = new double[zoneCount];
        this.peakZ = new double[zoneCount];
        for (int i = 0; i < zoneCount; i++) {
            terrainNoise[i] = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 100 + i));
            detailNoise[i] = new SimplexNoise(new XoroshiroRandomSource(cfg.seed + 200 + i));
            ZoneConfig.Peak peak = cfg.zones.get(i).terrain.peak;
            double angle = zoneCentreAngle(i);
            double r = peak == null ? Double.NaN : peak.distanceFraction * cfg.outerRadius;
            peakX[i] = Math.cos(angle) * r;
            peakZ[i] = Math.sin(angle) * r;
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

    /** Zone whose wedge contains a position, ignoring the hub and the border. */
    public int sectorZone(double x, double z) {
        double r = Math.sqrt(x * x + z * z);
        return Math.floorMod((int) Math.floor(sectorCoordinate(x, z, r)), zoneCount);
    }

    /** How far a position is from the (meandering) centre line of its zone: 0 on it, 0.5 on a zone border. */
    public double distanceFromZoneCentreLine(double x, double z) {
        double s = sectorCoordinate(x, z, Math.sqrt(x * x + z * z));
        return Math.abs(s - Math.floor(s) - 0.5);
    }

    /** Continuous sector coordinate: zone i spans [i, i + 1). */
    private double sectorCoordinate(double x, double z, double r) {
        double angle = Math.atan2(z, x) - rotation + warpAngle(x, z, r);
        double s = angle / (Math.PI * 2.0) * zoneCount;
        return s - Math.floor(s / zoneCount) * zoneCount;
    }

    /**
     * Angular offset that makes zone borders meander instead of being straight spokes.
     * It fades in away from the hub, so each zone starts where its signpost and spoke point.
     */
    private double warpAngle(double x, double z, double r) {
        double n = warpNoise.getValue(x / 220.0, z / 220.0) + 0.35 * warpDetailNoise.getValue(x / 70.0, z / 70.0);
        double fade = smoothstep(cfg.hub.radius, cfg.hub.radius + 140.0, r);
        return fade * cfg.borderWarpBlocks * n / Math.max(r, cfg.hub.radius + 1.0);
    }

    /** Angle (radians) of the centre line of a zone, before warping. */
    public double zoneCentreAngle(int zone) {
        return rotation + (zone + 0.5) * (Math.PI * 2.0) / zoneCount;
    }

    // ---------------------------------------------------------------- terrain

    /**
     * Height of the terrain surface, including the graded corridor along the trails. Blocks are solid
     * below it, so the top solid block is at {@code ceil(height) - 1}; water fills up to {@code seaLevel - 1}.
     */
    public double surfaceHeight(int x, int z) {
        double natural = naturalHeight(x, z);
        if (!cfg.paths.enabled) return natural;
        return trails().graded(x + 0.5, z + 0.5, natural, cfg.paths.width / 2.0 + 1.0, cfg.seaLevel);
    }

    /** Height of the terrain before the trails are graded into it. */
    public double naturalHeight(int x, int z) {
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
        // Landmark peaks (the volcano's cone).
        for (int i = 0; i < zoneCount; i++) {
            ZoneConfig.Peak peak = cfg.zones.get(i).terrain.peak;
            if (peak == null) continue;
            double d = Math.hypot(x - peakX[i], z - peakZ[i]);
            if (d < peak.radius) h = Math.max(h, peakHeight(i, peak, d, x, z));
        }
        return h;
    }

    private double peakHeight(int zone, ZoneConfig.Peak peak, double d, int x, int z) {
        double base = cfg.zones.get(zone).terrain.baseHeight;
        double t = 1.0 - d / peak.radius;
        double gullies = 4.0 * detailNoise[zone].getValue(x / 11.0, z / 11.0) * (1.0 - t);
        if (peak.craterRadius <= 0.0 || d >= peak.craterRadius) return base + peak.height * Math.pow(t, 1.6) + gullies;
        double k = d / peak.craterRadius;
        return craterRim(zone, peak) + gullies - peak.craterDepth * (1.0 - k * k);
    }

    private double craterRim(int zone, ZoneConfig.Peak peak) {
        return cfg.zones.get(zone).terrain.baseHeight + peak.height * Math.pow(1.0 - peak.craterRadius / peak.radius, 1.6);
    }

    /** Centre {x, z} of a zone's landmark peak, or null when it has none. */
    public double[] peakCentre(int zone) {
        return cfg.zones.get(zone).terrain.peak == null ? null : new double[]{peakX[zone], peakZ[zone]};
    }

    /** Y up to which (exclusive) a column lies in a lava-filled crater, or {@link Integer#MIN_VALUE}. */
    public int craterLavaLevel(int x, int z) {
        for (int i = 0; i < zoneCount; i++) {
            ZoneConfig.Peak peak = cfg.zones.get(i).terrain.peak;
            if (peak == null || peak.lavaDepth <= 0 || peak.craterRadius <= 0.0) continue;
            if (Math.hypot(x - peakX[i], z - peakZ[i]) < peak.craterRadius) {
                return (int) Math.floor(craterRim(i, peak) - peak.craterDepth) + peak.lavaDepth;
            }
        }
        return Integer.MIN_VALUE;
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

    /** Result of {@link #pathAt}: which zone's trail covers a column, and whether it is a lantern post spot. */
    public record PathHit(int zone, boolean lantern) {
    }

    /** Trail (or lantern post beside it) on a column, or null. */
    public PathHit pathAt(int x, int z) {
        if (!cfg.paths.enabled) return null;
        SafariTrails t = trails();
        int lanternZone = t.lanternAt(x, z);
        if (lanternZone >= 0) return new PathHit(lanternZone, true);
        SafariTrails.Hit hit = t.nearest(x + 0.5, z + 0.5);
        if (hit == null) return null;
        double halfWidth = cfg.paths.width / 2.0 + 0.35 * pathNoise.getValue(x / 9.0, z / 9.0);
        return hit.distance() <= halfWidth ? new PathHit(hit.zone(), false) : null;
    }

    /** Distance from a position to the centre line of the nearest trail (huge when no trail is near). */
    public double trailDistance(double x, double z) {
        if (!cfg.paths.enabled) return Double.MAX_VALUE;
        SafariTrails.Hit hit = trails().nearest(x, z);
        return hit == null ? Double.MAX_VALUE : hit.distance();
    }

    /** Centre line of a zone's trail as {xs, zs}, one point per block walked (empty when paths are off). */
    public double[][] trailPoints(int zone) {
        if (!cfg.paths.enabled) return new double[][]{new double[0], new double[0]};
        return trails().points(zone);
    }

    /** Routes the trails now (about a second) instead of during the first chunk generation. */
    public void warmUp() {
        if (cfg.paths.enabled) trails();
    }

    private SafariTrails trails() {
        SafariTrails t = trails;
        if (t == null) {
            synchronized (this) {
                t = trails;
                if (t == null) trails = t = new SafariTrails(this);
            }
        }
        return t;
    }

    public boolean isOutsidePlayableArea(double x, double z) {
        return x * x + z * z > Math.pow(cfg.outerRadius - cfg.borderWidth * 0.6, 2);
    }
}
