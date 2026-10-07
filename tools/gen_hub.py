#!/usr/bin/env python3
"""Generates the Safari hub structure: src/main/resources/data/cobblesafari/structure/hub.nbt

Run from the repository root:  python3 tools/gen_hub.py
The structure is a normal vanilla structure file. You can also build your own hub in-game,
save it with a Structure Block as "cobblesafari:hub" and ship it in a data pack instead.

Layout (template y=0 is the hub ground level, the template centre is the hub centre):
  * circular plaza (r=23) with eight mud-brick spokes pointing at the eight zones
  * a thatched Safari Lodge (15x15) in the middle, doors east and west
  * inside: arrival emblem (centre), Safari desk (north) and Quest board (south)
  * lantern posts and azalea bushes around the plaza
Zone signposts and the two Cobblemon NPCs are added by the mod (HubBuilder).
"""
import gzip
import math
import os
import struct

SIZE = 49
C = SIZE // 2
HEIGHT = 18
PLAZA_R = 23
ZONES = 8          # must match zones.json
ROTATION = 0.0     # zones.json rotationDegrees
DATA_VERSION = 3955  # Minecraft 1.21.1

OUT = os.path.join("src", "main", "resources", "data", "cobblesafari", "structure", "hub.nbt")

# ------------------------------------------------------------------ tiny NBT writer
TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


class Int(int):
    pass


def _payload(tag, value):
    if tag == TAG_INT:
        return struct.pack(">i", value)
    if tag == TAG_STRING:
        b = value.encode("utf-8")
        return struct.pack(">H", len(b)) + b
    if tag == TAG_LIST:
        if not value:
            return struct.pack(">bi", TAG_END, 0)
        inner = _tag_of(value[0])
        return struct.pack(">bi", inner, len(value)) + b"".join(_payload(inner, v) for v in value)
    if tag == TAG_COMPOUND:
        out = b""
        for k, v in value.items():
            t = _tag_of(v)
            kb = k.encode("utf-8")
            out += struct.pack(">bH", t, len(kb)) + kb + _payload(t, v)
        return out + struct.pack(">b", TAG_END)
    raise ValueError(tag)


def _tag_of(v):
    if isinstance(v, int):
        return TAG_INT
    if isinstance(v, str):
        return TAG_STRING
    if isinstance(v, list):
        return TAG_LIST
    if isinstance(v, dict):
        return TAG_COMPOUND
    raise TypeError(type(v))


def write_nbt(path, root):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    data = struct.pack(">bH", TAG_COMPOUND, 0) + _payload(TAG_COMPOUND, root)
    with gzip.open(path, "wb") as f:
        f.write(data)


# ------------------------------------------------------------------ build
blocks = {}  # (x, y, z) relative to centre -> (name, props)


def put(x, y, z, name, **props):
    blocks[(x, y, z)] = (name, {k: str(v).lower() for k, v in props.items()})


def get(x, y, z):
    return blocks.get((x, y, z), ("minecraft:air", {}))[0]


# Clear the plaza volume (removes grass/flowers/trees) and lay the plaza floor.
for x in range(-C, C + 1):
    for z in range(-C, C + 1):
        r = math.hypot(x, z)
        if r > PLAZA_R + 0.5:
            continue
        for y in range(1, HEIGHT):
            put(x, y, z, "minecraft:air")
        if r > PLAZA_R - 1.5:
            put(x, 0, z, "minecraft:stone_bricks")
        elif 14.5 <= r <= 15.5:
            put(x, 0, z, "minecraft:mossy_stone_bricks")
        else:
            put(x, 0, z, "minecraft:polished_andesite")

# Spokes towards the zones (centre angle of zone i = rotation + (i + 0.5) * 360 / zones).
for i in range(ZONES):
    a = math.radians(ROTATION) + (i + 0.5) * 2 * math.pi / ZONES
    dx, dz = math.cos(a), math.sin(a)
    for x in range(-C, C + 1):
        for z in range(-C, C + 1):
            along = x * dx + z * dz
            lateral = abs(-x * dz + z * dx)
            if 8 <= along <= PLAZA_R + 0.5 and lateral <= 1.6 and math.hypot(x, z) <= PLAZA_R + 0.5:
                put(x, 0, z, "minecraft:mud_bricks")

# Lantern posts and azalea bushes between the spokes.
for i in range(ZONES):
    a = math.radians(ROTATION) + i * 2 * math.pi / ZONES
    lx, lz = round(math.cos(a) * 17), round(math.sin(a) * 17)
    for y in (1, 2, 3):
        put(lx, y, lz, "minecraft:spruce_fence")
    put(lx, 4, lz, "minecraft:lantern", hanging=False)
    bx, bz = round(math.cos(a) * 21), round(math.sin(a) * 21)
    put(bx, 1, bz, "minecraft:flowering_azalea_leaves", persistent=True, distance=1)
    put(bx, 0, bz, "minecraft:moss_block")
    for ox, oz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        if math.hypot(bx + ox, bz + oz) <= PLAZA_R - 1.5:
            put(bx + ox, 1, bz + oz, "minecraft:azalea_leaves", persistent=True, distance=1)

# ----- Safari Lodge -----
L = 7  # half size of the walls
for x in range(-L, L + 1):
    for z in range(-L, L + 1):
        edge = abs(x) == L or abs(z) == L
        put(x, 0, z, "minecraft:stone_bricks" if edge else "minecraft:spruce_planks")

# Arrival emblem
put(0, 0, 0, "minecraft:sea_lantern")
for x in range(-2, 3):
    for z in range(-2, 3):
        d = max(abs(x), abs(z))
        if d == 1:
            put(x, 0, z, "minecraft:green_terracotta")
        elif d == 2:
            put(x, 0, z, "minecraft:smooth_sandstone")

PILLARS = {-7, -3, 3, 7}
for x in range(-L, L + 1):
    for z in range(-L, L + 1):
        if not (abs(x) == L or abs(z) == L):
            continue
        along = z if abs(x) == L else x  # coordinate along this wall
        door = abs(x) == L and abs(along) <= 1  # doors on east/west walls
        corner = abs(x) == L and abs(z) == L
        for y in range(1, 5):
            if corner or along in PILLARS:
                put(x, y, z, "minecraft:stripped_spruce_log", axis="y")
            elif y == 4:
                put(x, y, z, "minecraft:stripped_spruce_log", axis="z" if abs(x) == L else "x")
            elif door:
                put(x, y, z, "minecraft:air")
            elif y == 1:
                put(x, y, z, "minecraft:mud_bricks")
            elif abs(along) == 5 and y in (2, 3):
                put(x, y, z, "minecraft:glass_pane")
            else:
                put(x, y, z, "minecraft:packed_mud")

# Hipped thatch roof: spruce eaves, then stepped hay rings, then a ridge cap.
for k in range(0, 8):
    d = 8 - k
    y = 5 + k
    for x in range(-d, d + 1):
        for z in range(-d, d + 1):
            if max(abs(x), abs(z)) != d:
                continue
            if k == 0:
                if abs(z) == d:
                    facing = "south" if z < 0 else "north"
                else:
                    facing = "east" if x < 0 else "west"
                put(x, y, z, "minecraft:spruce_stairs", facing=facing, half="bottom", shape="straight")
            else:
                put(x, y, z, "minecraft:hay_block", axis="y")
put(0, 13, 0, "minecraft:dark_oak_planks")
for y in (14, 15):
    put(0, y, 0, "minecraft:spruce_fence")
put(0, 16, 0, "minecraft:lantern", hanging=False)

# Lights inside
for y in range(9, 13):
    put(0, y, 0, "minecraft:chain", axis="y")
put(0, 8, 0, "minecraft:lantern", hanging=True)
for x, z in ((4, 0), (-4, 0), (0, 4), (0, -4)):
    put(x, 8, z, "minecraft:chain", axis="y")  # hangs from the roof ring at y=9
    put(x, 7, z, "minecraft:lantern", hanging=True)

# North: Safari desk (the Safari NPC stands behind it at z=-5)
for x in range(-3, 4):
    if abs(x) == 3:
        put(x, 1, -3, "minecraft:barrel", facing="up")
    else:
        put(x, 1, -3, "minecraft:stripped_spruce_wood", axis="x")
        put(x, 2, -3, "minecraft:spruce_slab", type="bottom")
for x in (-6, -5, 5, 6):
    for y in (1, 2):
        put(x, y, -6, "minecraft:bookshelf")
put(-4, 1, -6, "minecraft:cartography_table")
put(4, 1, -6, "minecraft:barrel", facing="up")
put(-4, 2, -6, "minecraft:potted_fern")

# South: Quest board (the Quest NPC stands in front of it at z=4)
for x in range(-2, 3):
    for y in (2, 3):
        put(x, y, 6, "minecraft:stripped_dark_oak_wood", axis="x")
for x in (-2, 2):
    put(x, 1, 5, "minecraft:lectern", facing="north")
put(-6, 1, 6, "minecraft:potted_azalea_bush")
put(6, 1, 6, "minecraft:potted_azalea_bush")
put(6, 1, -6, "minecraft:potted_flowering_azalea_bush")
put(-6, 1, -5, "minecraft:potted_flowering_azalea_bush")

# Benches by the doors
for z in (-5, 5):
    for x in (-5, 5):
        put(x, 1, z, "minecraft:spruce_stairs", facing="south" if z < 0 else "north", half="bottom", shape="straight")

# ------------------------------------------------------------------ serialise
palette, index, entries = [], {}, []
for (x, y, z), (name, props) in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
    key = (name, tuple(sorted(props.items())))
    if key not in index:
        index[key] = len(palette)
        entry = {"Name": name}
        if props:
            entry["Properties"] = dict(sorted(props.items()))
        palette.append(entry)
    entries.append({"pos": [Int(x + C), Int(y), Int(z + C)], "state": Int(index[key])})

write_nbt(OUT, {
    "DataVersion": Int(DATA_VERSION),
    "size": [Int(SIZE), Int(HEIGHT), Int(SIZE)],
    "palette": palette,
    "blocks": entries,
    "entities": [],
})
print(f"wrote {OUT}: {len(entries)} blocks, {len(palette)} states")
