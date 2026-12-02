"""Bake the Iron Wastelands city, which ships as a fixed block layout."""

from math import cos, hypot, sin

import bake_goldenwood as island
from bake_goldenwood import AIR, box, get_block, material, mix, set_block

FLOOR = 104
MERIDIAN_POST = (1, -124)
MERIDIAN_COURT_RADIUS = 25
MERIDIAN_COMBAT_RADIUS = 19
ASH = material("magicrpg:ashen_soil")
RUST = material("magicrpg:rusted_iron")
PLATES = material("magicrpg:metal_plates")
SCRAP = material("magicrpg:iron_rubble")
BASALT = material("smooth_basalt")
ROCK = material("deepslate")
MASONRY = material("deepslate_bricks")
CRACKED = material("cracked_deepslate_bricks")
PAVING = material("polished_deepslate")
GRATE = material("waxed_weathered_copper_grate")
COPPER = material("waxed_exposed_cut_copper")
GIRDERS = material("iron_bars[north=true,south=true]")
RAIL = material("iron_bars[east=true,west=true]")
CHAINS = material("iron_chain[axis=y]")
GLASS = material("gray_stained_glass")
LIGHT = material("ochre_froglight")
MOONLIGHT = material("sea_lantern")
LAMP = material("lantern")
HANGING = material("lantern[hanging=true]")
IRON = material("iron_block")
COAL = material("coal_block")
SLAB = material("polished_deepslate_slab")
WOOD = material("dark_oak_planks")
TABLE = material("dark_oak_slab[type=top]")
WALL_SHELF = material("dark_oak_slab")
BOOKS = material("bookshelf")
WORKBENCH = material("crafting_table")
BIN = material("composter")
CAULDRON = material("cauldron")
COT = material("gray_wool")
PILLOW = material("light_gray_carpet")
AWNING = material("brown_wool")
POT = material("flower_pot")
MACHINE = material("polished_blackstone_bricks")
TILE = material("polished_andesite")
BEAM = material("stripped_dark_oak_log[axis=x]")
VENT = material("polished_basalt[axis=x]")
TRACK = material("iron_chain[axis=z]")
CHAIR = {direction: material(f"dark_oak_stairs[facing={direction}]") for direction in ("north", "south")}
STAIRS = {direction: material(f"polished_deepslate_stairs[facing={direction}]")
          for direction in ("north", "south")}
SURFACE = {}


def fissure(z):
    return 35 + round(3 * sin(z / 17))


def terrain():
    for x in range(-78, 79):
        for z in range(-73, 73):
            edge = hypot((x + 3 * sin(z / 16)) / 73, z / 68)
            rim = 1 + .07 * sin(x / 8) + .035 * cos((x - z) / 5)
            if edge >= rim:
                continue
            seam = abs(x - fissure(z))
            if seam <= 2:
                continue
            flat = -56 <= x <= 61 and -51 <= z <= 59
            top = FLOOR if flat else FLOOR + round(2 * sin(x / 7) * cos(z / 8) - 6 * max(0, edge - .78))
            depth = max(3, round(50 * (1 - (edge / rim) ** 2)) + mix(x // 3, z // 3, 1) % 5)
            if seam < 8:
                depth = min(depth, (seam - 2) * 6)
            bottom = top - depth
            if depth >= 5:
                box(x, bottom, z, x, top - 5, z, ROCK)
            box(x, max(bottom, top - 4), z, x, top - 1, z, BASALT)
            set_block(x, top, z, SCRAP if mix(x, z, 2) % 10 < 2 else ASH)
            SURFACE[x, z] = top


def street(x1, z1, x2, z2, axis, floor=FLOOR):
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if (x, z) not in SURFACE:
                continue
            cross = x if axis == "z" else z
            low, high = (x1, x2) if axis == "z" else (z1, z2)
            wear = mix(x, z, 3) % 12
            block = SCRAP if wear == 0 else CRACKED if wear < 3 else PAVING
            if cross in (low, high):
                block = PLATES if wear else RUST
            set_block(x, floor, z, block)


def iron_bridge(x1, x2, z, width, y=FLOOR):
    box(x1, y - 1, z, x2, y, z + width - 1, PLATES)
    for rail_z in (z, z + width - 1):
        box(x1, y + 1, rail_z, x2, y + 1, rail_z, RAIL)
        for x in range(x1, x2 + 1, 4):
            box(x, y - 3, rail_z, x, y + 2, rail_z, RUST)
            set_block(x, y + 3, rail_z, LAMP)
        for x in range(x1 + 1, x2):
            drop = min(x - x1, x2 - x, 6)
            set_block(x, y - 2 - drop, rail_z, RUST)
    for x in range(x1 + 2, x2, 4):
        box(x, y, z + 1, x, y, z + width - 2, GRATE)


def gate_and_roads():
    street(-6, -53, 8, 61, "z")
    street(-52, 12, 29, 22, "x")
    street(-53, -29, 33, -21, "x")
    street(-53, -34, -47, 35, "z")
    street(44, -37, 49, 25, "z")
    street(38, -29, 61, -21, "x")
    street(39, 12, 59, 22, "x")
    iron_bridge(27, 45, 12, 11)
    iron_bridge(27, 45, -29, 9)

    box(-5, FLOOR - 1, 52, 6, FLOOR, 60, PLATES)
    box(-1, FLOOR, 56, 2, FLOOR, 56, IRON)
    box(-1, FLOOR + 1, 56, -1, FLOOR + 3, 56, IRON)
    box(2, FLOOR + 1, 56, 2, FLOOR + 3, 56, IRON)
    box(-1, FLOOR + 4, 56, 2, FLOOR + 4, 56, IRON)
    for x in (-5, 6):
        box(x, FLOOR + 1, 53, x, FLOOR + 3, 53, RUST)
        set_block(x, FLOOR + 4, 53, LAMP)
    for x, first_z in ((-7, 47), (9, 39)):
        for z in (first_z, 27, 8, -18, -37):
            box(x, FLOOR + 1, z, x, FLOOR + 3, z, RUST)
            set_block(x, FLOOR + 4, z, LAMP)


def furnished_floor(x1, z1, x2, z2, y, use):
    # Leave the stairwell and the landing clear of doors and furniture.
    partition = x1 + 7
    span = (z1 + z2) // 2
    for z in range(z1 + 1, z2):
        if abs(z - span) > 1 and z not in (z1 + 2, z2 - 2):
            box(partition, y + 1, z, partition, y + 3, z, MASONRY if (z + y) % 6 else CRACKED)
    for z in (z1 + 2, span, z2 - 2):
        box(partition - 1, y, z, partition + 1, y, z, TILE)

    x = x2 - 2
    back = z1 + 2
    front = z2 - 2
    if use == "housing":
        for bed_x in (x, x - 3):
            box(bed_x, y + 1, back, bed_x, y + 1, back + 2, COT)
            set_block(bed_x, y + 2, back, PILLOW)
        set_block(x - 1, y + 1, back, WALL_SHELF)
        set_block(x - 1, y + 2, back, LAMP)
        box(x - 3, y + 1, front, x, y + 1, front, WOOD)
        set_block(x, y + 1, front - 1, CAULDRON)
        set_block(x - 2, y + 2, front, POT)
        set_block(x - 1, y + 1, front - 2, CHAIR["north"])
    elif use in ("offices", "archive"):
        box(x + 1, y + 1, back, x + 1, y + 2, back + 3, BOOKS)
        if use == "archive":
            box(x - 2, y + 1, back - 1, x, y + 2, back - 1, BOOKS)
        set_block(x, y + 1, front, WOOD)
        set_block(x - 2, y + 1, front, WOOD)
        set_block(x - 1, y + 1, front, TABLE)
        set_block(x - 1, y + 1, front - 1, CHAIR["north"])
        set_block(x - 2, y + 2, front, LAMP)
    else:
        for z in (back, front):
            box(x - 2, y + 1, z, x, y + 1, z, WOOD)
            set_block(x, y + 2, z, BIN)
            set_block(x - 1, y + 2, z, RUST)
        set_block(x + 1, y + 1, front - 2, WORKBENCH)
        set_block(x + 1, y + 2, front - 2, LAMP)


def ruined_tower(x1, z1, x2, z2, floors, breach_x, breach_z, use):
    wall = MASONRY
    roof = FLOOR + 6 * floors
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            border = x in (x1, x2) or z in (z1, z2)
            spine = x in (x1, x2) and z in (z1, z2)
            damage = max(0, 12 - 2 * (abs(x - breach_x) + abs(z - breach_z)))
            height = roof - damage - mix(x, z, 4) % (3 if spine else 5)
            box(x, FLOOR - 1, z, x, FLOOR, z, MASONRY)
            for y in range(FLOOR + 1, height + 1):
                story = (y - FLOOR) % 6
                stripe = (x - x1 if z in (z1, z2) else z - z1) % 4
                door = z == z2 and abs(x - (x1 + x2) // 2) <= 2 and y < FLOOR + 5
                if door:
                    continue
                if story == 0:
                    set_block(x, y, z, PLATES if border else PAVING)
                elif spine:
                    set_block(x, y, z, RUST)
                elif border and (stripe == 0 or story in (1, 5)):
                    set_block(x, y, z, CRACKED if mix(x + y, z, 5) % 4 == 0 else wall)
                elif border and mix(x, z + y, 6) % 4 == 0:
                    set_block(x, y, z, GLASS)

    for story in range(floors - 1):
        y = FLOOR + story * 6
        if get_block(x2 - 3, y, z2 - 2) != AIR:
            furnished_floor(x1, z1, x2, z2, y, use)
        for x in range(x1 + 2, x2, 4):
            for z in (z1, z2):
                if get_block(x, y + 5, z) != AIR:
                    set_block(x, y + 2, z, SLAB)
                    set_block(x, y + 5, z, PLATES)

    center = (x1 + x2) // 2
    for x in (center - 3, center + 3):
        box(x, FLOOR + 1, z2 + 1, x, FLOOR + 4, z2 + 1, RUST)
        set_block(x, FLOOR + 1, z2 + 2, SLAB)
    box(center - 3, FLOOR + 4, z2 + 1, center + 3, FLOOR + 4, z2 + 1, BEAM)
    set_block(center, FLOOR + 3, z2 + 1, HANGING)

    # The intact stairwell doubles as a lookout above the western streets.
    for story in range(floors - 1):
        for step in range(6):
            z = z1 + 2 + (step if story % 2 == 0 else 5 - step)
            x = x1 + 2 + story % 2 * 2
            y = FLOOR + story * 6 + step + 1
            direction = "south" if story % 2 == 0 else "north"
            box(x, y, z, x + 1, y, z, STAIRS[direction])
            box(x, y + 1, z, x + 1, y + 3, z, AIR)
        set_block(x1 + 5, FLOOR + story * 6 + 1, z1 + 3, LAMP)


def factory(x1, z1, x2, z2, back):
    box(x1, FLOOR, z1, x2, FLOOR, z2, PLATES)
    for x in range(x1, x2 + 1, 4):
        for z in (z1, z2):
            box(x, FLOOR + 1, z, x, FLOOR + 9, z, RUST)
        box(x, FLOOR + 9, z1, x, FLOOR + 9, z2, RUST)
        if mix(x, z1, 7) % 3 != 0:
            box(x, FLOOR + 10, z1, min(x + 2, x2), FLOOR + 10, z2, PLATES)
        set_block(x, FLOOR + 8, (z1 + z2) // 2, HANGING)
    for z in range(z1 + 1, z2):
        for x in (x1, x2):
            box(x, FLOOR + 1, z, x, FLOOR + 3 + mix(x, z, 8) % 3, z, CRACKED)
            if z % 3 != 0:
                set_block(x, FLOOR + 5, z, GIRDERS)
    for x in range(x1 + 4, x2 - 2, 8):
        box(x, FLOOR + 1, back - 3, x + 3, FLOOR + 4, back, RUST)
        box(x, FLOOR + 2, back, x + 3, FLOOR + 3, back, GRATE)
        set_block(x + 1, FLOOR + 2, back + 1, LIGHT)
        box(x + 1, FLOOR + 5, back - 2, x + 2, FLOOR + 14 + mix(x, back, 9) % 6, back - 1, BASALT)
    box(x1 + 2, FLOOR + 1, z1 + 3, x2 - 2, FLOOR + 1, z1 + 5, COAL)
    for x in range(x1 + 2, x2 - 1, 3):
        box(x, FLOOR + 1, z1 + 3, x, FLOOR + 1, z1 + 5, GRATE)

    # Keep a service lane through the center between the benches and the smelters.
    for x in range(x1 + 2, x2 - 1, 4):
        box(x, FLOOR + 1, z2 - 2, x + 1, FLOOR + 1, z2 - 2, WOOD)
        set_block(x, FLOOR + 1, z2 - 3, CHAIR["south"])
        set_block(x + 1, FLOOR + 2, z2 - 2, BIN if (x - x1) % 3 else LAMP)
    set_block(x1 + 2, FLOOR + 1, z2 - 5, WORKBENCH)
    set_block(x2 - 2, FLOOR + 1, z2 - 5, CAULDRON)
    for x in (x1 + 1, x2 - 1):
        box(x, FLOOR + 6, z1 + 1, x, FLOOR + 6, z2 - 1, PLATES)
        for z in range(z1 + 3, z2 - 1, 4):
            set_block(x, FLOOR + 7, z, GIRDERS)
    pipe_z = z1 + 2
    box(x1 + 2, FLOOR + 7, pipe_z, x2 - 2, FLOOR + 7, pipe_z, VENT)
    for x in (x1 + 2, x2 - 2):
        box(x, FLOOR + 2, pipe_z, x, FLOOR + 7, pipe_z, MACHINE)
        set_block(x, FLOOR + 3, pipe_z - 1, COPPER)


def market_stall(x, z, torn=False):
    box(x, FLOOR, z, x + 5, FLOOR, z + 3, TILE)
    for post_x in (x, x + 5):
        for post_z in (z, z + 3):
            box(post_x, FLOOR + 1, post_z, post_x, FLOOR + 4, post_z, WOOD)
    box(x, FLOOR + 4, z, x + 5, FLOOR + 4, z + 3, AWNING)
    if torn:
        box(x + 3, FLOOR + 4, z, x + 4, FLOOR + 4, z + 1, AIR)
    box(x + 1, FLOOR + 1, z + 3, x + 4, FLOOR + 1, z + 3, TABLE)
    set_block(x + 1, FLOOR + 2, z + 3, POT)
    set_block(x + 3, FLOOR + 1, z + 1, BIN)
    set_block(x + 4, FLOOR + 1, z + 1, WOOD)


def street_details():
    for x in (-8, 10):
        for z in range(-50, 45):
            if (x, z) not in SURFACE or 11 <= z <= 23 or -30 <= z <= -20:
                continue
            if get_block(x, FLOOR + 1, z) == AIR and (x, z) not in CLEAR_GROUND:
                set_block(x, FLOOR, z, TILE if z % 8 else CRACKED)
                if z % 13 < 8:
                    set_block(x, FLOOR + 1, z, SLAB)
    # A broken service track runs beside the smelters on the east side of the avenue.
    for z in range(-19, 10):
        for x in (14, 16):
            if get_block(x, FLOOR + 1, z) == AIR and (x, z) not in CLEAR_GROUND:
                set_block(x, FLOOR + 1, z, TRACK)
        if z % 4 == 0:
            for x in (14, 15, 16):
                set_block(x, FLOOR, z, BEAM)
    market_stall(-20, 23, torn=True)
    market_stall(-14, 23)
    for x, z in ((-10, 28), (-9, -44), (24, 24), (42, 24)):
        if (x, z) in SURFACE and get_block(x, FLOOR + 1, z) == AIR:
            set_block(x, FLOOR + 1, z, SLAB)
            set_block(x + 1, FLOOR + 1, z, SLAB)
            set_block(x + 1, FLOOR + 2, z, POT)


def city():
    ruined_tower(-45, -17, -28, 9, 5, -28, 5, "offices")
    ruined_tower(-24, -16, -11, 5, 4, -11, -8, "housing")
    ruined_tower(-44, 25, -25, 42, 3, -25, 28, "housing")
    ruined_tower(-34, -44, -17, -32, 4, -21, -32, "archive")
    ruined_tower(11, -50, 25, -36, 3, 11, -41, "depot")
    factory(13, -18, 29, 8, -10)
    factory(47, -18, 63, 8, -8)
    factory(44, 26, 56, 36, 32)
    box(18, FLOOR + 14, -12, 19, FLOOR + 23, -11, BASALT)
    box(17, FLOOR + 23, -13, 20, FLOOR + 24, -10, RUST)
    box(18, FLOOR + 23, -12, 19, FLOOR + 24, -11, AIR)
    for x, z in ((20, -15), (22, -6), (55, -4)):
        box(x - 1, FLOOR, z, x + 1, FLOOR, z, COPPER)
        box(x, FLOOR, z - 1, x, FLOOR, z + 1, COPPER)
        set_block(x, FLOOR, z, GRATE)

    # Gantry above the avenue with clearance for colossi.
    for x in (-10, 11):
        box(x - 1, FLOOR + 1, -2, x + 1, FLOOR + 13, 0, RUST)
    box(-10, FLOOR + 11, -1, 11, FLOOR + 11, 0, PLATES)
    box(-10, FLOOR + 13, 0, 11, FLOOR + 13, 0, RUST)
    for x in range(-10, 12, 3):
        box(x, FLOOR + 12, 0, x, FLOOR + 13, 0, GRATE)
    for x in (-5, 2, 7):
        set_block(x, FLOOR + 10, -1, CHAINS)
        set_block(x, FLOOR + 9, -1, HANGING)
    meridian_marker(1, FLOOR + 14, 1)


def wrecks():
    # Turn the fallen head toward the portal and leave room for both paths around it.
    box(-18, 103, 31, -9, 107, 38, RUST)
    box(-17, 104, 39, -10, 108, 39, RUST)
    box(-17, 108, 31, -10, 109, 38, PLATES)
    box(-16, 110, 32, -11, 110, 37, PLATES)
    box(-17, 107, 39, -10, 108, 39, COAL)
    box(-17, 108, 39, -14, 108, 39, PLATES)
    box(-13, 109, 39, -10, 109, 39, PLATES)
    set_block(-15, 107, 39, COPPER)
    set_block(-11, 108, 39, COPPER)
    box(-14, 105, 29, -12, 107, 31, GRATE)
    box(-21, 104, 28, -14, 106, 30, PLATES)
    for x in (-21, -19, -17):
        box(x, 104, 27, x, 105, 29, RUST)

    # The remains of a second construct are visible above the far boulevard.
    box(-15, 104, -47, -11, 113, -43, RUST)
    box(-10, 104, -51, -6, 108, -47, PLATES)
    box(-15, 112, -48, -7, 115, -42, RUST)
    box(-16, 114, -46, -15, 117, -43, PLATES)
    box(-13, 115, -46, -9, 116, -43, GRATE)
    for z in (-45, -43, -41):
        box(-13, 104, z, -7, 104, z, SCRAP)

    for (x, z), y in SURFACE.items():
        if (-9 <= x <= 11 or 11 <= z <= 23 or -30 <= z <= -20
                or (x, z) in CLEAR_GROUND or get_block(x, y, z) not in (ASH, SCRAP)
                or get_block(x, y + 1, z) != AIR):
            continue
        sample = mix(x, z, 10) % 130
        if sample < 8:
            set_block(x, y + 1, z, SCRAP if sample < 4 else SLAB if sample < 7 else RUST)


def western_approach():
    # The window past the head and the sheltered lane behind it branch off the avenue.
    for x1, z1, x2, z2, axis in (
            (-12, 44, -7, 46, "x"), (-24, 48, -6, 50, "x"),
            (-24, 20, -22, 48, "z"), (-38, 16, -22, 21, "x")):
        street(x1, z1, x2, z2, axis)
        box(x1, FLOOR + 1, z1, x2, FLOOR + 2, z2, AIR)
    box(-13, FLOOR + 1, 42, -12, FLOOR + 2, 43, RUST)
    box(-12, FLOOR + 1, 44, -10, FLOOR + 1, 44, SLAB)
    for x in range(-23, -6, 4):
        set_block(x, FLOOR, 49, COPPER)
    for z in range(19, 49, 4):
        set_block(-23, FLOOR, z, COPPER)
    for x in range(-37, -23, 3):
        set_block(x, FLOOR, 19, COPPER)
    for x, z in ((-25, 48), (-21, 27), (-39, 17)):
        set_block(x, FLOOR + 1, z, RUST)
        set_block(x, FLOOR + 2, z, LAMP)


def gallery_stairs(x, start_z, facing):
    direction = -1 if facing == "north" else 1
    for step in range(6):
        y = FLOOR + step + 1
        z = start_z + direction * step
        box(x, FLOOR, z, x + 1, y - 1, z, MASONRY)
        box(x, y, z, x + 1, y, z, STAIRS[facing])
        for side in (x - 1, x + 2):
            box(side, FLOOR, z, side, y, z, RUST)
            set_block(side, y + 1, z, GIRDERS)


def western_gallery():
    y = FLOOR + 6
    gallery_stairs(-38, 15, "north")
    box(-38, y, -19, -37, y, 9, PLATES)
    box(-38, y + 1, -19, -37, y + 3, 9, AIR)

    # The balcony faces the foundry yard past the corner of the next building.
    box(-38, y, 6, -23, y, 9, PLATES)
    box(-38, y + 1, 6, -24, y + 3, 9, AIR)
    box(-27, y - 1, 6, -23, y - 1, 9, RUST)
    for z in (6, 9):
        for step in range(4):
            set_block(-28 + step, y - 4 + step, z, RUST)
    box(-27, y + 1, 6, -23, y + 1, 6, RAIL)
    box(-23, y + 1, 7, -23, y + 1, 8, GIRDERS)
    box(-36, y + 1, 9, -23, y + 1, 9, RAIL)
    set_block(-24, y, 8, LIGHT)
    for z in (-16, -8, 0, 8):
        set_block(-38, y, z, COPPER)
    for z in (-14, -2, 5):
        set_block(-39, y + 1, z, RUST)
        set_block(-39, y + 2, z, LAMP)

    # Cross the north street into the archive, then descend behind the wreck.
    box(-39, y, -20, -22, y, -18, PLATES)
    box(-39, y + 1, -20, -27, y + 1, -20, RAIL)
    box(-36, y + 1, -18, -22, y + 1, -18, RAIL)
    box(-39, y + 1, -19, -39, y + 1, -18, GIRDERS)
    box(-22, y + 1, -20, -22, y + 1, -19, GIRDERS)
    box(-26, y, -32, -22, y, -21, PLATES)
    for x in (-26, -22):
        box(x, y - 1, -31, x, y - 1, -19, RUST)
        box(x, y + 1, -31, x, y + 1, -21, GIRDERS)
        for z in (-30, -20):
            box(x, FLOOR, z, x, y - 1, z, RUST)
            set_block(x, y + 1, z, RUST)
            set_block(x, y + 2, z, LAMP)

    box(-25, y, -45, -23, y, -32, PLATES)
    box(-25, y + 1, -45, -23, y + 3, -32, AIR)
    box(-22, y, -40, -19, y, -37, TILE)
    box(-22, y + 1, -40, -19, y + 2, -37, AIR)
    island.fixture(-20, y + 1, -38, "barrel[facing=west]", "chests/wasteland_archive")
    set_block(-20, y + 2, -38, LAMP)
    set_block(-23, y + 1, -45, GIRDERS)
    gallery_stairs(-25, -51, "south")
    box(-26, FLOOR - 1, -54, -6, FLOOR - 1, -52, MASONRY)
    street(-26, -54, -6, -52, "x")
    box(-26, FLOOR + 1, -54, -6, FLOOR + 2, -52, AIR)
    for x in range(-24, -6, 4):
        set_block(x, FLOOR, -53, COPPER)


def meridian_symbols(x, y, z):
    box(x - 4, y - 1, z, x - 2, y + 1, z, LIGHT)
    for dx, dy in ((0, 2), (0, -2), (-2, 0), (2, 0)):
        set_block(x - 3 + dx, y + dy, z, LIGHT)
    for dx, dy in ((0, 2), (1, 2), (-1, 1), (0, 1), (-1, 0), (-1, -1), (0, -1), (0, -2), (1, -2)):
        set_block(x + 3 + dx, y + dy, z, MOONLIGHT)


def meridian_marker(x, y, z):
    box(x - 6, y - 3, z - 1, x + 6, y + 3, z - 1, RUST)
    box(x - 5, y - 2, z, x + 5, y + 2, z, MACHINE)
    meridian_symbols(x, y, z)


def meridian_island():
    cx, cz = MERIDIAN_POST
    for x in range(cx - 31, cx + 32):
        for z in range(cz - 31, cz + 32):
            dx, dz = x - cx, z - cz
            radius = hypot(dx, dz)
            rim = 28 + 1.6 * sin(dx / 4) + 1.25 * cos((dx + dz) / 6)
            if radius > rim:
                continue

            top = FLOOR if radius <= MERIDIAN_COURT_RADIUS else FLOOR - 1 - int(radius - MERIDIAN_COURT_RADIUS)
            depth = max(3, round(34 * (1 - (radius / rim) ** 2)) + mix(x // 3, z // 3, 20) % 5)
            box(x, top - depth, z, x, top - 2, z, ROCK)
            set_block(x, top - 1, z, BASALT)
            if radius > MERIDIAN_COURT_RADIUS:
                set_block(x, top, z, ASH if mix(x, z, 21) % 4 else SCRAP)
                continue

            if radius <= 2.8:
                stone = GRATE if 0 < radius and abs(dx) == abs(dz) else PLATES
            elif abs(radius - MERIDIAN_COMBAT_RADIUS) < .5 or dx == 0 or dz == 0:
                stone = COPPER
            elif radius >= MERIDIAN_COURT_RADIUS - 1:
                stone = PLATES
            elif abs(dx) == abs(dz):
                stone = TILE
            else:
                stone = PAVING if x < cx else MACHINE
            set_block(x, FLOOR - 1, z, MASONRY)
            set_block(x, FLOOR, z, stone)

    for dx, dz in ((-19, 0), (19, 0), (0, -19), (0, 19), (-13, -13), (13, -13), (-13, 13), (13, 13)):
        set_block(cx + dx, FLOOR, cz + dz, LIGHT)
    for dx, dz in ((-24, -7), (24, -7), (-24, 7), (24, 7)):
        x, z = cx + dx, cz + dz
        box(x, FLOOR - 2, z, x, FLOOR + 4, z, MASONRY)
        set_block(x, FLOOR + 5, z, COPPER)
        set_block(x, FLOOR + 6, z, LAMP)


def meridian_station():
    cx, cz = MERIDIAN_POST
    z = cz - 23
    y = FLOOR + 22
    # The clock's piers sit beyond the Keeper's charge radius.
    for x in (cx - 6, cx + 6):
        box(x - 1, FLOOR, z - 1, x + 1, FLOOR + 18, z, MASONRY)
        box(x, FLOOR + 2, z, x, FLOOR + 17, z, RUST)
        for band in (FLOOR + 3, FLOOR + 9, FLOOR + 15):
            box(x - 1, band, z, x + 1, band, z, COPPER)

    for dx in range(-8, 9):
        for dy in range(-8, 9):
            radius = hypot(dx, dy)
            if radius <= 8:
                set_block(cx + dx, y + dy, z - 1, RUST)
                set_block(cx + dx, y + dy, z, COPPER if radius >= 7 else MACHINE)
    meridian_symbols(cx, y, z)
    box(cx, y - 1, z, cx, y + 5, z, COPPER)
    for dx, dy in ((-6, 0), (6, 0), (0, -6), (0, 6)):
        set_block(cx + dx, y + dy, z, TILE)


def meridian_bridge():
    cx, cz = MERIDIAN_POST
    north = cz + MERIDIAN_COURT_RADIUS
    south = -53
    box(cx - 3, FLOOR - 1, north, cx + 3, FLOOR, south, PLATES)
    box(cx - 2, FLOOR + 1, north, cx + 2, FLOOR + 2, south, AIR)
    box(cx, FLOOR, north, cx, FLOOR, south, COPPER)

    for x in (cx - 3, cx + 3):
        box(x, FLOOR + 1, north, x, FLOOR + 1, south - 2, GIRDERS)
        for z in range(north + 1, south - 1, 6):
            box(x, FLOOR - 3, z, x, FLOOR + 2, z, RUST)
            set_block(x, FLOOR + 3, z, LAMP)
        for z in range(north, south):
            drop = 2 + min((z - north) % 12, (north - z) % 12)
            set_block(x, FLOOR - drop, z, RUST)

    for z in range(north + 3, south, 4):
        set_block(cx - 2, FLOOR, z, GRATE)
        set_block(cx + 2, FLOOR, z, GRATE)
    for z in (north + 3, south - 8):
        for x in (cx - 3, cx + 3):
            box(x, FLOOR - 5, z, x, FLOOR + 5, z, RUST)
        box(cx - 3, FLOOR + 6, z, cx + 3, FLOOR + 6, z, PLATES)
        set_block(cx, FLOOR + 5, z, HANGING)
    for x in (cx - 3, cx + 3):
        box(x, FLOOR + 6, south - 8, x, FLOOR + 10, south - 8, RUST)
    meridian_marker(cx, FLOOR + 12, south - 7)


def inhabitants():
    for name, points in MOBS.items():
        width, height = DIMENSIONS[name]
        for x, z in points:
            y = FLOOR + 1
            if get_block(x, y - 1, z) == AIR or any(
                get_block(xx, yy, zz) != AIR
                for xx in range(x - width, x + width + 1)
                for zz in range(z - width, z + width + 1)
                for yy in range(y, y + height)
            ):
                raise ValueError(f"Blocked {name} at {(x, y, z)}")
            island.FIXTURES[x, y, z] = "magicrpg:" + name


MOBS = {
    "iron_colossus": [(-2, 5), (3, -24)],
    "flesh_titan": [(5, 8), (7, -13)],
    "hollowed": [(11, 16), (14, 17), (10, -26), (15, -26), (52, 19)],
    "zombie_thaumaturge": [(16, 16), (-40, 2)],
    "large_iron_golem": [(20, 16), (4, -14), (54, -22)],
}
DIMENSIONS = {"iron_colossus": (2, 8), "flesh_titan": (1, 5),
              "hollowed": (0, 2), "zombie_thaumaturge": (0, 2), "large_iron_golem": (1, 5)}
CLEAR_GROUND = {
    (x + dx, z + dz)
    for name, points in MOBS.items()
    for x, z in points
    for dx in range(-DIMENSIONS[name][0], DIMENSIONS[name][0] + 1)
    for dz in range(-DIMENSIONS[name][0], DIMENSIONS[name][0] + 1)
}


if __name__ == "__main__":
    island.OUTPUT = island.OUTPUT.with_name("iron_wastelands.bin.gz")
    terrain()
    gate_and_roads()
    city()
    street_details()
    wrecks()
    western_approach()
    western_gallery()
    meridian_island()
    meridian_bridge()
    meridian_station()
    inhabitants()
    island.export(allow_inhabitants=True)
