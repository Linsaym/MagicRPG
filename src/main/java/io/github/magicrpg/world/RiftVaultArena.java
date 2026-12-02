package io.github.magicrpg.world;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.RiftVault;
import io.github.magicrpg.boss.BossContext;
import io.github.magicrpg.boss.BossDrop;
import io.github.magicrpg.boss.BossRespawns;
import io.github.magicrpg.compat.reforged.LandingAmulet;
import io.github.magicrpg.entity.RiftWeaver;
import io.github.magicrpg.item.AmberBinding;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Pose;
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
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = MagicRpg.ID)
public final class RiftVaultArena {
    public static final BlockPos CENTER = new BlockPos(8, 111, -24);
    public static final BlockPos PERCH = CENTER.offset(0, 3, -7);
    public static final Vec3 SURFACE = Vec3.atBottomCenterOf(CENTER.above());
    private static final int GALLERY_Y = 109;
    private static final int HALF_WIDTH = 4;
    private static final int WALL = HALF_WIDTH + 1;
    private static final double DROP_SPEED = .1;
    private static final Vec3 RECOVERY = SURFACE.add(0, 0, 10);
    private static final AABB CHAMBER = new AABB(Vec3.atLowerCornerOf(CENTER.offset(-HALF_WIDTH, -6, -HALF_WIDTH)),
        Vec3.atLowerCornerOf(CENTER.offset(WALL, 12, WALL)));
    private static final List<BlockPos> FLOOR = positions(CENTER.offset(-HALF_WIDTH, 0, -HALF_WIDTH),
        CENTER.offset(HALF_WIDTH, 0, HALF_WIDTH));
    private static final List<BlockPos> GATE = positions(CENTER.offset(0, 1, WALL), CENTER.offset(1, 3, WALL));
    private static final List<Vec3> GALLERIES = galleryLandings();

    private RiftVaultArena() {}

    public static boolean atPost(ServerLevel level, Vec3 position) {
        return level.dimension().equals(PortalRoute.RIFT_VAULT.dimension())
            && position.distanceToSqr(Vec3.atBottomCenterOf(PERCH)) < .25;
    }

    public static boolean isInChamber(Vec3 position) {
        return CHAMBER.contains(position);
    }

    public static boolean closeGate(BossContext<RiftWeaver> context, int ticks) {
        for (var pos : GATE) {
            if (!context.temporaryBlock(pos, Blocks.REINFORCED_DEEPSLATE.defaultBlockState(), ticks,
                BossContext.Scope.CAST)) {
                return false;
            }
        }
        return true;
    }

    public static boolean collapse(BossContext<RiftWeaver> context, int rescueTicks, int restoreTicks) {
        var plans = new ArrayList<FallPlan>();
        var reserved = new ArrayList<AABB>();
        for (var player : context.level().players()) {
            if (!context.isHostile(player) || !isInChamber(player.position())) {
                continue;
            }
            if (BossDrop.isActive(player)) {
                return false;
            }
            Vec3 start = new Vec3(player.getX(), SURFACE.y - .06, player.getZ());
            var end = start.add(0, -DROP_SPEED * rescueTicks, 0);
            double range = LandingAmulet.RADIUS - BossDrop.POSITION_TOLERANCE - DROP_SPEED;
            var options = new ArrayList<>(GALLERIES.stream()
                .filter(at -> at.distanceToSqr(start) < range * range && at.distanceToSqr(end) < range * range)
                .filter(at -> LandingAmulet.canLandAt(player, at))
                .sorted(Comparator.comparingDouble(start::distanceToSqr))
                .toList());
            var standing = player.getLocalBoundsForPose(Pose.STANDING);
            int index = 0;
            while (index < options.size()) {
                var bounds = standing.move(options.get(index));
                if (reserved.stream().noneMatch(bounds::intersects)) {
                    reserved.add(bounds);
                    break;
                }
                index++;
            }
            if (index == options.size()) {
                return false;
            }
            options.addFirst(options.remove(index));
            plans.add(new FallPlan(player, start, options));
        }
        if (plans.isEmpty() || !context.removeFloor(FLOOR, RiftVaultArena::isFloor, restoreTicks)) {
            return false;
        }
        for (var plan : plans) {
            AmberBinding.release(plan.player());
            if (!context.startDrop(plan.player(), plan.start(), plan.options(), RECOVERY, rescueTicks, DROP_SPEED)) {
                return false;
            }
            plan.player().sendOverlayMessage(Component.translatable("entity.magicrpg.rift_weaver.rescue",
                Component.keybind("key.magicrpg.landing_amulet")));
        }
        return true;
    }

    public static void keepRescueOpen(BossContext<RiftWeaver> context) {
        for (var player : context.level().players()) {
            if (BossDrop.isActive(player) && context.isHostile(player)
                && BossDrop.findLanding(player, LandingAmulet.RADIUS, at -> LandingAmulet.canLandAt(player, at)) == null) {
                context.interrupt();
                return;
            }
        }
    }

    private static boolean isFloor(BlockState state) {
        return state.is(Blocks.POLISHED_BLACKSTONE_BRICKS) || state.is(Blocks.CHISELED_POLISHED_BLACKSTONE)
            || state.is(Blocks.CUT_COPPER.waxed().oxidized());
    }

    private static List<Vec3> galleryLandings() {
        var cells = new ArrayList<Vec3>();
        for (int side : new int[]{-1, 1}) {
            for (int depth = 6; depth <= 8; depth++) {
                for (int along = -HALF_WIDTH; along <= HALF_WIDTH; along++) {
                    var eastWest = new BlockPos(CENTER.getX() + side * depth, GALLERY_Y, CENTER.getZ() + along);
                    var northSouth = new BlockPos(CENTER.getX() + along, GALLERY_Y, CENTER.getZ() + side * depth);
                    cells.add(Vec3.atBottomCenterOf(eastWest));
                    cells.add(Vec3.atBottomCenterOf(northSouth));
                }
            }
        }
        return List.copyOf(cells);
    }

    private static List<BlockPos> positions(BlockPos first, BlockPos last) {
        return BlockPos.betweenClosedStream(first, last).map(BlockPos::immutable).toList();
    }

    private static boolean protectedBlock(LevelAccessor level, BlockPos pos) {
        return level instanceof ServerLevel server && server.dimension().equals(PortalRoute.RIFT_VAULT.dimension())
            && Math.abs(pos.getX() - CENTER.getX()) <= 13 && Math.abs(pos.getZ() - CENTER.getZ()) <= 13
            && pos.getY() >= 71;
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)
            || !level.dimension().equals(PortalRoute.RIFT_VAULT.dimension())
            || level.getGameTime() % 20 != 0 || level.getDifficulty() == Difficulty.PEACEFUL
            || !level.isSpawningMonsters() || !level.isPositionEntityTicking(PERCH)
            || !level.areEntitiesLoaded(ChunkPos.pack(PERCH))) {
            return;
        }
        var type = RiftVault.WEAVER.get();
        if (BossRespawns.isPending(level, type, PERCH)
            || !level.getEntities(type, new AABB(PERCH).inflate(3), RiftWeaver::isAlive).isEmpty()) {
            return;
        }
        var weaver = type.create(level, EntitySpawnReason.EVENT);
        if (weaver == null) {
            return;
        }
        weaver.snapTo(Vec3.atBottomCenterOf(PERCH), 0, 0);
        var space = weaver.getBoundingBox();
        if (!level.getWorldBorder().isWithinBounds(space) || !level.noCollision(weaver, space)
            || level.containsAnyLiquid(space)) {
            return;
        }
        EventHooks.finalizeMobSpawn(weaver, level, level.getCurrentDifficultyAt(PERCH), EntitySpawnReason.EVENT, null);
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
    static void protectFallingPlayers(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && BossDrop.isActive(player)
            && event.getItemStack().getItem() instanceof BucketItem) {
            event.setCanceled(true);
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

    private record FallPlan(ServerPlayer player, Vec3 start, List<Vec3> options) {}
}
