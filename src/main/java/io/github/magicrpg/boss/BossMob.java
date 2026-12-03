package io.github.magicrpg.boss;

import com.mojang.serialization.Codec;
import io.github.magicrpg.boss.BossRespawns.Point;
import io.github.magicrpg.boss.animation.AnimationCue;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public abstract class BossMob extends PathfinderMob {
    private static final EntityDataAccessor<Long> ANIMATION = SynchedEntityData.defineId(
        BossMob.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> AWAKENED = SynchedEntityData.defineId(
        BossMob.class, EntityDataSerializers.BOOLEAN);
    private static final String RESPAWN_POINT = "BossRespawnPoint";
    private static final String RETREAT_STARTED = "BossRetreatStarted";
    private static final String FIGHTERS = "BossFighters";
    private static final Codec<List<UUID>> FIGHTER_CODEC = UUIDUtil.CODEC.listOf();
    private static final double RECOVERY_DISTANCE_SQR = 40 * 40;
    private static final int RECOVERY_TICKS = 15 * 20;
    private static final long NO_RETREAT = -1;

    private @Nullable Point respawnPoint;
    private final Set<UUID> fighters = new HashSet<>();
    private long retreatStarted = NO_RETREAT;

    protected BossMob(EntityType<? extends BossMob> type, Level level) {
        super(type, level);
    }

    protected abstract BossFight<?> bossFight();

    public final boolean isAwakened() {
        return entityData.get(AWAKENED);
    }

    /** Prepares a restored boss for a ritual spawn and retains its original respawn point. */
    public final void awaken() {
        if (isAwakened()) {
            return;
        }
        entityData.set(AWAKENED, true);
        getAttribute(Attributes.SCALE).setBaseValue(2);
        refreshDimensions();
        clearHealthRecovery();
        setHealth(getMaxHealth());
    }

    @Override
    protected Component getTypeName() {
        return isAwakened()
            ? Component.translatable(getType().getDescriptionId() + ".awakened")
            : super.getTypeName();
    }

    protected int respawnDelayTicks() {
        return 10 * 60 * 20;
    }

    protected Vec3 legacyRespawnPosition() {
        return hasHome() ? Vec3.atBottomCenterOf(getHomePosition()) : position();
    }

    final void rememberRespawnPoint(ServerLevel level, boolean loadedFromDisk) {
        if (respawnPoint == null) {
            Vec3 origin = loadedFromDisk ? legacyRespawnPosition() : position();
            respawnPoint = new Point(level.dimension(), origin, getYRot(), getXRot());
        }
    }

    public final void reserveArenaForContainment(ServerLevel level) {
        if (respawnPoint != null && respawnDelayTicks() > 0) {
            BossRespawns.reserve(level, this, respawnPoint);
        }
    }

    /** Moves the active arena with the boss and retains its original return point. */
    public void relocateArena(BlockPos pos) {
        if (hasHome()) {
            setHomeTo(pos, getHomeRadius());
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        bossFight().saveTuning(output);
        if (isAwakened()) {
            output.putBoolean("BossAwakened", true);
        }
        output.storeNullable(RESPAWN_POINT, Point.CODEC, respawnPoint);
        if (retreatStarted != NO_RETREAT) {
            output.putLong(RETREAT_STARTED, retreatStarted);
        }
        if (!fighters.isEmpty()) {
            output.store(FIGHTERS, FIGHTER_CODEC, List.copyOf(fighters));
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        bossFight().loadTuning(input);
        entityData.set(AWAKENED, input.getBooleanOr("BossAwakened", false));
        respawnPoint = input.read(RESPAWN_POINT, Point.CODEC).orElse(null);
        retreatStarted = input.getLongOr(RETREAT_STARTED, NO_RETREAT);
        fighters.clear();
        input.read(FIGHTERS, FIGHTER_CODEC).ifPresent(fighters::addAll);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ANIMATION, 0L);
        builder.define(AWAKENED, false);
    }

    public final AnimationCue animationCue() {
        return AnimationCue.decode(entityData.get(ANIMATION));
    }

    final void playAnimation(int clip, long now) {
        entityData.set(ANIMATION, new AnimationCue(clip, (int) now).encode());
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive()) {
            updateHealthRecovery(server);
            bossFight().tick(server);
        }
    }

    private void updateHealthRecovery(ServerLevel level) {
        if (getHealth() >= getMaxHealth()) {
            clearHealthRecovery();
            return;
        }
        long now = level.getGameTime();
        if (finishHealthRecovery(now)) {
            return;
        }

        boolean fighterNearby = false;
        for (var player : level.players()) {
            if (distanceToSqr(player) > RECOVERY_DISTANCE_SQR || !isCombatPlayer(player)) {
                continue;
            }
            var id = player.getUUID();
            if (bossFight().isHostile(player)) {
                fighters.add(id);
            }
            fighterNearby |= fighters.contains(id);
        }
        if (fighterNearby) {
            retreatStarted = NO_RETREAT;
        } else if (retreatStarted == NO_RETREAT) {
            retreatStarted = now;
        }
    }

    private boolean finishHealthRecovery(long now) {
        if (retreatStarted == NO_RETREAT || now - retreatStarted < RECOVERY_TICKS) {
            return false;
        }
        setHealth(getMaxHealth());
        clearHealthRecovery();
        return true;
    }

    private void clearHealthRecovery() {
        retreatStarted = NO_RETREAT;
        fighters.clear();
    }

    private boolean isCombatPlayer(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
            && player.level() == level() && !isAlliedTo(player);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        long now = level.getGameTime();
        if (isAlive()) {
            finishHealthRecovery(now);
        }
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount *= bossFight().damageMultiplier(now);
        }
        boolean hurt = amount > 0 && super.hurtServer(level, source, amount);
        if (hurt && isAlive()) {
            if (source.getEntity() instanceof ServerPlayer player && isCombatPlayer(player)) {
                fighters.add(player.getUUID());
                retreatStarted = NO_RETREAT;
            }
            bossFight().onHurt(source, amount);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        boolean wasDead = dead;
        super.die(source);
        if (!wasDead && dead && respawnPoint != null && level() instanceof ServerLevel level) {
            BossRespawns.schedule(level, this, respawnPoint, respawnDelayTicks());
        }
        if (!wasDead && dead && isAwakened() && level() instanceof ServerLevel level) {
            BossArena.get(level).endRitual(getUUID(), level.getGameTime() + 20 * 20);
        }
        endFight();
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (isAwakened() && (reason == RemovalReason.DISCARDED || reason == RemovalReason.CHANGED_DIMENSION)
            && level() instanceof ServerLevel level) {
            BossArena.get(level).endRitual(getUUID(), level.getGameTime());
        }
        endFight();
    }

    private void endFight() {
        if (level() instanceof ServerLevel level) {
            bossFight().reset(level);
        }
    }
}
