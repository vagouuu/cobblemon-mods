#!/usr/bin/env python3
"""Generates the Safari Zone chapter for FTB Quests (the modpack's existing quest system).

Run from the repository root:
    python3 tools/gen_ftb_chapter.py [--ticket academy:safari_ticket_base] [--gold numismatic-overhaul:gold_coin]

Output: src/main/resources/cobblesafari_extras/ftbquests/safari_zone.snbt
The mod copies it into config/ftbquests/quests/chapters/ on launch, and again after an update that changes
this file (see config.json "installFtbQuestsChapter"); in between it can be edited with FTB Quests' in-game
editor like any chapter.

Tasks only use FTB Quests' built-in task types:
  * dimension    - visit the Safari
  * advancement  - cobblesafari:explore/<zone>, cobblesafari:capture/<species|any|rare|shiny>
  * stat         - cobblesafari:safari_captures / safari_rare_captures / safari_zones_discovered
Rewards only use existing modpack items (Safari Ticket, Numismatic Overhaul coins, Cobblemon items).
"""
import argparse
import math
import os

p = argparse.ArgumentParser()
p.add_argument("--ticket", default="academy:safari_ticket_base")
p.add_argument("--gold", default="numismatic-overhaul:gold_coin")
p.add_argument("--silver", default="numismatic-overhaul:silver_coin")
args = p.parse_args()

CHAPTER_ID = "5AFA212C00000001"  # keep in sync with questChapterId in config.json
OUT = os.path.join("src", "main", "resources", "cobblesafari_extras", "ftbquests", "safari_zone.snbt")

ZONES = [  # id, display name, legend species, legend display name (zone order = zones.json)
    # Legends are rare spawns of their zone (tools/gen_spawns.py), so they have a capture advancement
    # and their sightings are announced.
    ("grasslands", "Grasslands", "snorlax", "Snorlax"),
    ("forest", "Forest", "scyther", "Scyther"),
    ("wetlands", "Wetlands", "gengar", "Gengar"),
    ("lake", "Lake", "milotic", "Milotic"),
    ("canyon", "Canyon", "aerodactyl", "Aerodactyl"),
    ("tundra", "Tundra", "absol", "Absol"),
    ("volcano", "Volcano", "tyranitar", "Tyranitar"),
    ("jungle", "Jungle", "sylveon", "Sylveon"),
]

_counter = {"q": 0x100, "t": 0x200, "r": 0x300}


def new_id(kind):
    _counter[kind] += 1
    return f"5AFA212C0000{_counter[kind]:04X}"


def s(text):
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"') + '"'


def item_reward(item, count):
    return {"id": new_id("r"), "type": "item", "item": {"id": item, "count": 1}, "count": count}


def task(kind, **fields):
    return {"id": new_id("t"), "type": kind, **fields}


quests = []


def quest(title, subtitle, description, x, y, tasks, rewards, deps=(), icon=None, shape=None, size=None,
          optional=False):
    q = {
        "id": new_id("q"),
        "title": title,
        "subtitle": subtitle,
        "description": description,
        "x": float(x),
        "y": float(y),
        "dependencies": list(deps),
        "tasks": tasks,
        "rewards": rewards,
    }
    if icon:
        q["icon"] = {"id": icon, "count": 1}
    if shape:
        q["shape"] = shape
    if size:
        q["size"] = float(size)
    if optional:
        q["optional"] = True
    quests.append(q)
    return q["id"]


T, G, SV = args.ticket, args.gold, args.silver

welcome = quest(
    "Welcome to the Safari", "Step through a Safari Portal",
    ["Pay a &6Safari Ticket&r or &61 Gold&r at a Safari Portal for &e30 minutes&r in the Safari Zone.",
     "",
     "You receive &a32 Safari Balls&r at the gate. Only Safari Balls work inside, and battles are not allowed:",
     "sneak up on wild Pokémon and throw!"],
    0, 0, [task("dimension", dimension="cobblesafari:safari")],
    [item_reward(T, 1)], icon="cobblemon:safari_ball", shape="gear", size=2.0)

explore_ids = {}
legend_ids = {}
for i, (zid, name, species, species_name) in enumerate(ZONES):
    a = (i + 0.5) * 2 * math.pi / len(ZONES)
    ex, ey = round(math.cos(a) * 4, 1), round(math.sin(a) * 4, 1)
    explore_ids[zid] = quest(
        f"{name} Explorer", f"Explore the {name} zone",
        [f"Follow the signposted path from the Safari hub into the &e{name}&r zone."],
        ex, ey, [task("advancement", advancement=f"cobblesafari:explore/{zid}", criterion="")],
        [item_reward(T, 1)], deps=[welcome], icon="minecraft:filled_map")
    lx, ly = round(math.cos(a) * 7, 1), round(math.sin(a) * 7, 1)
    article = "an" if species_name[0] in "AEIOU" else "a"
    legend_ids[zid] = quest(
        f"{species_name} of the {name}", f"Catch {article} {species_name} in the Safari",
        [f"A rare Pokémon of the &e{name}&r zone. Keep an eye on the chat: rare sightings are announced!"],
        lx, ly, [task("advancement", advancement=f"cobblesafari:capture/{species}", criterion="")],
        [item_reward(T, 2), item_reward(G, 1)], deps=[explore_ids[zid]], icon="cobblemon:safari_ball",
        shape="diamond")

# Exploration milestones
half = quest("Seasoned Explorer", "Discover 4 Safari zones",
             ["Discover four different zones of the Safari."],
             11, -2, [task("stat", stat="cobblesafari:safari_zones_discovered", value=4)],
             [item_reward(T, 2)], deps=[welcome], icon="minecraft:compass")
quest("Safari Cartographer", "Discover all 8 Safari zones",
      ["Visit every zone of the Safari: Grasslands, Forest, Wetlands, Lake, Canyon, Tundra, Volcano and Jungle."],
      11, 0, [task("stat", stat="cobblesafari:safari_zones_discovered", value=8)],
      [item_reward(T, 5), item_reward(G, 1)], deps=[half], icon="minecraft:map", shape="hexagon", size=1.5)

# Capture chain
first = quest("First Catch", "Catch a Pokémon in the Safari",
              ["Catch any Pokémon with a Safari Ball."],
              -11, -3, [task("advancement", advancement="cobblesafari:capture/any", criterion="")],
              [item_reward(SV, 5)], deps=[welcome], icon="cobblemon:safari_ball")
c10 = quest("Safari Collector", "Catch 10 Pokémon in the Safari", ["Catch 10 Pokémon inside the Safari Zone."],
            -11, -1, [task("stat", stat="cobblesafari:safari_captures", value=10)],
            [item_reward(G, 1)], deps=[first], icon="cobblemon:safari_ball")
c25 = quest("Safari Hunter", "Catch 25 Pokémon in the Safari", ["Catch 25 Pokémon inside the Safari Zone."],
            -11, 1, [task("stat", stat="cobblesafari:safari_captures", value=25)],
            [item_reward(T, 2), item_reward(G, 1)], deps=[c10], icon="cobblemon:safari_ball")
quest("Safari Master", "Catch 50 Pokémon in the Safari", ["Catch 50 Pokémon inside the Safari Zone."],
      -11, 3, [task("stat", stat="cobblesafari:safari_captures", value=50)],
      [item_reward(T, 5), item_reward(G, 3)], deps=[c25], icon="cobblemon:safari_ball", shape="hexagon", size=1.5)

# Rare chain
rare = quest("Rare Find", "Catch a rare Pokémon in the Safari",
             ["Rare Pokémon (and shinies) are announced in chat when they appear. Catch one!"],
             -13.5, -1, [task("advancement", advancement="cobblesafari:capture/rare", criterion="")],
             [item_reward(T, 3)], deps=[first], icon="minecraft:spyglass")
quest("Rare Collector", "Catch 5 rare Pokémon in the Safari", ["Catch five rare Pokémon in the Safari Zone."],
      -13.5, 1, [task("stat", stat="cobblesafari:safari_rare_captures", value=5)],
      [item_reward(T, 5), item_reward(G, 2)], deps=[rare], icon="minecraft:spyglass", shape="hexagon")
quest("Shiny Safari", "Catch a shiny Pokémon in the Safari", ["The rarest prize of all."],
      -13.5, 3, [task("advancement", advancement="cobblesafari:capture/shiny", criterion="")],
      [item_reward(G, 5)], deps=[first], icon="minecraft:nether_star", optional=True)


# ------------------------------------------------------------------ SNBT writer (FTB style)
def fmt(v, ind):
    pad = "\t" * ind
    if isinstance(v, bool):
        return "true" if v else "false"
    if isinstance(v, float):
        return f"{v}d"
    if isinstance(v, int):
        return str(v)
    if isinstance(v, str):
        return s(v)
    if isinstance(v, list):
        if not v:
            return "[ ]"
        if all(isinstance(x, str) for x in v):
            return "[\n" + "".join(f"{pad}\t{s(x)}\n" for x in v) + f"{pad}]"
        return "[\n" + "".join(f"{pad}\t{fmt(x, ind + 1)}\n" for x in v) + f"{pad}]"
    if isinstance(v, dict):
        return "{\n" + "".join(f"{pad}\t{k}: {fmt(v[k], ind + 1)}\n" for k in sorted(v)) + f"{pad}}}"
    raise TypeError(type(v))


chapter = {
    "id": CHAPTER_ID,
    "group": "",
    "order_index": 0,
    "filename": "safari_zone",
    "title": "Safari Zone",
    "subtitle": ["Explore the 8 zones of the Safari and catch rare Pokémon"],
    "icon": {"id": "cobblemon:safari_ball", "count": 1},
    "default_quest_shape": "",
    "default_hide_dependency_lines": False,
    "quest_links": [],
    "quests": quests,
}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w") as f:
    f.write(fmt(chapter, 0) + "\n")
print(f"wrote {OUT}: {len(quests)} quests")
