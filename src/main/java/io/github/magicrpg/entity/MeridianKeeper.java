package io.github.magicrpg.entity;

import io.github.magicrpg.Awakening;
import io.github.magicrpg.IronWastelands;
import io.github.magicrpg.boss.BossAbility;
import io.github.magicrpg.boss.BossFight;
import io.github.magicrpg.boss.BossMob;
import io.github.magicrpg.world.PortalRoute;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class MeridianKeeper extends BossMob {
    private static final double DEFAULT_ARENA_RADIUS = 10.5;
    private static final int DEFAULT_DASH_RADIUS = 11;
    // Leave room inside the ring for melee attacks, including at the corners of the hitbox.
    private static final double ARENA_EDGE_CLEARANCE = 5.5;
    static final double ARENA_HEIGHT = 6;

    private final BossFight<MeridianKeeper> fight = new BossFight<>(this, MeridianKeeperFight.ENCOUNTER);
    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), getType().getDescription(),
        BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    private long chargeInterruptedAt = Long.MIN_VALUE;

    public MeridianKeeper(EntityType<? extends MeridianKeeper> type, Level level) {
        super(type, level);
        bossBar.setVisible(false);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 48;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 360).add(Attributes.ARMOR, 10)
            .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected BossFight<MeridianKeeper> bossFight() {
        return fight;
    }

    @Override
    public void relocateArena(BlockPos pos) {
        setHomeTo(pos, isAwakened() ? Awakening.Trial.KEEPER.radius() : DEFAULT_DASH_RADIUS);
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel && isAlive()) {
            setDeltaMovement(Vec3.ZERO);
            if (hasHome() && position().distanceToSqr(chargeDestination(position())) > 1.0E-6) {
                setPos(arenaCenter());
            }
        }
        super.tick();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (!hasHome()) {
            setHomeTo(blockPosition(), dashRadius());
        }
        var target = getTarget();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            setTarget(null);
        } else if (!isParticipant(target) && (target != null || tickCount % 5 == 0)) {
            setTarget(level.players().stream()
                .filter(player -> isParticipant(player) && hasLineOfSight(player))
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
        }
        target = getTarget();
        bossBar.setName(getName());
        bossBar.setProgress(getHealth() / getMaxHealth());
        bossBar.setVisible(target != null);
        if (target != null && fight.activeAbility().isEmpty()) {
            faceTarget(target);
        }
    }

    boolean isParticipant(@Nullable LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
            || player.isCreative() || player.level() != level()) {
            return false;
        }
        Vec3 offset = player.position().subtract(arenaCenter());
        double radius = arenaRadius();
        return offset.y >= -.35 && offset.y <= ARENA_HEIGHT
            && offset.horizontalDistanceSqr() <= radius * radius;
    }

    Vec3 arenaCenter() {
        return hasHome() ? Vec3.atBottomCenterOf(getHomePosition()) : position();
    }

    double arenaRadius() {
        if (isAwakened()) {
            return Awakening.Trial.KEEPER.radius();
        }
        return isMainCourt() ? IronWastelands.KEEPER_ARENA_RADIUS : DEFAULT_ARENA_RADIUS;
    }

    Vec3 chargeDestination(Vec3 target) {
        Vec3 center = arenaCenter();
        Vec3 offset = target.subtract(center).multiply(1, 0, 1);
        double distance = offset.horizontalDistance();
        double radius = arenaRadius() - ARENA_EDGE_CLEARANCE;
        if (distance > radius) {
            offset = offset.scale(radius / distance);
        }
        return new Vec3(center.x + offset.x, getY(), center.z + offset.z);
    }

    int dashRadius() {
        return isMainCourt() ? IronWastelands.KEEPER_DASH_RADIUS : DEFAULT_DASH_RADIUS;
    }

    private boolean isMainCourt() {
        return level().dimension().equals(PortalRoute.IRON_WASTELANDS.dimension())
            && IronWastelands.KEEPER_POST.equals(hasHome() ? getHomePosition() : blockPosition());
    }

    boolean isCasting(BossAbility<MeridianKeeper> ability) {
        return fight.activeAbility().orElse(null) == ability;
    }

    void markChargeInterrupted(long now) {
        chargeInterruptedAt = now;
    }

    boolean chargeInterruptedLastTick(long now) {
        return chargeInterruptedAt == now - 1;
    }

    void faceTarget(LivingEntity target) {
        facePosition(target.position());
    }

    void facePosition(Vec3 target) {
        double dx = target.x - getX();
        double dz = target.z - getZ();
        if (dx * dx + dz * dz > 1.0E-6) {
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player && !player.isCreative() && !isParticipant(player)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        bossBar.setVisible(false);
    }
}
