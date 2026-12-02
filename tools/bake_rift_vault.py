"""Export the fixed basalt island, return arch and Rift Weaver arena."""

from math import hypot, sqrt

import bake_goldenwood as island
from bake_goldenwood import AIR, box, get_block, material, mix, set_block


CX, CZ = 8, -24
FLOOR = 111
GALLERY = 109
ARCH_Z = 32
BASALT = material("basalt[axis=y]")
POLISHED_BASALT = material("polished_basalt[axis=y]")
TUFF = material("tuff")
DEEPSLATE = material("polished_deepslate")
TILE = material("deepslate_tiles")
BRICK = material("polished_blackstone_bricks")
CRACKED = material("cracked_polished_blackstone_bricks")
CARVED = material("chiseled_polished_blackstone")
SHAFT = material("reinforced_deepslate")
CALCITE = material("calcite")
COPPER = material("waxed_oxidized_copper")
SEAM = material("waxed_oxidized_cut_copper")
BRONZE = material("waxed_exposed_cut_copper")
GRATE = material("waxed_oxidized_copper_grate")
AMBER_LAMP = material("waxed_exposed_copper_bulb[lit=true]")
GLASS = material("light_blue_stained_glass")
CYAN_GLASS = material("cyan_stained_glass")
LIGHT = material("sea_lantern")
LANTERN = material("soul_lantern[hanging=true]")
CHAIN = material("iron_chain[axis=y]")
CHAIN_Z = material("iron_chain[axis=z]")
STAIR = material("polished_blackstone_brick_stairs[facing=south]")

# Undersides of the stepped ribs, measured outwards from the middle.
NAVE_PROFILE = (130, 130, 130, 129, 129, 128, 127, 126, 125, 124, 122, 120)
ENTRY_PROFILE = (123, 123, 122, 121, 119, 117, 115)
FLOOR_PATTERN = (
    ".o.....o.",
    ".oc...co.",
    "..o...o..",
    "...oco...",
    "...coc...",
    "...oco...",
    "..o...o..",
    ".oc...co.",
    ".o.....o.",
)
FLOOR_MATERIALS = {".": BRICK, "o": SEAM, "c": CARVED}


def terrain():
    for x in range(-37, 51):
        for z in range(-57, 44):
            # Four overlapping shoulders give the island a broad head and a narrow causeway.
            mass = max(
                1 - hypot((x - 8) / 34, (z + 18) / 38),
                .89 - hypot((x + 13) / 27, (z - 5) / 32),
                .81 - hypot((x - 20) / 25, (z + 7) / 28),
                .72 - hypot((x - 8) / 23, (z - 28) / 21),
            )
            if mass < .035:
                continue
            sample = mix(x // 2, z // 2, 79)
            ridge = max(0, 10 - abs(x + 17) - abs(z + 29) // 2)
            top = 105 + int(mass * 12) + ridge + sample % 3
            foot = top - 5 - int(sqrt(mass) * 42) - sample % 4
            box(x, foot, z, x, top - 5, z, BASALT if sample % 3 else TUFF)
            box(x, top - 4, z, x, top - 1, z, DEEPSLATE)
            set_block(x, top, z, POLISHED_BASALT if sample % 4 else TUFF)
            if sample % 31 == 0:
                box(x, foot + 7, z, x, foot + 9, z, CALCITE)
    # The vault projects from a narrow basalt spur. Its side windows overlook open sky.
    for z in range(-57, -18):
        width = 12 + max(0, z + 20) // 2
        box(-37, 0, z, CX - width, 143, z, AIR)
        box(CX + width, 0, z, 50, 143, z, AIR)
    for z in range(9, 21):
        edge = -24 - abs(z - 15) // 3
        box(-37, 0, z, edge, 143, z, AIR)


def pavement(x1, z1, x2, z2):
    box(x1, FLOOR - 2, z1, x2, FLOOR, z2, BRICK)
    box(x1, FLOOR + 1, z1, x2, 126, z2, AIR)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if mix(x, z, 51) % 11 == 0:
                set_block(x, FLOOR, z, CRACKED)


def column(x, z, height):
    set_block(x, FLOOR + 1, z, CARVED)
    box(x, FLOOR + 2, z, x, FLOOR + height, z, POLISHED_BASALT)
    set_block(x, FLOOR + height + 1, z, SEAM)
    set_block(x, FLOOR + height + 2, z, LIGHT)


def approach():
    pavement(2, 27, 14, 35)
    pavement(5, -18, 12, 30)
    pavement(-20, 12, 13, 17)
    pavement(-23, 9, -15, 19)
    pavement(12, 6, 24, 10)
    pavement(21, -7, 24, 10)
    pavement(12, -10, 24, -6)
    pavement(12, -13, 19, -4)
    for z in range(-18, 33):
        set_block(8, FLOOR, z, BRONZE if z % 7 == 0 else DEEPSLATE)
        if z % 8 == 1:
            for x in (5, 12):
                set_block(x, FLOOR, z, LIGHT)
    for x, z, height in [(3, 31, 4), (13, 31, 4), (5, 10, 8), (12, 10, 8),
                         (-20, 10, 5), (-22, 18, 3), (-15, 17, 4), (16, -10, 4)]:
        column(x, z, height)
    # The broken transverse arch frames the vault on the main approach.
    box(5, 120, 10, 12, 122, 10, BRICK)
    box(7, 121, 10, 8, 122, 10, AIR)
    box(6, 119, 10, 6, 120, 10, CARVED)
    box(11, 119, 10, 11, 120, 10, CARVED)
    # Broken cloister walls separate the lookout and the outer walk from the main path.
    box(-23, 112, 10, -23, 114, 18, BRICK)
    box(-23, 113, 13, -23, 114, 16, AIR)
    box(-23, 115, 12, -23, 115, 17, CARVED)
    column(23, 7, 3)
    column(23, -6, 5)
    for z in range(-5, 6):
        if z % 3 != 0:
            set_block(24, FLOOR + 1, z, BRICK)
    for x in (-23, -22, -20, -19, -17, -16):
        set_block(x, FLOOR + 1, 19, BRICK)
    for x in range(7, 11):
        for y in range(FLOOR, FLOOR + 5):
            set_block(x, y, ARCH_Z, COPPER if x in (7, 10) or y in (FLOOR, FLOOR + 4) else AIR)


def vault_block(x, y, z, block):
    set_block(CX + x, y, CZ + z, block)


def vault_box(x1, y1, z1, x2, y2, z2, block):
    box(CX + x1, y1, CZ + z1, CX + x2, y2, CZ + z2, block)


def shaft():
    vault_box(-12, FLOOR + 1, -13, 12, 143, 12, AIR)
    vault_box(-11, 104, -9, 11, FLOOR, 9, BRICK)
    vault_box(-9, 104, -11, 9, FLOOR, 11, BRICK)
    vault_box(-10, 104, -10, 10, FLOOR, 12, BRICK)
    vault_box(-9, 88, -10, 9, 103, 10, DEEPSLATE)
    vault_box(-10, 94, -8, 10, 103, 8, DEEPSLATE)
    vault_box(-8, 76, -7, 8, 87, 7, BASALT)
    vault_box(-7, 76, -8, 7, 87, 8, BASALT)
    vault_box(-4, 0, -4, 4, FLOOR - 1, 4, AIR)

    # Glass and lighting are set into the walls so the drop has no ledges.
    for side in (-5, 5):
        vault_box(side, 76, -5, side, FLOOR, 5, SHAFT)
        vault_box(-5, 76, side, 5, FLOOR, side, SHAFT)
        vault_box(side, 81, -4, side, 108, 4, TILE)
        vault_box(-4, 81, side, 4, 108, side, TILE)
        vault_box(side, GALLERY, -2, side, GALLERY + 1, 2, GLASS)
        vault_box(-2, GALLERY, side, 2, GALLERY + 1, side, GLASS)
        for offset in (-3, 3):
            vault_box(side, 81, offset, side, FLOOR, offset, POLISHED_BASALT)
            vault_box(offset, 81, side, offset, FLOOR, side, POLISHED_BASALT)
            for y in (92, 99, 106):
                vault_block(side, y, offset, LIGHT)
                vault_block(offset, y, side, LIGHT)

    for z, row in enumerate(FLOOR_PATTERN, -4):
        for x, tile in enumerate(row, -4):
            vault_block(x, FLOOR, z, FLOOR_MATERIALS[tile])


def rib(z, profile):
    radius = len(profile) - 1
    for x in range(-radius, radius + 1):
        y = profile[abs(x)]
        shoulder = profile[max(0, abs(x) - 1)]
        vault_box(x, y, z - 1, x, shoulder + 1, z + 1, TILE)
        vault_box(x, y, z, x, shoulder, z, CALCITE)


def entrance():
    pavement(CX - 7, CZ + 13, CX + 11, CZ + 17)
    for z in range(6, 18):
        for x in (0, 1):
            vault_block(x, FLOOR, z, BRONZE if z % 3 == 0 else DEEPSLATE)
    for x in (-5, 6):
        for z in (14, 17):
            vault_box(x, FLOOR + 1, z, x, FLOOR + 2, z, CARVED)
            vault_block(x, FLOOR + 3, z, AMBER_LAMP)

    for x in (-7, -6, 6, 7):
        vault_box(x, 112, 10, x, 120, 12, POLISHED_BASALT)
        vault_block(x, 112, 12, CARVED)
        vault_block(x, 119, 12, BRONZE)
    rib(11, ENTRY_PROFILE)
    vault_box(0, 125, 11, 0, 125, 12, BRONZE)
    vault_block(0, 124, 12, AMBER_LAMP)

    vault_box(-5, 112, 5, 5, 118, 5, BRICK)
    vault_box(-1, 115, 5, 2, 115, 5, CALCITE)
    vault_box(0, 112, 5, 1, 114, 5, AIR)
    for x in (-1, 2):
        vault_box(x, 112, 6, x, 115, 6, POLISHED_BASALT)
        vault_block(x, 114, 6, AMBER_LAMP)
    for x in range(2, 10):
        vault_block(x, FLOOR, 15, AMBER_LAMP if x == 7 else BRONZE)


def weaver_perch():
    vault_box(-4, 112, -10, 4, 113, -5, TILE)
    vault_box(-3, 113, -10, 3, 113, -5, CARVED)
    for x in range(-11, 12):
        vault_box(x, 112, -11, x, NAVE_PROFILE[abs(x)] + 1, -11, BRICK)
    for x in (-5, 5):
        vault_box(x, 112, -10, x, 119, -5, POLISHED_BASALT)
        vault_box(x, 118, -10, x, 118, -5, BRONZE)
        vault_block(x, 116, -10, LIGHT)
    for x in (-3, 3):
        vault_box(x, 114, -10, x, 119, -10, POLISHED_BASALT)
        vault_block(x, 117, -10, SEAM)
        vault_block(x, 119, -10, CARVED)

    # A copper-rimmed window above the berth frames the Weaver against the far wall.
    rings = (CYAN_GLASS, CYAN_GLASS, CYAN_GLASS, GLASS, CALCITE, BRONZE, TILE)
    for x in range(-6, 7):
        for dy in range(-6, 7):
            distance = abs(x) + abs(dy)
            if distance < len(rings):
                vault_block(x, 123 + dy, -11, rings[distance])
    vault_box(0, 122, -10, 0, 124, -10, GRATE)


def side_bays():
    for side in (-1, 1):
        x = side * 5
        vault_box(x, 112, -4, x, 118, 4, BRICK)
        vault_box(x, 113, -3, x, 116, 3, GLASS)
        vault_box(x, 117, -2, x, 117, 2, CALCITE)
        for z in (-3, 3):
            vault_block(x, 116, z, CALCITE)
            vault_block(x, 112, z, BRONZE)
        for z in (-5, 5):
            vault_block(side * 3, 112, z, SEAM)
            vault_block(side * 3, 113, z, AMBER_LAMP)

        edge = side * 11
        vault_box(edge, 112, -9, edge, 112, 9, TILE)
        for z in (-6, 0, 6):
            vault_box(edge, 113, z - 1, edge, 113, z + 1, GRATE)
        for z in (-9, -3, 3, 9):
            vault_box(edge, 101, z - 1, edge, 119, z + 1, POLISHED_BASALT)
            vault_box(edge, 118, z - 1, edge, 119, z + 1, SEAM)

        # Spindle viewed in profile through the tall window.
        spindle = side * 9
        vault_box(spindle, 112, -1, spindle, 113, 1, CARVED)
        for dy in range(-2, 3):
            for z in range(-2, 3):
                if max(abs(dy), abs(z)) == 2 and abs(dy) + abs(z) < 4:
                    vault_block(spindle, 115 + dy, z, BRONZE)
                elif dy == 0 or z == 0:
                    vault_block(spindle, 115 + dy, z, SEAM)
        vault_block(spindle, 115, 0, AMBER_LAMP)
        vault_box(spindle, 118, 0, spindle, 122, 0, CHAIN)
        vault_block(spindle, 123, 0, BRONZE)
        vault_box(spindle, 124, -3, spindle, 124, 3, TILE)


def canopy():
    for x in range(-11, 12):
        y = NAVE_PROFILE[abs(x)] + 1
        for z in range(-10, 11):
            if abs(x) <= 3 and abs(z) <= 7:
                if abs(x) == 3:
                    vault_block(x, y, z, GRATE)
            elif not (-10 <= x <= -6 and -1 <= z <= 1 and x - z < -6):
                vault_block(x, y, z, TILE)
    for z in (-9, -3, 3, 9):
        rib(z, NAVE_PROFILE)
    for x in (-4, 4):
        vault_box(x, 128, -9, x, 128, 9, CHAIN_Z)
        for z in (-9, -3, 3, 9):
            vault_block(x, 128, z, BRONZE)
        for z in (-3, 3):
            vault_box(x, 125, z, x, 127, z, CHAIN)
            vault_block(x, 124, z, LANTERN)


def galleries():
    # Keep the deck at FLOOR so the gate approach crosses above the galleries.
    for x in range(-10, 11):
        for z in range(-10, 11):
            depth = max(abs(x), abs(z))
            if depth < 6:
                continue
            vault_box(x, GALLERY, z, x, FLOOR - 1, z, AIR)
            floor = CALCITE if min(abs(x), abs(z)) <= 4 and depth <= 8 else DEEPSLATE
            if depth == 9:
                floor = LIGHT if min(abs(x), abs(z)) in (0, 5) else BRONZE
            vault_block(x, GALLERY - 1, z, floor)
    for side in (-11, 11):
        for z in (-6, 0, 6):
            vault_box(side, GALLERY, z - 1, side, GALLERY + 1, z + 1, GLASS)
            vault_box(side, GALLERY + 2, z - 1, side, GALLERY + 2, z + 1, SEAM)
    vault_box(-3, GALLERY, -11, 3, GALLERY + 1, -11, GLASS)
    vault_box(-3, GALLERY + 2, -11, 3, GALLERY + 2, -11, SEAM)
    vault_box(-4, GALLERY, -15, 4, FLOOR, -12, AIR)

    # A stair climbs through the south-east outer wall to the arrival path.
    vault_box(8, GALLERY, 9, 10, FLOOR + 4, 14, AIR)
    for rise in range(3):
        vault_box(8, GALLERY - 1, 10 + rise, 10, GALLERY + rise - 1, 10 + rise, BRICK)
        vault_box(8, GALLERY + rise, 10 + rise, 10, GALLERY + rise, 10 + rise, STAIR)
    vault_box(8, FLOOR, 13, 10, FLOOR, 14, BRICK)
    vault_box(7, FLOOR + 1, 8, 10, FLOOR + 1, 8, GRATE)
    vault_block(7, FLOOR + 1, 9, GRATE)
    for z in (10, 13):
        vault_box(11, 112, z, 11, 114, z, POLISHED_BASALT)
        vault_block(11, 115, z, AMBER_LAMP)
    vault_block(7, GALLERY - 1, 10, AMBER_LAMP)
    vault_block(9, GALLERY - 1, 9, AMBER_LAMP)
    vault_block(9, FLOOR, 14, BRONZE)


def validate_arena():
    pads = []
    for side in (-1, 1):
        for depth in range(6, 9):
            for offset in range(-4, 5):
                pads.extend(((side * depth, offset), (offset, side * depth)))
    for dx, dz in pads:
        x, z = CX + dx, CZ + dz
        if get_block(x, GALLERY - 1, z) != CALCITE or any(get_block(x, y, z) != AIR
                                                        for y in range(GALLERY, FLOOR)):
            raise ValueError(f"Blocked gallery landing at {(x, GALLERY, z)}")
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            x, z = CX + dx, CZ + dz
            if (get_block(x, FLOOR, z) != FLOOR_MATERIALS[FLOOR_PATTERN[dz + 4][dx + 4]]
                    or any(get_block(x, y, z) != AIR for y in range(FLOOR))):
                raise ValueError(f"Blocked shaft column at {(x, z)}")
            # Include a half-block between a player's feet and the centre of the column,
            # and the maximum vertical separation over the complete controlled drop.
            nearest = min(hypot(abs(px - dx) + .5, abs(pz - dz) + .5, 3.1) for px, pz in pads)
            if nearest >= 11.35:
                raise ValueError(f"Gallery out of amulet range from {(x, z)}")
    for x in (CX, CX + 1):
        for z in range(CZ + 5, CZ + 18):
            if get_block(x, FLOOR, z) == AIR or any(
                    get_block(x, y, z) != AIR for y in range(FLOOR + 1, FLOOR + 4)):
                raise ValueError(f"Blocked or unsupported gate approach at {(x, FLOOR + 1, z)}")
    for x in range(CX - 2, CX + 3):
        for z in range(CZ - 9, CZ - 4):
            if get_block(x, 113, z) == AIR or any(get_block(x, y, z) != AIR for y in range(114, 117)):
                raise ValueError("The Weaver's berth is obstructed")


if __name__ == "__main__":
    island.OUTPUT = island.OUTPUT.with_name("rift_vault.bin.gz")
    terrain()
    approach()
    shaft()
    entrance()
    weaver_perch()
    side_bays()
    canopy()
    galleries()
    validate_arena()
    island.export()
