package com.vagouuu.cobblesafari.world;

import com.vagouuu.cobblesafari.CobbleSafari;
import com.vagouuu.cobblesafari.config.ZoneConfig;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * The walkable trails from the hub into every zone.
 * <p>
 * Each trail is routed once with A* over a coarse grid of the natural terrain: it follows valleys, avoids
 * steep climbs and stays well inside its own zone. The route is smoothed into a curve and given a graded
 * height profile (at most {@link #MAX_GRADE} blocks of rise per block walked); {@link ZoneLayout#surfaceHeight}
 * then cuts or fills a corridor along that profile, so a trail never has a step higher than one block.
 * Built lazily (it needs about a second) and read-only afterwards, so worldgen threads can share it.
 */
final class SafariTrails {
    private static final int CELL = 4;
    private static final double MAX_GRADE = 0.34;
    /** Share of the grading done by filling (raising) rather than cutting; cuts look like natural passes. */
    private static final double FILL_SHARE = 0.25;
    private static final int HASH = 16;
    /** Two parts of a trail must stay at least this far apart (blocks), unless they are consecutive. */
    private static final int MIN_LEG_GAP = 14;
    /** Furthest distance from a trail's centre at which it still shapes the terrain. */
    static final double INFLUENCE = 22.0;

    record Hit(int zone, double distance, double height) {
    }

    private record Trail(int zone, double[] xs, double[] zs, double[] heights) {
    }

    private final ZoneLayout layout;
    private final ZoneConfig cfg;
    private final List<Trail> trails = new ArrayList<>();
    /** Hash cell -> packed (trail << 16 | segment) entries of every segment within {@link #INFLUENCE}. */
    private final Long2ObjectOpenHashMap<int[]> segmentIndex = new Long2ObjectOpenHashMap<>();
    /** Packed block column -> zone, for lantern posts along the trails. */
    private final Long2IntOpenHashMap lanterns = new Long2IntOpenHashMap();

    SafariTrails(ZoneLayout layout) {
        this.layout = layout;
        this.cfg = layout.config();
        lanterns.defaultReturnValue(-1);
        long started = System.nanoTime();
        for (int zone = 0; zone < layout.zoneCount(); zone++) {
            Trail trail = build(zone);
            trails.add(trail);
            placeLanterns(trail);
        }
        indexSegments();
        CobbleSafari.LOGGER.info("Routed {} Safari trails in {} ms", trails.size(), (System.nanoTime() - started) / 1_000_000);
    }

    // ---------------------------------------------------------------- queries

    /** The closest trail point within {@link #INFLUENCE} of a column, or null. */
    Hit nearest(double x, double z) {
        int[] entries = segmentIndex.get(key(Math.floorDiv((int) Math.floor(x), HASH), Math.floorDiv((int) Math.floor(z), HASH)));
        if (entries == null) return null;
        double best = INFLUENCE * INFLUENCE;
        int bestTrail = -1;
        double bestHeight = 0.0;
        for (int packed : entries) {
            Trail t = trails.get(packed >>> 16);
            int s = packed & 0xFFFF;
            double ax = t.xs[s], az = t.zs[s];
            double dx = t.xs[s + 1] - ax, dz = t.zs[s + 1] - az;
            double len2 = dx * dx + dz * dz;
            double u = len2 < 1.0e-9 ? 0.0 : Mth.clamp(((x - ax) * dx + (z - az) * dz) / len2, 0.0, 1.0);
            double px = ax + u * dx - x, pz = az + u * dz - z;
            double d2 = px * px + pz * pz;
            if (d2 < best) {
                best = d2;
                bestTrail = packed >>> 16;
                bestHeight = Mth.lerp(u, t.heights[s], t.heights[s + 1]);
            }
        }
        return bestTrail < 0 ? null : new Hit(trails.get(bestTrail).zone, Math.sqrt(best), bestHeight);
    }

    /**
     * Terrain height of a column once the trails are graded in. Every nearby trail segment pulls the
     * column towards its graded height; the targets are blended with weights that let the closest
     * trail win, so the result stays continuous even between the two legs of a hairpin bend.
     */
    double graded(double x, double z, double natural, double inner, int seaLevel) {
        int[] entries = segmentIndex.get(key(Math.floorDiv((int) Math.floor(x), HASH), Math.floorDiv((int) Math.floor(z), HASH)));
        if (entries == null) return natural;
        // Pass 1: the nearest segment that pulls on this column.
        double[] pull = new double[3];
        int nearest = -1;
        double nearestDist = INFLUENCE;
        for (int i = 0; i < entries.length; i++) {
            if (pull(entries[i], x, z, natural, inner, seaLevel, pull) && pull[0] < nearestDist) {
                nearestDist = pull[0];
                nearest = i;
            }
        }
        if (nearest < 0) return natural;
        // Pass 2: on the trail itself only the nearest leg counts; other legs fade back in beside it.
        double others = smoothstep(inner, inner + 3.0, nearestDist);
        double strongest = 0.0;
        double weightSum = 0.0;
        double targetSum = 0.0;
        for (int i = 0; i < entries.length; i++) {
            if (!pull(entries[i], x, z, natural, inner, seaLevel, pull)) continue;
            double w = pull[2];
            double w4 = w * w * w * w;
            double weight = w4 * w4 * w4 * (i == nearest ? 1.0 : others); // the nearest leg dominates, continuously
            weightSum += weight;
            targetSum += weight * pull[1];
            strongest = Math.max(strongest, w);
        }
        return weightSum <= 0.0 ? natural : Mth.lerp(strongest, natural, targetSum / weightSum);
    }

    /** Writes {distance, target height, weight} of one trail segment's pull on a column into out; false if none. */
    private boolean pull(int packed, double x, double z, double natural, double inner, int seaLevel, double[] out) {
        Trail t = trails.get(packed >>> 16);
        int s = packed & 0xFFFF;
        double ax = t.xs[s], az = t.zs[s];
        double dx = t.xs[s + 1] - ax, dz = t.zs[s + 1] - az;
        double len2 = dx * dx + dz * dz;
        double u = len2 < 1.0e-9 ? 0.0 : Mth.clamp(((x - ax) * dx + (z - az) * dz) / len2, 0.0, 1.0);
        double px = ax + u * dx - x, pz = az + u * dz - z;
        double d = Math.sqrt(px * px + pz * pz);
        if (d >= INFLUENCE) return false;
        double h = Mth.lerp(u, t.heights[s], t.heights[s + 1]);
        // Open water (the top block is at ceil(height) - 1, water fills up to seaLevel - 1) stays water
        // under a boardwalk.
        if (natural <= seaLevel - 1 && h <= seaLevel + 1.5) return false;
        double fade = Mth.clamp(Math.abs(natural - h) * 1.3, 3.0, INFLUENCE - inner);
        double w = 1.0 - smoothstep(inner, inner + fade, d);
        if (w <= 0.0) return false;
        out[0] = d;
        out[1] = h;
        out[2] = w;
        return true;
    }

    private static double smoothstep(double edge0, double edge1, double v) {
        double t = Mth.clamp((v - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    /** Centre line of a zone's trail as {xs, zs}, one point per block walked. */
    double[][] points(int zone) {
        for (Trail t : trails) {
            if (t.zone == zone) return new double[][]{t.xs.clone(), t.zs.clone()};
        }
        return new double[][]{new double[0], new double[0]};
    }

    /** Zone whose trail has a lantern post on this column, or -1. */
    int lanternAt(int x, int z) {
        return lanterns.get(key(x, z));
    }

    // ---------------------------------------------------------------- routing

    private Trail build(int zone) {
        double start = cfg.paths.startRadius;
        double end = cfg.outerRadius * cfg.paths.lengthFraction;
        double angle = layout.zoneCentreAngle(zone);
        double sx = Math.cos(angle) * start;
        double sz = Math.sin(angle) * start;

        List<double[]> route = aStar(zone, sx, sz, start, end);
        if (route == null) {
            CobbleSafari.LOGGER.warn("No trail route found for Safari zone {}; using a straight trail", cfg.zones.get(zone).id);
            route = new ArrayList<>();
            for (double r = start; r <= end; r += CELL) route.add(new double[]{Math.cos(angle) * r, Math.sin(angle) * r});
        }
        route.set(0, new double[]{sx, sz});
        // Every third grid point as control point: the grid's 45 degree zigzags become wide curves.
        List<double[]> control = new ArrayList<>();
        for (int i = 0; i < route.size(); i += 3) control.add(route.get(i));
        if (control.get(control.size() - 1) != route.get(route.size() - 1)) control.add(route.get(route.size() - 1));
        route = control;
        for (int i = 0; i < 4; i++) route = chaikin(route);
        double[][] pts = resample(route, 1.0);
        List<double[]> shortcut = cutHairpins(pts[0], pts[1]);
        if (shortcut.size() < pts[0].length) pts = resample(chaikin(chaikin(shortcut)), 1.0);
        double[] xs = pts[0], zs = pts[1];
        return new Trail(zone, xs, zs, grade(xs, zs));
    }

    /**
     * Replaces loops whose two legs pass close to each other (tight switchbacks) with a shortcut:
     * legs that close would pull each other's ground up and down. The grading then cuts a pass instead.
     */
    private static List<double[]> cutHairpins(double[] xs, double[] zs) {
        List<double[]> out = new ArrayList<>();
        int n = xs.length;
        int i = 0;
        while (i < n) {
            out.add(new double[]{xs[i], zs[i]});
            int next = i + 1;
            // A U-turn is at least ~1.6x longer along the trail than across it.
            for (int j = n - 1; j > i + (int) Math.ceil(1.7 * MIN_LEG_GAP); j--) {
                if (Math.hypot(xs[j] - xs[i], zs[j] - zs[i]) < MIN_LEG_GAP) {
                    next = j;
                    break;
                }
            }
            i = next;
        }
        return out;
    }

    /** A* over CELL-sized cells from the start point to any cell beyond the end radius. */
    private List<double[]> aStar(int zone, double sx, double sz, double start, double end) {
        int half = (int) Math.ceil((end + 2 * CELL) / CELL);
        int size = 2 * half + 1;
        int cells = size * size;
        float[] height = new float[cells];
        Arrays.fill(height, Float.NaN);
        byte[] allowed = new byte[cells]; // 0 unknown, 1 yes, 2 no
        double[] cost = new double[cells];
        Arrays.fill(cost, Double.MAX_VALUE);
        int[] from = new int[cells];
        Arrays.fill(from, -1);
        boolean[] closed = new boolean[cells];

        int startCell = cellIndex((int) Math.round(sx / CELL) + half, (int) Math.round(sz / CELL) + half, size);
        cost[startCell] = 0.0;
        PriorityQueue<double[]> open = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        open.add(new double[]{heuristic(startCell, size, half, end), startCell});
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

        while (!open.isEmpty()) {
            int current = (int) open.poll()[1];
            if (closed[current]) continue;
            closed[current] = true;
            int ci = current % size, cj = current / size;
            double cx = (ci - half) * CELL, cz = (cj - half) * CELL;
            if (Math.sqrt(cx * cx + cz * cz) >= end) return reconstruct(current, from, size, half);

            double ch = cellHeight(current, size, half, height);
            for (int[] step : steps) {
                int ni = ci + step[0], nj = cj + step[1];
                if (ni < 0 || nj < 0 || ni >= size || nj >= size) continue;
                int next = cellIndex(ni, nj, size);
                if (closed[next] || !cellAllowed(next, zone, size, half, start, end, allowed)) continue;
                double nx = (ni - half) * CELL, nz = (nj - half) * CELL;
                double d = step[0] != 0 && step[1] != 0 ? CELL * Math.sqrt(2.0) : CELL;
                double dh = Math.abs(cellHeight(next, size, half, height) - ch);
                double slope = dh / d;
                double steep = Math.max(0.0, slope - MAX_GRADE);
                double rIn = Math.sqrt(cx * cx + cz * cz) - Math.sqrt(nx * nx + nz * nz);
                double edge = layout.distanceFromZoneCentreLine(nx, nz); // 0 centre .. 0.5 border
                double water = naturalHeight(nx, nz) <= cfg.seaLevel - 1 ? 0.6 * d : 0.0;
                double c = cost[current]
                        + d * (1.0 + 3.0 * Math.max(0.0, edge - 0.18))
                        + 2.5 * dh
                        + 60.0 * steep * steep * d
                        + 1.5 * Math.max(0.0, rIn)
                        + water;
                if (c < cost[next]) {
                    cost[next] = c;
                    from[next] = current;
                    open.add(new double[]{c + heuristic(next, size, half, end), next});
                }
            }
        }
        return null;
    }

    private double heuristic(int cell, int size, int half, double end) {
        double x = (cell % size - half) * CELL, z = (cell / size - half) * CELL;
        return Math.max(0.0, end - Math.sqrt(x * x + z * z));
    }

    private boolean cellAllowed(int cell, int zone, int size, int half, double start, double end, byte[] cache) {
        if (cache[cell] != 0) return cache[cell] == 1;
        double x = (cell % size - half) * CELL, z = (cell / size - half) * CELL;
        double r = Math.sqrt(x * x + z * z);
        boolean ok = r >= start - CELL && r <= end + 2 * CELL
                && layout.sectorZone(x, z) == zone
                && layout.distanceFromZoneCentreLine(x, z) <= 0.38;
        cache[cell] = (byte) (ok ? 1 : 2);
        return ok;
    }

    private double cellHeight(int cell, int size, int half, float[] cache) {
        float h = cache[cell];
        if (Float.isNaN(h)) {
            double x = (cell % size - half) * CELL, z = (cell / size - half) * CELL;
            h = (float) walkHeight(x, z);
            cache[cell] = h;
        }
        return h;
    }

    private List<double[]> reconstruct(int cell, int[] from, int size, int half) {
        List<double[]> out = new ArrayList<>();
        for (int c = cell; c >= 0; c = from[c]) {
            out.add(new double[]{(c % size - half) * CELL, (c / size - half) * CELL});
        }
        java.util.Collections.reverse(out);
        return out;
    }

    // -------------------------------------------------------------- shaping

    private static List<double[]> chaikin(List<double[]> pts) {
        if (pts.size() < 3) return pts;
        List<double[]> out = new ArrayList<>();
        out.add(pts.get(0));
        for (int i = 0; i < pts.size() - 1; i++) {
            double[] a = pts.get(i), b = pts.get(i + 1);
            out.add(new double[]{0.75 * a[0] + 0.25 * b[0], 0.75 * a[1] + 0.25 * b[1]});
            out.add(new double[]{0.25 * a[0] + 0.75 * b[0], 0.25 * a[1] + 0.75 * b[1]});
        }
        out.add(pts.get(pts.size() - 1));
        return out;
    }

    private static double[][] resample(List<double[]> pts, double spacing) {
        List<double[]> out = new ArrayList<>();
        out.add(pts.get(0));
        double carry = 0.0;
        for (int i = 0; i < pts.size() - 1; i++) {
            double[] a = pts.get(i), b = pts.get(i + 1);
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            double t = spacing - carry;
            while (t <= len) {
                out.add(new double[]{a[0] + (b[0] - a[0]) * t / len, a[1] + (b[1] - a[1]) * t / len});
                t += spacing;
            }
            carry = len - (t - spacing);
        }
        double[] last = pts.get(pts.size() - 1);
        double[] tail = out.get(out.size() - 1);
        if (Math.hypot(last[0] - tail[0], last[1] - tail[1]) > 0.25) out.add(last);
        double[] xs = new double[out.size()], zs = new double[out.size()];
        for (int i = 0; i < out.size(); i++) {
            xs[i] = out.get(i)[0];
            zs[i] = out.get(i)[1];
        }
        return new double[][]{xs, zs};
    }

    /** Graded height profile: within MAX_GRADE everywhere, mostly cutting through bumps rather than filling. */
    private double[] grade(double[] xs, double[] zs) {
        int n = xs.length;
        double[] raw = new double[n];
        for (int i = 0; i < n; i++) raw[i] = walkHeight(xs[i], zs[i]);
        double[] smooth = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0.0;
            int count = 0;
            for (int j = Math.max(0, i - 3); j <= Math.min(n - 1, i + 3); j++) {
                sum += raw[j];
                count++;
            }
            smooth[i] = sum / count;
        }
        double[] low = smooth.clone();
        double[] high = smooth.clone();
        for (int i = 1; i < n; i++) {
            low[i] = Math.min(low[i], low[i - 1] + MAX_GRADE);
            high[i] = Math.max(high[i], high[i - 1] - MAX_GRADE);
        }
        for (int i = n - 2; i >= 0; i--) {
            low[i] = Math.min(low[i], low[i + 1] + MAX_GRADE);
            high[i] = Math.max(high[i], high[i + 1] - MAX_GRADE);
        }
        double[] out = new double[n];
        for (int i = 0; i < n; i++) out[i] = low[i] + FILL_SHARE * (high[i] - low[i]);
        return out;
    }

    /** Height a walker stands on: the terrain, or the boardwalk on the water (its plank is at seaLevel). */
    private double walkHeight(double x, double z) {
        return Math.max(naturalHeight(x, z), cfg.seaLevel + 1.0);
    }

    private double naturalHeight(double x, double z) {
        return layout.naturalHeight((int) Math.floor(x), (int) Math.floor(z));
    }

    // ---------------------------------------------------------------- extras

    private void placeLanterns(Trail trail) {
        int spacing = cfg.paths.lanternSpacing;
        if (spacing <= 0) return;
        double offset = cfg.paths.width / 2.0 + 1.6;
        int side = 1;
        for (int i = spacing / 2; i < trail.xs.length - 1; i += spacing) {
            double dx = trail.xs[i + 1] - trail.xs[i], dz = trail.zs[i + 1] - trail.zs[i];
            double len = Math.max(1.0e-6, Math.hypot(dx, dz));
            int x = (int) Math.floor(trail.xs[i] - dz / len * offset * side);
            int z = (int) Math.floor(trail.zs[i] + dx / len * offset * side);
            lanterns.put(key(x, z), trail.zone);
            side = -side;
        }
    }

    private void indexSegments() {
        Long2ObjectOpenHashMap<IntArrayList> build = new Long2ObjectOpenHashMap<>();
        for (int t = 0; t < trails.size(); t++) {
            Trail trail = trails.get(t);
            for (int s = 0; s < trail.xs.length - 1; s++) {
                double minX = Math.min(trail.xs[s], trail.xs[s + 1]) - INFLUENCE;
                double maxX = Math.max(trail.xs[s], trail.xs[s + 1]) + INFLUENCE;
                double minZ = Math.min(trail.zs[s], trail.zs[s + 1]) - INFLUENCE;
                double maxZ = Math.max(trail.zs[s], trail.zs[s + 1]) + INFLUENCE;
                for (int hx = Math.floorDiv((int) Math.floor(minX), HASH); hx <= Math.floorDiv((int) Math.floor(maxX), HASH); hx++) {
                    for (int hz = Math.floorDiv((int) Math.floor(minZ), HASH); hz <= Math.floorDiv((int) Math.floor(maxZ), HASH); hz++) {
                        build.computeIfAbsent(key(hx, hz), k -> new IntArrayList()).add(t << 16 | s);
                    }
                }
            }
        }
        build.long2ObjectEntrySet().fastForEach(e -> segmentIndex.put(e.getLongKey(), e.getValue().toIntArray()));
    }

    private static int cellIndex(int i, int j, int size) {
        return j * size + i;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }
}
