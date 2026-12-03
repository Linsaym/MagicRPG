package io.github.magicrpg.boss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.magicrpg.MagicRpg;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class BossArena extends SavedData {
    private static final int MAX_PLACEMENTS = 256;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int RITUAL_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
    private static final SavedDataType<BossArena> TYPE = new SavedDataType<>(
        MagicRpg.id("boss_arena"), () -> new BossArena(List.of(), List.of()),
        RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.listOf().fieldOf("blocks").forGetter(arena -> List.copyOf(arena.entries.values())),
            Ritual.CODEC.listOf().optionalFieldOf("rituals", List.of())
                .forGetter(arena -> List.copyOf(arena.rituals.values()))
        ).apply(instance, BossArena::new)));

    private final HashMap<BlockPos, Entry> entries = new HashMap<>();
    private final HashMap<UUID, Ritual> rituals = new HashMap<>();

    private BossArena(List<Entry> saved, List<Ritual> savedRituals) {
        for (var entry : saved) {
            // An encounter is never resumed from disk. Recover on the first tick with this chunk loaded.
            entries.put(entry.pos(), entry);
        }
        for (var ritual : savedRituals) {
            rituals.put(ritual.owner, ritual);
        }
    }

    static BossArena get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * Replaces the floor and clears its columns up to the boss's height. The caller removes the
     * block at the boss's feet after success. A failed spawn restores the changed blocks.
     */
    public static boolean spawnRitual(ServerLevel level, BossMob boss, BlockPos center, int radius,
                                      Map<BlockPos, BlockState> floor, Predicate<BlockPos> mayPlace) {
        return spawnRitual(level, boss, center, radius, floor, mayPlace, null);
    }

    public static boolean spawnRitual(ServerLevel level, BossMob boss, BlockPos center, int radius,
                                      Map<BlockPos, BlockState> floor, Predicate<BlockPos> mayPlace,
                                      @Nullable Player activator) {
        return get(level).placeRitual(level, boss, center, radius, floor, mayPlace, activator);
    }

    private boolean placeRitual(ServerLevel level, BossMob boss, BlockPos center, int radius,
                                Map<BlockPos, BlockState> floor, Predicate<BlockPos> mayPlace,
                                @Nullable Player activator) {
        int height = Mth.ceil(boss.getBbHeight());
        var site = new Ritual(boss.getUUID(), center.immutable(), radius, height, List.of(), Long.MAX_VALUE);
        var bounds = site.bounds();
        var min = center.offset(-radius, -1, -radius);
        var max = center.offset(radius, height - 1, radius);
        var worldBorder = level.getWorldBorder();
        if (!boss.isAwakened() || boss.level() != level || boss.isRemoved() || radius < 1 || radius > BossZone.MAX_REACH
            || !floor.containsKey(center.below()) || height < 1 || rituals.containsKey(site.owner)
            || !level.isInWorldBounds(min) || !level.isInWorldBounds(max)
            || !worldBorder.isWithinBounds(min) || !worldBorder.isWithinBounds(max)
            || !level.hasChunksAt(center.getX() - radius - 1, center.getZ() - radius - 1,
                center.getX() + radius + 1, center.getZ() + radius + 1)
            || rituals.values().stream().anyMatch(ritual -> ritual.bounds().intersects(bounds))) {
            return false;
        }

        var box = boss.getBoundingBox();
        // Opening the jar brings the activator within reach of the enlarged boss.
        if (!bounds.contains(box.minX, box.minY, box.minZ) || box.maxX > bounds.maxX || box.maxY > bounds.maxY
            || box.maxZ > bounds.maxZ
            || !level.getEntities(boss, box, entity -> entity != activator && entity instanceof LivingEntity living
                && living.isAlive() && !living.isSpectator()).isEmpty()) {
            return false;
        }
        var scan = new BlockPos.MutableBlockPos();
        var planned = new ArrayList<Entry>();
        var air = Blocks.AIR.defaultBlockState();
        for (var tile : floor.entrySet()) {
            var pos = tile.getKey();
            var replacement = tile.getValue();
            if (pos.getY() != center.getY() - 1 || !bounds.contains(Vec3.atCenterOf(pos))
                || replacement.hasBlockEntity() || !replacement.getFluidState().isEmpty()
                || !replacement.isFaceSturdy(level, pos, Direction.UP)
                || !planRitualChange(level, pos, replacement, mayPlace, planned)) {
                return false;
            }
            for (int dy = 1; dy <= height; dy++) {
                scan.setWithOffset(pos, 0, dy, 0);
                if (!scan.equals(center) && !planRitualChange(level, scan, air, mayPlace, planned)) {
                    return false;
                }
            }
        }

        rituals.put(site.owner, site);
        for (var tile : planned) {
            if (!change(level, tile, RITUAL_FLAGS)) {
                rollbackRitual(level, site);
                return false;
            }
            site.tiles.add(tile);
        }
        setDirty();
        if (!ritualSpaceAllowsBoss(level, boss, center) || !level.addFreshEntity(boss)) {
            rollbackRitual(level, site);
            return false;
        }
        for (var tile : planned) {
            if (tile.pos().getY() == center.getY() - 1) {
                Block.pushEntitiesUp(tile.original(), tile.replacement(), level, tile.pos());
            }
        }
        return true;
    }

    private boolean planRitualChange(ServerLevel level, BlockPos pos, BlockState replacement,
                                     Predicate<BlockPos> mayPlace, List<Entry> planned) {
        if (entries.containsKey(pos)) {
            return false;
        }
        var original = level.getBlockState(pos);
        if (original == replacement || original.isAir() && replacement.isAir()) {
            return true;
        }
        if (!mayPlace.test(pos)) {
            return false;
        }
        var entity = original.hasBlockEntity() ? level.getBlockEntity(pos) : null;
        var blockEntity = Optional.ofNullable(entity).map(block -> block.saveWithFullMetadata(level.registryAccess()));
        planned.add(new Entry(pos.immutable(), original, replacement, blockEntity));
        return true;
    }

    private static boolean ritualSpaceAllowsBoss(ServerLevel level, BossMob boss, BlockPos center) {
        var box = boss.getBoundingBox();
        var collisions = new BlockCollisions<>(level, boss, box, false, (pos, shape) -> pos.immutable());
        while (collisions.hasNext()) {
            if (!center.equals(collisions.next())) {
                return false;
            }
        }
        return !level.containsAnyLiquid(box);
    }

    void endRitual(UUID owner, long when) {
        var site = rituals.get(owner);
        if (site != null && when < site.restoreAt) {
            site.restoreAt = when;
            setDirty();
        }
    }

    private void rollbackRitual(ServerLevel level, Ritual site) {
        endRitual(site.owner, level.getGameTime());
        restoreRitual(level, site);
    }

    private void restoreRitual(ServerLevel level, Ritual site) {
        if (site.tiles.removeIf(tile -> !entries.containsKey(tile.pos()) && restore(level, tile, RITUAL_FLAGS))) {
            setDirty();
        }
        if (site.tiles.isEmpty()) {
            rituals.remove(site.owner, site);
            setDirty();
        }
    }

    Entry place(ServerLevel level, BlockPos pos, BlockState state, int ticks) {
        if (ticks < 1) {
            throw new IllegalArgumentException("Arena block duration must be positive");
        }
        if (!(state.is(Blocks.BARRIER) || state.is(Blocks.REINFORCED_DEEPSLATE) || state.is(Blocks.LIGHT))
            || !state.getFluidState().isEmpty() || entries.size() >= MAX_PLACEMENTS || entries.containsKey(pos)) {
            return null;
        }
        var original = level.getBlockState(pos);
        if (!original.isAir() || !level.getEntities(null, new AABB(pos)).isEmpty()) {
            return null;
        }
        return change(level, pos, original, state, ticks);
    }

    boolean canRemove(ServerLevel level, BlockPos pos, Predicate<BlockState> removable) {
        var state = level.getBlockState(pos);
        return !entries.containsKey(pos) && !state.isAir() && !state.hasBlockEntity()
            && state.getFluidState().isEmpty() && removable.test(state);
    }

    Entry remove(ServerLevel level, BlockPos pos, Predicate<BlockState> removable, int ticks) {
        if (entries.size() >= MAX_PLACEMENTS || !canRemove(level, pos, removable)) {
            return null;
        }
        return change(level, pos, level.getBlockState(pos), Blocks.AIR.defaultBlockState(), ticks);
    }

    private Entry change(ServerLevel level, BlockPos pos, BlockState original, BlockState state, int ticks) {
        var entry = new Entry(pos.immutable(), original, state, Optional.empty());
        entry.expires = level.getGameTime() + ticks;
        entries.put(entry.pos(), entry);
        if (!change(level, entry, FLAGS)) {
            entries.remove(entry.pos());
            return null;
        }
        setDirty();
        return entry;
    }

    private static boolean change(ServerLevel level, Entry entry, int flags) {
        return level.getBlockState(entry.pos()).equals(entry.original())
            && level.setBlock(entry.pos(), entry.replacement(), flags);
    }

    boolean contains(Entry entry) {
        return entries.get(entry.pos()) == entry;
    }

    void expire(ServerLevel level) {
        long now = level.getGameTime();
        for (var entry : List.copyOf(entries.values())) {
            if (now >= entry.expires) {
                release(level, entry);
            }
        }
        for (var ritual : List.copyOf(rituals.values())) {
            if (now >= ritual.restoreAt) {
                restoreRitual(level, ritual);
            }
        }
    }

    void release(ServerLevel level, Entry entry) {
        if (!contains(entry)) {
            return;
        }
        entry.expires = Long.MIN_VALUE;
        if (restore(level, entry, FLAGS)) {
            entries.remove(entry.pos(), entry);
            setDirty();
        }
    }

    private static boolean restore(ServerLevel level, Entry entry, int flags) {
        var pos = entry.pos();
        if (!level.isLoaded(pos)) {
            return false;
        }
        if (level.getBlockState(pos) != entry.replacement()) {
            return true;
        }
        if (!level.setBlock(pos, entry.original(), flags)) {
            return false;
        }
        entry.blockEntity.map(tag -> BlockEntity.loadStatic(pos, entry.original(), tag, level.registryAccess()))
            .ifPresent(block -> {
                level.setBlockEntity(block);
                block.setChanged();
                level.sendBlockUpdated(pos, entry.original(), entry.original(), Block.UPDATE_CLIENTS);
            });
        return true;
    }

    private static final class Ritual {
        static final Codec<Ritual> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(site -> site.owner),
            BlockPos.CODEC.fieldOf("center").forGetter(site -> site.center),
            Codec.INT.fieldOf("radius").forGetter(site -> site.radius),
            Codec.INT.fieldOf("height").forGetter(site -> site.height),
            Entry.CODEC.listOf().fieldOf("tiles").forGetter(site -> site.tiles),
            Codec.LONG.optionalFieldOf("restore_at", Long.MAX_VALUE).forGetter(site -> site.restoreAt)
        ).apply(instance, Ritual::new));

        private final UUID owner;
        private final BlockPos center;
        private final int radius;
        private final int height;
        private final ArrayList<Entry> tiles;
        private long restoreAt;

        private Ritual(UUID owner, BlockPos center, int radius, int height, List<Entry> tiles, long restoreAt) {
            this.owner = owner;
            this.center = center;
            this.radius = radius;
            this.height = height;
            this.tiles = new ArrayList<>(tiles);
            this.restoreAt = restoreAt;
        }

        private AABB bounds() {
            return new AABB(center.getX() - radius, center.getY() - 1, center.getZ() - radius,
                center.getX() + radius + 1, center.getY() + height, center.getZ() + radius + 1);
        }
    }

    static final class Entry {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
            BlockState.CODEC.fieldOf("original").forGetter(Entry::original),
            BlockState.CODEC.fieldOf("replacement").forGetter(Entry::replacement),
            CompoundTag.CODEC.optionalFieldOf("block_entity").forGetter(entry -> entry.blockEntity)
        ).apply(instance, Entry::new));

        private final BlockPos pos;
        private final BlockState original;
        private final BlockState replacement;
        private final Optional<CompoundTag> blockEntity;
        private long expires = Long.MIN_VALUE;

        private Entry(BlockPos pos, BlockState original, BlockState replacement, Optional<CompoundTag> blockEntity) {
            this.pos = pos;
            this.original = original;
            this.replacement = replacement;
            this.blockEntity = blockEntity;
        }

        BlockPos pos() { return pos; }
        BlockState original() { return original; }
        BlockState replacement() { return replacement; }
    }
}
