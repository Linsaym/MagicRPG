package io.github.magicrpg.entity;

import io.github.magicrpg.boss.BossDrop;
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
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class RiftWeaver extends BossMob {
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
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            setTarget(null);
        } else if (!isParticipant(target) && (target != null || tickCount % 5 == 0)) {
            setTarget(level.players().stream().filter(this::isParticipant)
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
        }
        bossBar.setProgress(getHealth() / getMaxHealth());
        bossBar.setVisible(getTarget() != null);
    }

    boolean isParticipant(@Nullable LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
            || player.isCreative() || player.level() != level()) {
            return false;
        }
        if (atPost()) {
            return BossDrop.isActive(player) || RiftVaultArena.isInChamber(player.position())
                && player.getY() >= RiftVaultArena.SURFACE.y - .2;
        }
        return Math.abs(getY() - player.getY()) <= 4 && distanceToSqr(player) <= 144;
    }

    boolean atPost() {
        return level() instanceof ServerLevel server && RiftVaultArena.atPost(server, position());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player && !player.isCreative() && !isParticipant(player)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack, Vec3 offset) {
        return super.spawnAtLocation(level, stack, atPost()
            ? RiftVaultArena.SURFACE.add(0, .45, 0).subtract(position()) : offset);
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
