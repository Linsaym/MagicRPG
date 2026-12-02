"""Export the fixed basalt island, return arch and Rift Weaver arena."""

from math import hypot, isqrt, sqrt

import bake_goldenwood as island
from bake_goldenwood import AIR, box, get_block, material, mix, set_block


CX, CZ = 8, -24
PATH_Y = 111
FLOOR = 113
IMPACT_Y = 7
RADIUS = 18
ARCH_Z = 32
BASALT = material("basalt[axis=y]")
POLISHED_BASALT = material("polished_basalt[axis=y]")
TUFF = material("tuff")
DEEPSLATE = material("polished_deepslate")
TILE = material("deepslate_tiles")
BRICK = material("polished_blackstone_bricks")
CRACKED = material("cracked_polished_blackstone_bricks")
CARVED = material("chiseled_polished_blackstone")
CALCITE = material("calcite")
COPPER = material("waxed_oxidized_copper")
SEAM = material("waxed_oxidized_cut_copper")
BRONZE = material("waxed_exposed_cut_copper")
AMBER_LAMP = material("waxed_exposed_copper_bulb[lit=true]")
GLASS = material("cyan_stained_glass")
LIGHT = material("sea_lantern")
STAIR = material("polished_blackstone_brick_stairs[facing=north]")
LADDER = material("ladder[facing=north]")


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
    for z in range(-57, -18):
        width = 12 + max(0, z + 20) // 2
        box(-37, 0, z, CX - width, 143, z, AIR)
        box(CX + width, 0, z, 50, 143, z, AIR)
    for z in range(9, 21):
        edge = -24 - abs(z - 15) // 3
        box(-37, 0, z, edge, 143, z, AIR)


def pavement(x1, z1, x2, z2):
    box(x1, PATH_Y - 2, z1, x2, PATH_Y, z2, BRICK)
    box(x1, PATH_Y + 1, z1, x2, 126, z2, AIR)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if mix(x, z, 51) % 11 == 0:
                set_block(x, PATH_Y, z, CRACKED)


def column(x, z, height):
    set_block(x, PATH_Y + 1, z, CARVED)
    box(x, PATH_Y + 2, z, x, PATH_Y + height, z, POLISHED_BASALT)
    set_block(x, PATH_Y + height + 1, z, SEAM)
    set_block(x, PATH_Y + height + 2, z, LIGHT)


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
        set_block(8, PATH_Y, z, BRONZE if z % 7 == 0 else DEEPSLATE)
        if z % 8 == 1:
            for x in (5, 12):
                set_block(x, PATH_Y, z, LIGHT)
    for x, z, height in [(3, 31, 4), (13, 31, 4), (5, 10, 8), (12, 10, 8),
                         (-20, 10, 5), (-22, 18, 3), (-15, 17, 4), (16, -10, 4)]:
        column(x, z, height)
    box(5, 120, 10, 12, 122, 10, BRICK)
    box(7, 121, 10, 8, 122, 10, AIR)
    box(6, 119, 10, 6, 120, 10, CARVED)
    box(11, 119, 10, 11, 120, 10, CARVED)
    box(-23, 112, 10, -23, 114, 18, BRICK)
    box(-23, 113, 13, -23, 114, 16, AIR)
    box(-23, 115, 12, -23, 115, 17, CARVED)
    column(23, 7, 3)
    column(23, -6, 5)
    for z in range(-5, 6):
        if z % 3 != 0:
            set_block(24, PATH_Y + 1, z, BRICK)
    for x in (-23, -22, -20, -19, -17, -16):
        set_block(x, PATH_Y + 1, 19, BRICK)
    for x in range(7, 11):
        for y in range(PATH_Y, PATH_Y + 5):
            set_block(x, y, ARCH_Z, COPPER if x in (7, 10) or y in (PATH_Y, PATH_Y + 4) else AIR)


def vault_block(x, y, z, block):
    set_block(CX + x, y, CZ + z, block)


def vault_box(x1, y1, z1, x2, y2, z2, block):
    box(CX + x1, y1, CZ + z1, CX + x2, y2, CZ + z2, block)


def deck_tile(x, z, radius):
    spoke = x == 0 or z == 0 or abs(x) == abs(z)
    if spoke and (x + z) % 4 == 0:
        return CARVED
    if spoke or any(abs(radius - ring) < .44 for ring in (6, 11, RADIUS - 1)):
        return SEAM
    return CRACKED if mix(x, z, 51) % 13 == 0 else BRICK


def arena():
    shell = RADIUS + 2
    clearance = RADIUS + 3
    for x in range(-clearance, clearance + 1):
        for z in range(-clearance, clearance + 1):
            radius = hypot(x, z)
            if radius > clearance:
                continue
            vault_box(x, IMPACT_Y, z, x, 143, z, AIR)
            if radius > shell:
                continue
            vault_box(x, IMPACT_Y - 2, z, x, IMPACT_Y, z, TILE)
            if radius <= RADIUS:
                vault_block(x, FLOOR, z, deck_tile(x, z, radius))
                continue

            # The masonry is outside the deck's footprint, leaving one uninterrupted drop.
            rib = min(abs(x), abs(z)) % 6 <= 1
            vault_box(x, IMPACT_Y + 1, z, x, FLOOR - 1, z, POLISHED_BASALT if rib else DEEPSLATE)
            for y in (14, 46, 78, 106):
                vault_block(x, y, z, AMBER_LAMP if rib else TILE)
            vault_block(x, FLOOR, z, CARVED)
            if abs(x) > 3 or z < 0:
                vault_block(x, FLOOR + 1, z, BRICK)
                vault_block(x, FLOOR + 2, z, GLASS if rib else TILE)
                if rib:
                    vault_block(x, FLOOR + 3, z, AMBER_LAMP)

    # Lower the approach by two stair rows at the south break in the rim.
    stairs_z = RADIUS + 3
    pavement(CX - 3, CZ + stairs_z, CX + 6, CZ + stairs_z + 3)
    for z in range(RADIUS, stairs_z + 2):
        for x in range(-3, 4):
            if x * x + z * z <= RADIUS * RADIUS:
                continue
            if z < stairs_z:
                vault_box(x, FLOOR - 2, z, x, FLOOR, z, BRICK)
            else:
                vault_block(x, FLOOR - (z - stairs_z), z, STAIR)
    gate_z = RADIUS + 1
    for x in (-5, 5):
        vault_box(x, FLOOR + 1, gate_z, x, FLOOR + 5, gate_z, POLISHED_BASALT)
        vault_block(x, FLOOR + 6, gate_z, AMBER_LAMP)
    vault_box(-5, FLOOR + 7, gate_z, 5, FLOOR + 7, gate_z, BRICK)
    vault_block(0, FLOOR + 7, gate_z, SEAM)

    # An external ladder returns anyone who survives the landing to the approach.
    ladder_x = 6
    ladder_z = stairs_z
    tunnel_start = isqrt(RADIUS * RADIUS - ladder_x * ladder_x) + 1
    vault_box(ladder_x, IMPACT_Y + 1, tunnel_start, ladder_x, IMPACT_Y + 3, ladder_z, AIR)
    vault_box(ladder_x, IMPACT_Y + 1, ladder_z + 1, ladder_x, PATH_Y + 1, ladder_z + 1, DEEPSLATE)
    vault_box(ladder_x, IMPACT_Y + 1, ladder_z, ladder_x, PATH_Y + 1, ladder_z, LADDER)
    for z in range(tunnel_start, ladder_z + 1):
        vault_block(ladder_x, IMPACT_Y, z, LIGHT if z == gate_z else TILE)


def validate_arena():
    for dx in range(-RADIUS, RADIUS + 1):
        for dz in range(-RADIUS, RADIUS + 1):
            if dx * dx + dz * dz > RADIUS * RADIUS:
                continue
            x, z = CX + dx, CZ + dz
            if get_block(x, FLOOR, z) not in (BRICK, CRACKED, CARVED, SEAM):
                raise ValueError(f"Missing deck tile at {(x, FLOOR, z)}")
            if get_block(x, IMPACT_Y, z) != TILE or any(
                    get_block(x, y, z) != AIR for y in range(IMPACT_Y + 1, FLOOR)):
                raise ValueError(f"Blocked or bottomless drop at {(x, z)}")
            if any(get_block(x, y, z) != AIR for y in range(FLOOR + 1, FLOOR + 5)):
                raise ValueError(f"Obstructed deck at {(x, FLOOR + 1, z)}")
    stairs_z = CZ + RADIUS + 3
    for x in (CX, CX + 1):
        for z in range(CZ + RADIUS, ARCH_Z):
            top = FLOOR if z <= stairs_z else FLOOR - 1 if z == stairs_z + 1 else PATH_Y
            if get_block(x, top, z) == AIR or any(
                    get_block(x, y, z) != AIR for y in range(top + 1, top + 4)):
                raise ValueError(f"Blocked or unsupported approach at {(x, top, z)}")


if __name__ == "__main__":
    island.OUTPUT = island.OUTPUT.with_name("rift_vault.bin.gz")
    terrain()
    approach()
    arena()
    validate_arena()
    island.export()
