package io.github.magicrpg.entity;

import io.github.magicrpg.boss.BossFight;
import io.github.magicrpg.boss.BossMob;
import io.github.magicrpg.world.RiftVaultArena;
import java.util.Comparator;
import java.util.UUID;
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

public final class RiftWeaver extends BossMob {
    private static final double GLIDE_SPEED = .17;
    private static final double PREFERRED_DISTANCE = 10;
    private static final float[] TURN_OFFSETS = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};
    private final BossFight<RiftWeaver> fight = new BossFight<>(this, RiftWeaverFight.ENCOUNTER);
    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), getType().getDescription(),
        BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);

    public RiftWeaver(EntityType<? extends RiftWeaver> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        bossBar.setVisible(false);
        xpReward = 55;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 340).add(Attributes.ARMOR, 9)
            .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected BossFight<RiftWeaver> bossFight() {
        return fight;
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel && isAlive()) {
            setDeltaMovement(Vec3.ZERO);
        }
        super.tick();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        var target = getTarget();
        boolean onDeck = inArena();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            setTarget(null);
        } else if (tickCount % 5 == 0 || target != null && !isParticipant(target)) {
            var nearest = level.players().stream().filter(this::isParticipant)
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (nearest != target) {
                setTarget(nearest);
            }
        }
        target = getTarget();
        bossBar.setProgress(getHealth() / getMaxHealth());
        bossBar.setVisible(target != null);
        if (onDeck && target != null && (fight.activeAbility().isEmpty() || isCollapsing()
            && animationCue().elapsed(level.getGameTime(), 0) >= RiftWeaverFight.COLLAPSE_RECOVERY)) {
            glide(level, target);
        }
    }

    private void glide(ServerLevel level, LivingEntity target) {
        var away = new Vec3(getX() - target.getX(), 0, getZ() - target.getZ());
        double distance = away.horizontalDistance();
        away = distance < .001 ? new Vec3(0, 0, -1) : away.scale(1 / distance);
        double correction = Mth.clamp((PREFERRED_DISTANCE - distance) * .32, -1, 1);
        var tangent = new Vec3(-away.z, 0, away.x);
        var forward = tangent.scale(.65).add(away.scale(correction)).normalize().scale(GLIDE_SPEED);
        for (float turn : TURN_OFFSETS) {
            var step = forward.yRot(turn * Mth.DEG_TO_RAD);
            if (RiftVaultArena.canGlide(level, this, step)) {
                setDeltaMovement(step);
                face(Mth.approachDegrees(getYRot(), heading(step), 18));
                return;
            }
        }
        face(Mth.approachDegrees(getYRot(), heading(forward), 18));
    }

    float faceTowards(Vec3 at) {
        float yaw = heading(at.subtract(position()));
        face(yaw);
        return yaw;
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private static float heading(Vec3 direction) {
        return (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
    }

    boolean canHit(LivingEntity entity) {
        return isParticipant(entity) || inArena() && isCollapsing() && entity instanceof ServerPlayer
            && RiftVaultArena.isInShaft(entity.position());
    }

    private boolean isParticipant(@Nullable LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
            || player.isCreative() || player.level() != level() || isAlliedTo(player)) {
            return false;
        }
        if (inArena()) {
            return RiftVaultArena.isOnDeck(player.position());
        }
        return Math.abs(getY() - player.getY()) <= 4 && distanceToSqr(player) <= 144;
    }

    boolean inArena() {
        return level() instanceof ServerLevel server && RiftVaultArena.isInVault(server)
            && RiftVaultArena.isOnDeck(position());
    }

    boolean isCollapsing() {
        return animationCue().clip() == RiftWeaverFight.COLLAPSE_CLIP;
    }

    boolean isRushing() {
        return fight.activeAbility().orElse(null) == RiftWeaverFight.RUSH;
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
        return SoundEvents.DEEPSLATE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.DEEPSLATE_BREAK;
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
