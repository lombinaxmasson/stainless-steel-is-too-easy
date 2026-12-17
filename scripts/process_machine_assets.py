"""Generate native layered recipe-machine models and original 16 px front sprites (Python 3.9+)."""
import json
import re
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "common/src/main"
ASSETS = ROOT / "resources/assets/ssite"
SOURCE = ROOT / "java/com/lombinaxmasson/ssite/machine/ProcessMachines.java"
HOST = "gt6ce:block/machines/"
MODEL = "ssite:block/machine/basic/"
TEMPLATE = "ssite:block/machine/process/"
PANEL = "ssite:block/machine/process/"
FACES = ("north", "east", "south", "west", "up", "down")

# GT6CE 1.0.10 shares identical textures across machines. A north-facing left inlet is on the east.
# Square sockets carry solids, circular sockets carry fluids. Keep unused walls bare.
PORTS = {
    "up": "autoclave_overlay_left",
    "south": "autoclave_overlay_right",
    "east": "autoclave_overlay_bottom",
    "west": "autoclave_overlay_back",
}
# Casing, idle overlay, running/active overlay.
POWER = {
    "HU": ("hull", "catalyticcracker_overlay_bottom", "crystallisationcrucible_overlay_active_bottom"),
    "RU": ("burnmixer_colored_bottom", "burnmixer_overlay_bottom", "burnmixer_overlay_bottom"),
    "EU": ("hull", "autocrafter_overlay_bottom", "autocrafter_overlay_active_bottom"),
    "KU": ("hull", "compressor_overlay_left", "compressor_overlay_left"),
    "LU": ("hull", "laserengraver_overlay_top", "laserengraver_overlay_active_top"),
}

# The inner opening is twelve pixels wide. Its height and position follow the working part.
# Digits are steel values. Letters a-f are the charge, gas, lamp or bath while working.
# A colon is a moving highlight, + moves down, ^ moves up, and ~ is a rippling surface.
PALETTES = {
    "heat": "510500 970e00 e63000 ff7400 ffc02c fff4ad",
    "melt": "8c1400 d13600 fd7600 ffaf0e ffd957 ffffe6",
    "gas": "271633 543477 80539d ac82bc d5afea fbe2ff",
    "salt": "253712 486512 859d1d bacc35 e2ed79 fffff3",
    "water": "000753 081996 1645c0 287ce7 68c6ff d6fcff",
    "oil": "341600 603200 995900 c98a13 eeb333 fff2a3",
    "aqua": "002d37 00535f 008b99 00c8c4 71fff0 e5ffff",
    "uv": "190254 33059e 6f23ce a45af6 cba1ff f6edff",
    "red": "430000 780200 a90f02 da3915 ff9961 ffffcf",
}

# Every design is shared by all material grades. Leave the casing visible outside the frame.
FRONTS = {
    # A bank of tuyeres below a charcoal bed.
    "reduction_furnace": (6, "heat", """
..65....43..
..20....10..
.aa..aa..aa.
bbccbbccbbcc
cddddeeddddc
ss1ss11ss1ss
.1d1.11.1d1.
"""),
    # Tilted rotary kiln, with two steel bands crossing the hot lining.
    "calcining_furnace": (5, "heat", """
..........23
......237894
..23897833bc
897833b91cde
23b91cd61eec
cdd61ee21a..
eea21a......
"""),
    # Gas nozzles over a pair of boats on the hearth.
    "process_furnace": (6, "gas", """
..62.....51.
..84.....73.
aa+aaaaaa+aa
abbbccccbbba
17532bb65421
.431aaaa320.
ssssssssssss
"""),
    # Side-tapping crucible pouring into a shallow mould.
    "melting_furnace": (5, "melt", """
.84.........
.72....543..
8dccddee94..
.6deeec1.d..
..6421...d..
.........+..
......8eeed2
.......5421.
"""),
    # Heating elements interleaved with two full-width trays.
    "heat_treatment_furnace": (5, "heat", """
bccccccccccb
...7431.....
ssssssssssss
..bcccccba..
.....86431..
ssssssssssss
bccddddddccb
"""),
    # Agitator, partition and overflow weir.
    "mixer_settler": (1, "oil", """
..73........
..51..6.....
~~51~~5ddddd
cc51cc4bbbb0
c::::c3aaaa0
bbbbaa2aaaa0
aaaaaaaaaaa0
"""),
    "ion_exchange_column": (1, "oil", """
..87....65..
.7ss3..6ss2.
.6+c2..5+c1.
.5c+2..4c+1.
.4892..3671.
.4752..3541.
..31....21..
"""),
    # End plates, compression bolts and folded membrane pack.
    "membrane_filter": (3, "aqua", """
.8........4.
sssss5555333
.7c8c7c6c53.
94+6+5+4+321
.6a4a3a2a12.
sssss4444222
.5........2.
"""),
    "uv_oxidizer": (1, "uv", """
.77..65..43.
.33..22..11.
bffbbffbbffb
affccffccffa
affbbffbbffa
.42aa32aa21.
~~~~~~~~~~~~
"""),
    "hydrometallurgical_tank": (1, "aqua", """
..84........
..51.....^..
~~41~~~~~~~~
c::::cc^cccc
bb^bbbbbb^bb
a4a21a32aaaa
742104532164
"""),
    "stirred_reactor": (1, "water", """
....9752....
.....62.....
.....62.....
~~~~~52~~~~~
bb:::52:::bb
abbbb42bbbba
aa::::::::aa
"""),
    # Thick bolted cover with a clamping bar and a small pressure sight.
    "pressure_reactor": (3, "oil", """
..6898764...
.874332153..
7611aaaa043.
9521c^cc0132
sssss65sssss
5411bb^b0021
.443222110..
..4321100...
"""),
    # Twin intermeshing rotors in rubber compound.
    "internal_mixer": (2, "red", """
..731..631..
.8:::35:::3.
73aa:20:aa32
94b5310136b3
52:ba10ab:21
.4:::11:::1.
..21bbbb10..
"""),
    "tubular_reactor": (4, "heat", """
8ccccccccca.
..........d2
.bdddddddda.
6d..........
.ceeeeeeeeb.
..........d2
4bdddddddda.
"""),
    "wet_spinning_machine": (1, "water", """
.8776655443.
..2.2.2.2.2.
..+.7.+.7.+.
..7.+.7.+.7.
..+.7.+.7.+.
~~7~+~7~+~7~
bbcbcbcbbcb1
"""),
    "polisher": (5, "aqua", """
.....73.....
.....63.....
..sssss543..
..::::::::..
...cddcc.^..
.9866544321.
ssssssssssss
"""),
    # Wafer boat viewed from the side inside a horizontal hot zone.
    "diffusion_furnace": (4, "heat", """
abccccccccba
..7.7.7.7.7.
bb8b8b8b8b8b
ba6a6a6a6a6b
a.4.4.4.4.4a
.ssssssssss.
bcddddddddcb
"""),
    "vacuum_coater": (1, "gas", """
..sssss432..
...ccddcc...
....+bb+....
...+b..b+...
..+b.+..b+..
.9877655443.
....6432....
"""),
}

def gray(brightness):
    return bytes([max(0, min(255, round(brightness)))] * 3 + [255])


def sprite(name, working):
    top, palette, drawing = FRONTS[name]
    rows = drawing.strip().splitlines()
    if not all(len(row) == 12 for row in rows) or top + len(rows) + 2 > 16:
        raise ValueError(f"Out-of-bounds window for {name}: {rows}")
    colors = [bytes.fromhex(code + "ff") for code in PALETTES[palette].split()]
    frames = 4 if working else 1

    def pixel(x, y, tick):
        # Unpainted steel lips catch the light on the left. The outer apron is transparent.
        if x < 0 or x > 13 or y < 0 or y > len(rows) + 1:
            return bytes(4)
        if x in (0, 13) or y in (0, len(rows) + 1):
            return gray(240 - 11 * x - 8 * y)
        mark = rows[y - 1][x - 1]
        if mark == ".":
            return gray(0)
        if mark.isdigit():
            return gray(18 + 26 * int(mark))
        if mark == "s":
            return gray(218 - 12 * x - 5 * y)
        if mark == ":":
            shift = tick if working else 0
            return gray((236, 154, 67, 26)[(x + y + shift) % 4])
        if mark in "+^":
            phase = (y + (tick if mark == "^" else -tick) + (x // 2)) % 4
            if working and phase == 0:
                return colors[5]
            if working and name in ("membrane_filter", "pressure_reactor", "melting_furnace"):
                return colors[3 if name == "melting_furnace" else 1]
            if name == "wet_spinning_machine":
                return gray(119 if working else 30)
            return gray(0)
        if not working:
            if name in ("tubular_reactor", "silicon_deposition_furnace", "uv_oxidizer"):
                return gray(84 - 3 * x - 2 * y)
            return gray(0)
        if mark == "~":
            return colors[(2, 3, 3, 4)[(x // 2 + tick) % 4]]
        index = "abcdef".index(mark)
        if palette in ("heat", "melt"):
            index += (0, 1, 0, -1)[(x // 3 + tick + y // 4) % 4]
        return colors[max(0, min(5, index))]

    strips = []
    for frame in range(frames):
        strips.append(b"".join(b"\0" + b"".join(pixel(x - 1, y - top, frame) for x in range(16)) for y in range(16)))
    if len(set(strips)) == 1:
        strips = strips[:1]
    return strips


def chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))


def texture(path, strips):
    # Raw RGBA sprites, each frame exactly one Minecraft atlas tile.
    path.parent.mkdir(parents=True, exist_ok=True)
    header = struct.pack(">IIBBBBB", 16, 16 * len(strips), 8, 6, 0, 0, 0)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
                     + chunk(b"IDAT", zlib.compress(b"".join(strips), 9)) + chunk(b"IEND", b""))
    metadata = path.with_suffix(".png.mcmeta")
    if len(strips) > 1:
        write(metadata, {"animation": {"frametime": 2}})
    elif metadata.is_file():
        metadata.unlink()


def write(path, body):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(body, indent=2) + "\n", encoding="utf8")


def template(ports):
    # MaterialBlockBakedModel in GT6CE 1.0.10 tints the colored layer and leaves overlays literal.
    # Keep the UV origin fixed when lifting a decal slightly off its mounting face.
    def layer(faces, casing):
        result = {}
        for face in faces:
            channel = ("socket" if face == "down" else "case") if casing else face
            quad = {"uv": [0, 0, 16, 16], "texture": "#" + channel, "cullface": face}
            if casing:
                quad["tintindex"] = 0
            result[face] = quad
        d = 0 if casing else 0.001
        return {"from": [-d] * 3, "to": [16 + d] * 3, "faces": result}

    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
            "textures": {"particle": "#case", "case": HOST + "casing/hull",
                         **{side: HOST + "shared_overlay/" + PORTS[side] for side in ports}},
            "elements": [layer(FACES, True), layer(["north", "down", *ports], False)]}


def models(machine, family, power, layout):
    casing, idle, running = POWER[power]
    states = {}
    for suffix in ("", "_running", "_active"):
        front = PANEL + ("overlay_active" if suffix == "_active" else "overlay") + "/" + family
        textures = {"north": front, "socket": HOST + "casing/" + casing,
                    "down": HOST + "shared_overlay/" + (running if suffix else idle)}
        write(ASSETS / f"models/block/machine/basic/{machine}{suffix}.json",
              {"parent": TEMPLATE + layout, "render_type": "minecraft:cutout", "textures": textures})
    for rotation, facing in enumerate(("north", "east", "south", "west")):
        for lit in (False, True):
            for running in (False, True):
                suffix = "_active" if lit else "_running" if running else ""
                key = f"facing={facing},lit={str(lit).lower()},running={str(running).lower()}"
                states[key] = {"model": MODEL + machine + suffix, "y": rotation * 90}
    write(ASSETS / f"blockstates/{machine}.json", {"variants": states})
    write(ASSETS / f"models/item/{machine}.json", {"parent": MODEL + machine})


def build():
    # Only the two long-standing block ids omit the material suffix.
    source = SOURCE.read_text(encoding="utf8")
    definitions = re.findall(r'^    ([A-Z_]+)\("[^"]+", EnergyType\.(\w+),\s*([^)]+)\)', source, re.MULTILINE)
    if {key.lower() for key, _, _ in definitions} != set(FRONTS):
        raise ValueError("Missing machine front or unexpected declaration format")
    templates = {}
    total = 0
    for enum, energy, fields in definitions:
        family = enum.lower()
        for folder in ("overlay", "overlay_active"):
            texture(ASSETS / f"textures/block/machine/process/{folder}/{family}.png",
                    sprite(family, folder == "overlay_active"))
        parts = [field.strip() for field in fields.split(",")]
        ports = [face for face, count in zip(PORTS, parts) if int(count)]
        layout = "ports_" + "_".join(ports)
        templates[layout] = template(ports)
        for grade in parts[7:]:
            material = grade.lower().removeprefix("rotary_")
            machine = family + "_" + material
            if machine in ("reduction_furnace_steel", "process_furnace_stainless_steel"):
                machine = family
            models(machine, family, energy, layout)
            total += 1
    for layout, model in templates.items():
        write(ASSETS / f"models/block/machine/process/{layout}.json", model)
    print(f"{len(definitions)} front pairs, {len(templates)} shared casing layouts, {total} machines")


if __name__ == "__main__":
    build()
