package io.github.magicrpg.world;

import io.github.magicrpg.Awakening;
import io.github.magicrpg.Awakening.Trial;
import io.github.magicrpg.boss.BossArena;
import io.github.magicrpg.boss.BossMob;
import io.github.magicrpg.world.AwakeningArenaBlock.Tile;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class AwakeningArena {
    private AwakeningArena() {}

    public static boolean summon(ServerLevel level, Player player, BossMob boss, BlockPos center, Trial trial) {
        int radius = trial.radius();
        var floor = new LinkedHashMap<BlockPos, BlockState>();
        for (int z = -radius; z <= radius; z++) {
            for (int x = -radius; x <= radius; x++) {
                int distanceSquared = x * x + z * z;
                if (!trial.contains(x, z)) {
                    continue;
                }
                var tile = tile(trial, x, z, distanceSquared);
                floor.put(center.offset(x, -1, z), Awakening.ARENA_BLOCK.get().defaultBlockState()
                    .setValue(AwakeningArenaBlock.TILE, tile));
            }
        }
        boss.stopRiding();
        boss.awaken();
        boss.snapTo(Vec3.atBottomCenterOf(center), boss.getYRot(), 0);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.resetFallDistance();
        boss.relocateArena(center);
        return BossArena.spawnRitual(level, boss, center, radius, floor, pos -> level.mayInteract(player, pos), player);
    }

    private static Tile tile(Trial trial, int x, int z, int distanceSquared) {
        int radius = trial.radius();
        double distance = Math.sqrt(distanceSquared);
        int u = Math.abs(x), v = Math.abs(z);
        boolean rim = !trial.contains(u + 1, v) || !trial.contains(u, v + 1);
        boolean beacon = rim && (u <= 1 || v <= 1 || Math.abs(u - v) <= 1);
        return switch (trial) {
            case PALADIN -> {
                if (beacon || (u == v && u % 3 == 0)) yield Tile.LILAC_MOSAIC;
                if (rim) yield Tile.DEEPSLATE;
                if (u <= 1 || v <= 1 || u == v) yield Tile.AMETHYST;
                yield ((x ^ z) & 1) == 0 ? Tile.WHITE_STONE : Tile.DEEPSLATE;
            }
            case ARCHER -> {
                if (beacon || (u == v + 3 || v == u + 3) && (u + v) % 4 == 1) yield Tile.AMBER;
                if (rim) yield Tile.GOLDENWOOD;
                if (u <= 1 || v <= 1 || u + v == radius) yield Tile.HONEYSTONE;
                yield ((x / 3 ^ z / 3) & 1) == 0 ? Tile.MOSSY_BRICKS : Tile.HONEYSTONE;
            }
            case KEEPER -> {
                if (beacon || distanceSquared >= 14 && distanceSquared <= 26) yield Tile.COPPER_BULB;
                if (rim || u == 0 || v == 0) yield Tile.COPPER;
                if (u == v || distance > radius * .62 && distance < radius * .71) yield Tile.WEATHERED_COPPER;
                yield Tile.TUFF;
            }
            case PILOT -> {
                if (beacon || distanceSquared >= 64 && distanceSquared <= 81 && (x + z) % 3 == 0) {
                    yield Tile.SEA_LANTERN;
                }
                if (rim || u == v || u == 0 || v == 0) yield Tile.DARK_PRISMARINE;
                if ((int) distance % 4 == 0) yield Tile.PRISMARINE;
                yield Tile.BASALT;
            }
        };
    }
}
