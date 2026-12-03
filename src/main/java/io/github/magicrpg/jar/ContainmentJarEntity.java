package io.github.magicrpg.jar;

import com.mojang.logging.LogUtils;
import io.github.magicrpg.Awakening;
import io.github.magicrpg.ContainmentJars;
import io.github.magicrpg.boss.BossMob;
import io.github.magicrpg.mixin.JarCreatureSound;
import io.github.magicrpg.world.AwakeningArena;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class ContainmentJarEntity extends BlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CONTENTS_KEY = "contents";
    private @Nullable JarContents contents;
    private long nextSound;

    public ContainmentJarEntity(BlockPos pos, BlockState state) {
        super(ContainmentJars.BLOCK_ENTITY.get(), pos, state);
    }

    public @Nullable JarContents contents() {
        return contents;
    }

    public JarSize size() {
        return ((ContainmentJarBlock) getBlockState().getBlock()).size();
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        contents = input.get(ContainmentJars.CONTENTS.get());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        contents = input.read(CONTENTS_KEY, JarContents.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (contents != null) {
            output.store(CONTENTS_KEY, JarContents.CODEC, contents);
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel serverLevel && contents != null
            && JarLedger.get(serverLevel).get(contents.id()) != null) {
            var stack = new ItemStack(getBlockState().getBlock().asItem());
            stack.set(ContainmentJars.CONTENTS.get(), contents);
            var drop = new ItemEntity(serverLevel, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, stack);
            drop.setDefaultPickUpDelay();
            drop.setUnlimitedLifetime();
            drop.setPermanentlyInvulnerable(true);
            serverLevel.addFreshEntity(drop);
        }
        super.preRemoveSideEffects(pos, state);
    }

    void reactToHit(ServerLevel level) {
        var entity = creatureForSound(level);
        if (entity != null) {
            var sound = ((JarCreatureSound) entity).magicrpg$hurtSound(level.damageSources().generic());
            if (sound != null) {
                level.playSound(null, worldPosition, sound, entity.getSoundSource(), 0.55F, 1.08F);
            }
        }
    }

    void playAmbientSound(ServerLevel level) {
        if (creatureForSound(level) instanceof Mob mob) {
            mob.setPos(Vec3.atCenterOf(worldPosition));
            mob.playAmbientSound();
        }
    }

    private @Nullable LivingEntity creatureForSound(ServerLevel level) {
        if (contents == null || level.getGameTime() < nextSound) {
            return null;
        }
        nextSound = level.getGameTime() + 8;
        var entity = restore(level, JarLedger.get(level).get(contents.id()));
        return entity != null && !entity.isSilent() ? entity : null;
    }

    public boolean release(ServerLevel level, Player player) {
        return release(level, player, false) == ReleaseResult.RELEASED;
    }

    boolean tryAwakeningOnBreak(ServerLevel level, Player player) {
        return release(level, player, true) != ReleaseResult.PASS;
    }

    private ReleaseResult release(ServerLevel level, Player player, boolean ritualOnly) {
        if (contents == null) {
            return ReleaseResult.PASS;
        }
        boolean onSeal = size() == JarSize.BOSS && Awakening.SEAL.get().isComplete(level, worldPosition.below());
        if (ritualOnly && !onSeal) {
            return ReleaseResult.PASS;
        }
        var ledger = JarLedger.get(level);
        var id = contents.id();
        var saved = ledger.get(id);
        if (saved == null) {
            ContainmentJarItem.message(player, "empty");
            return ReleaseResult.BLOCKED;
        }
        var entity = restore(level, saved);
        if (entity == null || !entity.isAlive() || level.getEntityInAnyDimension(entity.getUUID()) != null) {
            ContainmentJarItem.message(player, "unavailable");
            return ReleaseResult.BLOCKED;
        }
        var boss = entity instanceof BossMob containedBoss ? containedBoss : null;
        var trial = onSeal && boss != null && !boss.isAwakened() ? Awakening.trial(boss) : null;
        if (trial == null && ritualOnly) {
            ContainmentJarItem.message(player, "no_awakening");
            return ReleaseResult.PASS;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL && (trial != null || entity instanceof Enemy)) {
            ContainmentJarItem.message(player, "peaceful");
            return ReleaseResult.BLOCKED;
        }
        if (trial != null && boss != null) {
            if (!AwakeningArena.summon(level, player, boss, worldPosition, trial)) {
                ContainmentJarItem.message(player, "awakening_blocked");
                return ReleaseResult.BLOCKED;
            }
        } else if (!releaseNormally(level, entity)) {
            ContainmentJarItem.message(player, "blocked");
            return ReleaseResult.BLOCKED;
        }
        finishRelease(level, player, entity, ledger, id);
        return ReleaseResult.RELEASED;
    }

    private boolean releaseNormally(ServerLevel level, LivingEntity entity) {
        if (!findExit(level, entity)) {
            return false;
        }
        if (entity instanceof BossMob boss) {
            boss.relocateArena(entity.blockPosition());
        }
        return level.addFreshEntity(entity);
    }

    private void finishRelease(ServerLevel level, Player player, LivingEntity entity, JarLedger ledger, UUID id) {
        ledger.remove(id);
        contents = null;
        var state = getBlockState();
        var size = size();
        level.removeBlock(worldPosition, false);
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, worldPosition, Block.getId(state));
        level.playSound(null, worldPosition, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.9F, 0.95F);
        level.gameEvent(player, GameEvent.BLOCK_DESTROY, worldPosition);
        var origin = Vec3.atBottomCenterOf(worldPosition).add(0, size.innerFloor(), 0);
        var animation = new JarAnimationPayload(false, size == JarSize.BOSS, entity.getId(), entity.getUUID(), origin);
        PacketDistributor.sendToPlayersNear(level, null, origin.x, origin.y, origin.z, 48, animation);
    }

    private @Nullable LivingEntity restore(ServerLevel level, @Nullable CompoundTag saved) {
        if (saved == null) {
            return null;
        }
        try (var problems = new ProblemReporter.ScopedCollector(LOGGER)) {
            var input = TagValueInput.create(problems, level.registryAccess(), saved);
            var entity = EntityType.by(input).flatMap(type -> EntityType.create(type, input, level, EntitySpawnReason.LOAD))
                .orElse(null);
            return problems.isEmpty() && entity instanceof LivingEntity mob ? mob : null;
        } catch (RuntimeException failure) {
            LOGGER.warn("Could not restore a creature in the containment jar at {}", worldPosition, failure);
            return null;
        }
    }

    private boolean findExit(ServerLevel level, LivingEntity entity) {
        for (int step = 0; step <= 2; step++) {
            for (var pos : BlockPos.spiralAround(worldPosition.above(step), 2, Direction.EAST, Direction.SOUTH)) {
                var feet = Vec3.atBottomCenterOf(pos);
                entity.snapTo(feet, entity.getYRot(), entity.getXRot());
                var box = entity.getBoundingBox();
                if (box.minY < level.getMinY() || box.maxY > level.getMaxY()
                    || !level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                    continue;
                }
                var fluid = level.getFluidState(pos);
                if (fluid.is(FluidTags.LAVA) || (entity instanceof WaterAnimal && !fluid.is(FluidTags.WATER))
                    || !level.noCollision(entity, box)
                    || !level.getEntities(entity, box, other -> other instanceof LivingEntity && other.isAlive()).isEmpty()) {
                    continue;
                }
                entity.setDeltaMovement(Vec3.ZERO);
                entity.resetFallDistance();
                entity.setOnGround(false);
                return true;
            }
        }
        return false;
    }

    private enum ReleaseResult {
        PASS, BLOCKED, RELEASED
    }
}
