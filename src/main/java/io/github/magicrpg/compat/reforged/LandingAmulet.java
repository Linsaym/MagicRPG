package io.github.magicrpg.compat.reforged;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.boss.BossDrop;
import io.github.magicrpg.item.AmberBinding;
import io.github.magicrpg.world.RiftVaultArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import thaumcraft.platform.Bauble;
import thaumcraft.platform.BaubleType;
import thaumcraft.platform.Baubles;

public final class LandingAmulet extends Item implements Bauble {
    public static final int RADIUS = 12;

    public LandingAmulet(Properties properties) {
        super(properties);
    }

    @Override
    public BaubleType getBaubleType(ItemStack stack) {
        return BaubleType.AMULET;
    }

    public static void activate(ServerPlayer player) {
        boolean dropping = BossDrop.isActive(player);
        if (!player.isAlive() || player.isSpectator() || player.isChangingDimension()
            || !dropping && (player.onGround() || player.isPassenger() || player.isSleeping() || player.onClimbable()
                || player.isInWater() || player.isInLava() || player.isInFluidType() || AmberBinding.isBound(player))
            || !Baubles.isEquipped(player, MagicRpg.LANDING_AMULET.get())) {
            return;
        }

        var destination = dropping ? BossDrop.findLanding(player, RADIUS, at -> canLandAt(player, at)) : findLanding(player);
        if (destination == null) {
            player.sendOverlayMessage(Component.translatable("item.magicrpg.landing_amulet.no_landing", RADIUS));
            return;
        }

        if (player.isFallFlying()) {
            player.stopFallFlying();
        }
        BossDrop.complete(player);
        RiftVaultArena.clearCollapseFall(player);
        player.connection.teleport(new PositionMoveRotation(destination, Vec3.ZERO, 0, 0), Relative.ROTATION);
        player.resetFallDistance();
        player.setOnGround(true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
            SoundSource.PLAYERS, 0.5F, 1.3F);
    }

    public static boolean canLandAt(ServerPlayer player, Vec3 destination) {
        return canLand(player.level(), player, player.getLocalBoundsForPose(Pose.STANDING).move(destination));
    }

    private static @Nullable Vec3 findLanding(ServerPlayer player) {
        var level = player.level();
        var origin = player.position();
        var center = player.blockPosition();
        var standing = player.getLocalBoundsForPose(Pose.STANDING);
        // A supporting block can be one block below the search radius at the player's feet.
        var min = center.offset(-RADIUS, -RADIUS - 1, -RADIUS);
        var max = center.offset(RADIUS, RADIUS, RADIUS);
        Vec3 nearest = null;
        double nearestDistance = RADIUS * RADIUS;

        for (var floor : BlockPos.betweenClosed(min, max)) {
            double x = floor.getX() + 0.5;
            double z = floor.getZ() + 0.5;
            if (Mth.square(x - origin.x) + Mth.square(z - origin.z) > nearestDistance || !level.isLoaded(floor)) {
                continue;
            }

            var state = level.getBlockState(floor);
            if (state.isAir() || !isSafeBlock(player, state)) {
                continue;
            }
            var floorShape = DismountHelper.nonClimbableShape(level, floor);
            if (!floorShape.isEmpty()) {
                var destination = new Vec3(x, floor.getY() + floorShape.max(Direction.Axis.Y), z);
                double distance = origin.distanceToSqr(destination);
                if (distance <= nearestDistance && canLand(level, player, standing.move(destination))) {
                    nearest = destination;
                    nearestDistance = distance;
                }
            }
        }
        return nearest;
    }

    private static boolean canLand(ServerLevel level, ServerPlayer player, AABB bounds) {
        if (!level.getWorldBorder().isWithinBounds(bounds)
            || !level.hasChunksAt(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
                BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ))
            || !level.noCollision(player, bounds)) {
            return false;
        }
        for (var pos : BlockPos.betweenClosed(bounds)) {
            if (!isSafeBlock(player, level.getBlockState(pos))) {
                return false;
            }
        }
        if (!level.getEntities(player, bounds, entity -> entity instanceof LivingEntity && entity.isAlive()
            && !entity.isSpectator()).isEmpty()) {
            return false;
        }

        // Check the actual footprint so that a collision shape off to the side cannot count as a floor.
        var feet = new AABB(bounds.minX, bounds.minY - 1.0E-6, bounds.minZ, bounds.maxX, bounds.minY, bounds.maxZ);
        var support = level.findSupportingBlock(player, feet).orElse(null);
        return support != null && isSafeBlock(player, level.getBlockState(support));
    }

    private static boolean isSafeBlock(ServerPlayer player, BlockState state) {
        return state.getFluidState().isEmpty() && !player.getType().isBlockDangerous(state)
            && !state.is(BlockTags.PORTALS) && !(state.getBlock() instanceof Portal);
    }
}
