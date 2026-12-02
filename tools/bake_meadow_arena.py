"""Rebuild the Paladin's hall inside the shipped Lilac Meadows export."""

import gzip
from collections import defaultdict
from io import BytesIO
from itertools import groupby
from pathlib import Path
from struct import calcsize, pack, unpack

from bake_goldenwood import AIR, FIXTURES, HEIGHT, LANDMARKS, PALETTE, WORLD
from bake_goldenwood import box, get_block, material, set_block

MAP = Path(__file__).resolve().parents[1] / "src/main/resources/data/magicrpg/island/lilac_meadows.bin.gz"
FLOOR = 81
NORTH = -26
SOUTH = 4
GATE_CHEST = (17, 83, -24)
COIL_CHEST = (11, 83, 7)

WHITE = material("magicrpg:white_stone")
HONEY = material("magicrpg:honeystone_bricks")
ARCANE = material("thaumcraft:arcane_stone_bricks")
AMBER = material("thaumcraft:amber_bricks")
THAUMIUM = material("thaumcraft:thaumium_block")
DARK = material("deepslate_tiles")
TEAL = material("waxed_oxidized_cut_copper")
PEARL = material("pearlescent_froglight[axis=y]")
OCHRE = material("ochre_froglight[axis=y]")
SEA = material("sea_lantern")
CHAIN = material("iron_chain[axis=y,waterlogged=false]")
CHEST = material("chest[facing=south,type=single,waterlogged=false]")

PENNANTS = {face: material(f"magicrpg:meadow_pennant[facing={face}]")
            for face in ("east", "south", "west")}
CRYSTALS = {face: material(f"magicrpg:ancient_crystals[facing={face},waterlogged=false]")
            for face in ("east", "south", "west")}

WINDOW = (
    "   #   ",
    "  #p#  ",
    " #mpm# ",
    "#vmamv#",
    "#mavam#",
    "#cabac#",
    "#cbabc#",
    "#mbybm#",
    "#vmpmv#",
    " #cvc# ",
    "  #b#  ",
    "   #   ",
)
GLAZING = {
    glyph: (material(f"{color}_stained_glass"), light)
    for glyph, color, light in (
        ("v", "purple", PEARL), ("m", "magenta", PEARL), ("p", "pink", PEARL),
        ("c", "cyan", SEA), ("b", "light_blue", SEA),
        ("a", "orange", OCHRE), ("y", "yellow", OCHRE),
    )
}


def half_width(z):
    return 21 - max(0, -23 - z, z + 3)


def clear_old_masonry():
    # Leave the bridge decks, wing stairs, crypt and the northern postern in place.
    for lo, hi in ((-20, -6), (6, 20)):
        for z in (0, 16):
            box(lo, 82, z, hi, 91, z + 10, AIR)
    FIXTURES.pop((13, 82, 3), None)
    box(-23, 82, -24, 23, 103, -2, AIR)
    box(-20, 82, -1, 20, 103, 2, AIR)
    box(-18, 82, 3, 18, 103, 4, AIR)
    box(-19, 82, -26, 19, 108, -25, AIR)
    for side in (-1, 1):
        lo, hi = sorted((side * 22, side * 26))
        box(lo, 82, -19, hi, 98, -15, AIR)
        box(lo, 81, -19, hi, 81, -15, ARCANE)


def arena_floor():
    for z in range(NORTH, SOUTH + 1):
        width = half_width(z)
        for x in range(-width, width + 1):
            distance = abs(x) + abs(z + 17)
            tile = DARK
            if distance <= 6 or x % 6 == 0 or z % 6 == 0:
                tile = ARCANE
            if distance == 7:
                tile = TEAL
            if abs(x) >= width - 1:
                tile = HONEY if abs(x) == width else WHITE
            elif x % 6 == 0 and z % 6 == 0:
                tile = PEARL
            set_block(x, FLOOR, z, tile)
    for z in range(5, 32):
        for x in range(-2, 3):
            set_block(x, FLOOR, z, WHITE if abs(x) == 2 else ARCANE)
    for z in (6, 12, 18, 24, 30):
        for x in range(-18, 19, 6):
            if get_block(x, 82, z) == AIR:
                set_block(x, FLOOR, z, OCHRE)


def window(cx, bottom, cz, dx, dz):
    for y, row in enumerate(reversed(WINDOW), start=bottom):
        for offset, glyph in enumerate(row, start=-3):
            x, z = cx + offset * dz, cz + offset * dx
            if glyph == "#":
                set_block(x, y, z, HONEY)
            elif glyph in GLAZING:
                glass, light = GLAZING[glyph]
                set_block(x, y, z, glass)
                set_block(x - dx, y, z - dz, light)


def side_walls():
    for side, face in ((-1, "east"), (1, "west")):
        for z in range(NORTH, SOUTH + 1):
            x = side * half_width(z)
            lo, hi = sorted((x, x + 2 * side))
            crown = 101 - max(0, z + 3) // 2
            box(lo, 82, z, hi, crown, z, ARCANE)
            box(x, 82, z, x, 84, z, DARK)
            set_block(x, 84, z, TEAL)
            set_block(x, 85, z, WHITE)
            set_block(x, crown - 1, z, THAUMIUM)
            set_block(x, crown, z, HONEY)
        for z in (-23, -16, -8, -3):
            x = side * 20
            box(x, 82, z, x, 100, z, WHITE)
            for y in (83, 91, 98):
                set_block(x, y, z, AMBER)
            set_block(x - side, 88, z, CRYSTALS[face])
        for z in (-20, -6):
            window(side * 21, 86, z, -side, 0)
        # A low arch in each side wall connects the galleries to the fighting floor.
        lo, hi = sorted((side * 21, side * 23))
        box(lo, 82, -14, hi, 88, -10, AIR)
        box(lo, 89, -13, hi, 90, -11, AIR)
        x = side * 20
        for z in (-15, -9):
            box(x, 82, z, x, 90, z, WHITE)
            set_block(x, 83, z, PEARL)
        box(x, 91, -15, x, 91, -9, HONEY)
        set_block(x, 94, -12, PENNANTS[face])
        # Flush lamps trace the outer walk below the archive and crystal hall.
        for z in (-23, -19, -13, -7, 0, 6, 13, 19, 25):
            x = side * 27
            if get_block(x, 82, z) == AIR:
                set_block(x, FLOOR, z, SEA)


def northern_gate(chest):
    for x in range(-19, 20):
        crown = 107 - max(0, abs(x) - 7) // 2
        box(x, 82, -26, x, crown, -25, ARCANE)
        box(x, 82, -25, x, 84, -25, DARK)
        for y, trim in ((84, TEAL), (92, HONEY), (98, THAUMIUM), (crown, WHITE)):
            set_block(x, y, -25, trim)
    for y in range(82, 93):
        opening = 5 - max(0, y - 88)
        box(-opening, y, -26, opening, y, -25, AIR)
        for side in (-1, 1):
            set_block(side * (opening + 1), y, -24, HONEY if y >= 89 else WHITE)
    for side in (-1, 1):
        window(side * 13, 85, -25, 0, 1)
        box(side * 8, 82, -24, side * 8, 96, -24, WHITE)
        set_block(side * 8, 85, -24, OCHRE)
        set_block(side * 8, 89, -23, PENNANTS["south"])
        set_block(side * 8, 93, -23, CRYSTALS["south"])
    # A shield with a silver sword reads from the overlook above the southern entrance.
    for y in range(94, 108):
        width = min(7, y - 93, 113 - y)
        for x in range(-width, width + 1):
            if abs(x) == width or y == 107:
                tile = AMBER
            elif x == 0 and 97 <= y <= 105:
                tile = PEARL
            elif y == 100 and abs(x) <= 2:
                tile = OCHRE
            else:
                glass, light = GLAZING["m" if abs(x) == width - 1 else "v"]
                tile = glass
                set_block(x, y, -25, light)
            set_block(x, y, -24, tile)
    box(16, 82, -26, 18, 82, -24, ARCANE)
    set_block(*GATE_CHEST, chest)


def southern_entrance():
    for side in (-1, 1):
        lo, hi = sorted((side * 7, side * 14))
        box(lo, 82, 4, hi, 97, 4, ARCANE)
        box(lo, 84, 5, hi, 84, 5, TEAL)
        window(side * 11, 86, 5, 0, 1)
        box(side * 6, 82, 4, side * 6, 98, 4, WHITE)
        for y in (85, 94):
            set_block(side * 6, y, 4, OCHRE)
        set_block(side * 6, 90, 5, PENNANTS["south"])
    for x in range(-7, 8):
        y = 101 - abs(x) // 2
        box(x, y, 4, x, y + 1, 4, WHITE)
        set_block(x, y, 5, AMBER if x % 3 else OCHRE)
    # The workshop's reward is now displayed on an open plinth beside the approach.
    box(10, 82, 6, 12, 82, 7, ARCANE)
    for x in (10, 12):
        set_block(x, 82, 7, OCHRE)
    set_block(*COIL_CHEST, CHEST)
    FIXTURES[COIL_CHEST] = "magicrpg:chests/meadow_workshop"


def vault_lighting():
    for z in (-21, -5):
        for x in range(-21, 22):
            y = 103 - max(0, abs(x) - 6) // 3
            box(x, y, z, x, y + 1, z, WHITE)
        for x in (-12, 0, 12):
            y = 103 - max(0, abs(x) - 6) // 3
            box(x, y - 2, z, x, y - 1, z, CHAIN)
            box(x - 1, y - 3, z, x + 1, y - 3, z, AMBER)
            set_block(x, y - 4, z, PEARL)
            set_block(x, y - 3, z - 1, PEARL)
            set_block(x, y - 3, z + 1, PEARL)
    for x in range(-16, 17, 8):
        set_block(x, 104, 10, OCHRE)
    for x in range(-8, 9, 4):
        set_block(x, 104, 31, OCHRE)
    for side in (-1, 1):
        for z in (3, 9, 15, 21, 27):
            set_block(side * 20, 104, z, OCHRE)
            set_block(side * 19, 103, z, SEA)
        for z in (-12, -6, 0, 6, 12):
            for x in (38, 44, 47):
                if get_block(side * x, 89, z) == AIR:
                    set_block(side * x, 88, z, OCHRE if side < 0 else SEA)
        for z in (10, 14, 18, 22):
            set_block(side * 6, 59 + z, z, PEARL)
        for z in (-10, -4, 2, 8):
            set_block(side * 9, 65, z, PEARL)
    # The stair lamps sit beside the treads to keep the lanes unobstructed.
    for step in (2, 6, 10, 14, 18, 22):
        set_block(30 - step, 106 - step, 26, OCHRE)
        set_block(-28, 105 - step, -step, OCHRE)
    for step in (2, 6, 10, 14, 18):
        set_block(3, 83 + step, -28 - step, OCHRE)


def read(data, fmt):
    fmt = ">" + fmt
    return unpack(fmt, data.read(calcsize(fmt)))


def read_string(data):
    return data.read(read(data, "H")[0])


def write_string(data, value):
    value = value.encode("ascii")
    data.write(pack(">H", len(value)) + value)


def skip_tag(data, tag):
    """Advance over a standard NBT payload without discarding the original bytes."""
    numbers = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}
    arrays = {7: 1, 11: 4, 12: 8}
    if tag in numbers:
        data.seek(numbers[tag], 1)
    elif tag in arrays:
        length, = read(data, "i")
        data.seek(length * arrays[tag], 1)
    elif tag == 8:
        read_string(data)
    elif tag == 9:
        item, count = read(data, "Bi")
        for _ in range(count):
            skip_tag(data, item)
    elif tag == 10:
        while child := read(data, "B")[0]:
            read_string(data)
            skip_tag(data, child)
    else:
        raise ValueError(f"Unknown NBT tag {tag}")


def load_block_entity(data):
    start = data.tell()
    if read(data, "B") != (10,):
        raise ValueError("Expected an NBT compound for the block entity")
    read_string(data)
    coordinates = {}
    while tag := read(data, "B")[0]:
        name = read_string(data)
        if tag == 3 and name in (b"x", b"y", b"z"):
            coordinates[name], = read(data, "i")
        else:
            skip_tag(data, tag)
    pos = coordinates[b"x"], coordinates[b"y"], coordinates[b"z"]
    return pos, get_block(*pos), data.getbuffer()[start:data.tell()].tobytes()


def load_map():
    data = BytesIO(gzip.decompress(MAP.read_bytes()))
    if data.read(4) != b"GWI2":
        raise ValueError("Expected the exported Lilac Meadows map in GWI2 format")
    palette = [material(read_string(data).decode("ascii")) for _ in range(read(data, "H")[0])]
    for _ in range(read(data, "B")[0]):
        name = read_string(data).decode("ascii")
        LANDMARKS[name] = read(data, "hBh")
    block_entities = {}
    for _ in range(read(data, "H")[0]):
        tx, tz = read(data, "hh")
        for index in range(256):
            count, = read(data, "B")
            if count:
                column = bytearray(HEIGHT)
                for _ in range(count):
                    y, length, state = read(data, "BBH")
                    column[y:y + length] = bytes([palette[state]]) * length
                WORLD[tx * 16 + index % 16, tz * 16 + index // 16] = column
        for _ in range(read(data, "B")[0]):
            x, y, z = read(data, "BBB")
            FIXTURES[tx * 16 + x, y, tz * 16 + z] = read_string(data).decode("ascii")
        block_entities[tx, tz] = [load_block_entity(data) for _ in range(read(data, "H")[0])]
    if data.read():
        raise ValueError("Unexpected data after island map")
    return block_entities


def export_map(block_entities):
    data = BytesIO()
    data.write(b"GWI2" + pack(">H", len(PALETTE)))
    for state in PALETTE:
        write_string(data, state)
    data.write(pack(">B", len(LANDMARKS)))
    for name, pos in sorted(LANDMARKS.items()):
        write_string(data, name)
        data.write(pack(">hBh", *pos))
    markers = defaultdict(list)
    for pos, name in sorted(FIXTURES.items()):
        x, y, z = pos
        state = PALETTE[get_block(*pos)].partition("[")[0]
        if name.startswith("magicrpg:chests/"):
            if state != "minecraft:chest" or get_block(x, y + 1, z) != AIR:
                raise ValueError(f"Invalid chest at {pos}")
        elif state != "minecraft:spawner" and (state != "minecraft:air" or get_block(x, y - 1, z) == AIR):
            raise ValueError(f"Invalid inhabitant marker at {pos}")
        markers[x // 16, z // 16].append((x & 15, y, z & 15, name))
    tiles = sorted(block_entities.keys() | markers.keys())
    data.write(pack(">H", len(tiles)))
    for tx, tz in tiles:
        data.write(pack(">hh", tx, tz))
        for z in range(tz * 16, tz * 16 + 16):
            for x in range(tx * 16, tx * 16 + 16):
                runs = bytearray()
                y = 0
                for state, group in groupby(WORLD.get((x, z), ())):
                    length = sum(1 for _ in group)
                    if state != AIR:
                        runs.extend(pack(">BBH", y, length, state))
                    y += length
                data.write(pack(">B", len(runs) // 4) + runs)
        data.write(pack(">B", len(markers[tx, tz])))
        for x, y, z, name in markers[tx, tz]:
            data.write(pack(">BBB", x, y, z))
            write_string(data, name)
        entities = [nbt for pos, state, nbt in block_entities.get((tx, tz), ()) if get_block(*pos) == state]
        data.write(pack(">H", len(entities)))
        for nbt in entities:
            data.write(nbt)
    temp = MAP.with_suffix(".tmp")
    temp.write_bytes(gzip.compress(data.getvalue(), mtime=0))
    temp.replace(MAP)
    print(f"Updated {MAP.name} ({MAP.stat().st_size:,} bytes)")


if __name__ == "__main__":
    block_entities = load_map()
    gate_chest = get_block(*GATE_CHEST)
    clear_old_masonry()
    arena_floor()
    side_walls()
    northern_gate(gate_chest)
    southern_entrance()
    vault_lighting()
    export_map(block_entities)
