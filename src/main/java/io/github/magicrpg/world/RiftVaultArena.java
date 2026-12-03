package io.github.magicrpg.world;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.RiftVault;
import io.github.magicrpg.boss.BossRespawns;
import io.github.magicrpg.entity.RiftWeaver;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = MagicRpg.ID)
public final class RiftVaultArena {
    static final BlockPos CENTER = new BlockPos(8, 113, -24);
    static final BlockPos SPAWN = new BlockPos(8, 114, -31);
    private static final Vec3 SURFACE = Vec3.atBottomCenterOf(CENTER.above());
    private static final int IMPACT_Y = 7;
    private static final int RADIUS = 18;
    private static final int COLLAPSE_RADIUS = 6;
    private static final List<Vec3> RUSH_SPOTS = IntStream.range(0, 12)
        .mapToObj(index -> SURFACE.add(new Vec3(RADIUS - 4, 0, 0).yRot(index * 30 * Mth.DEG_TO_RAD)))
        .toList();
    private static final AABB WEAVER_RANGE = new AABB(CENTER).inflate(RADIUS + 1, 5, RADIUS + 1);
    private static final List<ChunkPos> DECK_CHUNKS = ChunkPos.rangeClosed(
        ChunkPos.containing(CENTER.offset(-RADIUS, 0, -RADIUS)),
        ChunkPos.containing(CENTER.offset(RADIUS, 0, RADIUS))).toList();
    private static final Map<ServerPlayer, CollapseFall> COLLAPSE_FALLS = new WeakHashMap<>();

    private RiftVaultArena() {}

    public static boolean isInVault(ServerLevel level) {
        return level.dimension().equals(PortalRoute.RIFT_VAULT.dimension());
    }

    public static boolean isOnDeck(Vec3 position) {
        return position.y >= SURFACE.y - .15 && position.y <= SURFACE.y + 5
            && isDeckTile(BlockPos.containing(position));
    }

    public static boolean isInShaft(Vec3 position) {
        return position.y < SURFACE.y - .15 && position.y > IMPACT_Y + 1
            && isDeckTile(BlockPos.containing(position));
    }

    public static void rememberCollapseDamage(ServerPlayer player, float amount) {
        COLLAPSE_FALLS.put(player, new CollapseFall(amount, player.level().getGameTime() + 200));
    }

    public static void clearCollapseFall(ServerPlayer player) {
        COLLAPSE_FALLS.remove(player);
    }

    @SubscribeEvent
    static void applyCollapseDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypes.FALL)) {
            return;
        }
        var fall = COLLAPSE_FALLS.remove(player);
        if (fall == null || player.level().getGameTime() >= fall.expires() || !isInVault(player.level())
            || player.getY() >= SURFACE.y || !isDeckTile(player.blockPosition())) {
            return;
        }
        if (fall.amount() == 0) {
            event.setCanceled(true);
        } else {
            event.setAmount(fall.amount());
        }
    }

    private static boolean isDeckTile(BlockPos pos) {
        int dx = pos.getX() - CENTER.getX();
        int dz = pos.getZ() - CENTER.getZ();
        return Math.abs(dx) <= RADIUS && Math.abs(dz) <= RADIUS && dx * dx + dz * dz <= RADIUS * RADIUS;
    }

    public static boolean canGlide(ServerLevel level, RiftWeaver weaver, Vec3 step) {
        var swept = weaver.getBoundingBox().expandTowards(step);
        var min = BlockPos.containing(swept.minX, CENTER.getY(), swept.minZ);
        var max = new BlockPos(Mth.ceil(swept.maxX) - 1, CENTER.getY(), Mth.ceil(swept.maxZ) - 1);
        if (!level.getWorldBorder().isWithinBounds(swept) || !level.hasChunksAt(min, max)) {
            return false;
        }
        for (var pos : BlockPos.betweenClosed(min, max)) {
            if (!isDeckTile(pos)) {
                return false;
            }
        }
        return level.noBlockCollision(weaver, swept) && !level.containsAnyLiquid(swept);
    }

    public static List<Vec3> rushSpots() {
        return RUSH_SPOTS;
    }

    public static FloorPatch floorUnder(Vec3 feet) {
        var center = BlockPos.containing(feet.x, CENTER.getY(), feet.z);
        var tiles = new ArrayList<BlockPos>();
        for (var tile : BlockPos.betweenClosed(center.offset(-COLLAPSE_RADIUS, 0, -COLLAPSE_RADIUS),
                center.offset(COLLAPSE_RADIUS, 0, COLLAPSE_RADIUS))) {
            if (tile.distSqr(center) <= COLLAPSE_RADIUS * COLLAPSE_RADIUS && isDeckTile(tile)) {
                tiles.add(tile.immutable());
            }
        }
        return new FloorPatch(Vec3.atBottomCenterOf(center.above()), List.copyOf(tiles));
    }

    public static boolean isFloor(BlockState state) {
        return state.is(Blocks.POLISHED_BLACKSTONE_BRICKS) || state.is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)
            || state.is(Blocks.CHISELED_POLISHED_BLACKSTONE) || state.is(Blocks.CUT_COPPER.waxed().oxidized());
    }

    private static boolean protectedBlock(LevelAccessor level, BlockPos pos) {
        return level instanceof ServerLevel server && isInVault(server)
            && Math.abs(pos.getX() - CENTER.getX()) <= RADIUS + 3 && pos.getZ() >= CENTER.getZ() - RADIUS - 3
            && pos.getZ() <= CENTER.getZ() + RADIUS + 6 && pos.getY() >= IMPACT_Y - 2;
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isInVault(level)
            || level.getGameTime() % 20 != 0 || level.getDifficulty() == Difficulty.PEACEFUL
            || !level.isSpawningMonsters() || !level.isPositionEntityTicking(SPAWN)
            || DECK_CHUNKS.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.pack()))) {
            return;
        }
        var type = RiftVault.WEAVER.get();
        if (BossRespawns.isPending(level, type, SPAWN)
            || BossRespawns.isArenaReserved(level, type, SPAWN)
            || !level.getEntities(type, WEAVER_RANGE, RiftWeaver::isAlive).isEmpty()) {
            return;
        }
        var weaver = type.create(level, EntitySpawnReason.EVENT);
        if (weaver == null) {
            return;
        }
        weaver.snapTo(Vec3.atBottomCenterOf(SPAWN), 0, 0);
        var space = weaver.getBoundingBox();
        if (!level.getWorldBorder().isWithinBounds(space) || !level.noCollision(weaver, space)
            || level.containsAnyLiquid(space) || !canGlide(level, weaver, Vec3.ZERO)) {
            return;
        }
        EventHooks.finalizeMobSpawn(weaver, level, level.getCurrentDifficultyAt(SPAWN), EntitySpawnReason.EVENT, null);
        if (!weaver.isSpawnCancelled()) {
            level.addFreshEntity(weaver);
        }
    }

    @SubscribeEvent
    static void protectBreak(BreakBlockEvent event) {
        if (!event.getPlayer().isCreative() && protectedBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void protectPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isCreative()) {
            return;
        }
        if (protectedBlock(event.getLevel(), event.getPos())
            || event instanceof BlockEvent.EntityMultiPlaceEvent multi && multi.getReplacedBlockSnapshots().stream()
                .anyMatch(snapshot -> protectedBlock(event.getLevel(), snapshot.getPos()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void protectToolChanges(BlockEvent.BlockToolModificationEvent event) {
        var player = event.getPlayer();
        if ((player == null || !player.isCreative()) && protectedBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void protectBuckets(UseItemOnBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative()
            && event.getItemStack().getItem() instanceof BucketItem
            && (protectedBlock(event.getLevel(), event.getPos())
                || protectedBlock(event.getLevel(), event.getPos().relative(event.getFace())))) {
            event.cancelWithResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    static void protectExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(pos -> protectedBlock(event.getLevel(), pos));
    }

    @SubscribeEvent
    static void protectPistons(PistonEvent.Pre event) {
        var resolver = event.getStructureHelper();
        if (protectedBlock(event.getLevel(), event.getPos())
            || resolver != null && resolver.resolve() && (resolver.getToPush().stream().anyMatch(pos ->
                protectedBlock(event.getLevel(), pos) || protectedBlock(event.getLevel(), pos.relative(event.getDirection())))
                || resolver.getToDestroy().stream().anyMatch(pos -> protectedBlock(event.getLevel(), pos)))) {
            event.setCanceled(true);
        }
    }

    public record FloorPatch(Vec3 center, List<BlockPos> tiles) {
        public boolean covers(AABB bounds) {
            var min = BlockPos.containing(bounds.minX, CENTER.getY(), bounds.minZ);
            var max = new BlockPos(Mth.ceil(bounds.maxX) - 1, CENTER.getY(), Mth.ceil(bounds.maxZ) - 1);
            for (var tile : BlockPos.betweenClosed(min, max)) {
                if (!tiles.contains(tile)) {
                    return false;
                }
            }
            return true;
        }
    }

    private record CollapseFall(float amount, long expires) {}
}
