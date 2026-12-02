package io.github.magicrpg.boss;

import io.github.magicrpg.MagicRpg;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = MagicRpg.ID)
public final class BossDrop {
    private static final String RECOVERY = "magicrpg:boss_drop_recovery";
    private static final String DIMENSION = "magicrpg:boss_drop_dimension";
    private static final AttributeModifier DROP_GRAVITY = new AttributeModifier(
        MagicRpg.id("boss_drop"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final Map<ServerPlayer, BossDrop> ACTIVE = new WeakHashMap<>();
    public static final double POSITION_TOLERANCE = .55;

    private final ServerLevel level;
    private final Vec3 start;
    private final Vec3 motion;
    private final List<Vec3> landings;
    private final Vec3 recovery;
    private final long started;
    private final long deadline;

    private BossDrop(ServerLevel level, Vec3 start, List<Vec3> landings, Vec3 recovery, int ticks, double speed) {
        this.level = level;
        this.start = start;
        this.motion = new Vec3(0, -speed, 0);
        this.landings = List.copyOf(landings);
        this.recovery = recovery;
        started = level.getGameTime();
        deadline = started + ticks;
    }

    static @Nullable BossDrop begin(ServerPlayer player, BossMob boss, Vec3 start, List<Vec3> landings,
                                    Vec3 recovery, int ticks, double speed) {
        if (!(speed > 0 && speed <= .25) || ticks < 1 || ticks > 120 || landings.isEmpty()) {
            throw new IllegalArgumentException("Invalid controlled drop");
        }
        var level = player.level();
        if (isActive(player) || !BossActions.loadedAndInside(level, start, boss.position())
            || !BossActions.loadedAndInside(level, recovery, boss.position())
            || !level.noBlockCollision(player, player.getBoundingBox().move(start.subtract(player.position())))) {
            return null;
        }
        var drop = new BossDrop(level, start, landings, recovery, ticks, speed);
        ACTIVE.put(player, drop);
        player.getPersistentData().store(RECOVERY, Vec3.CODEC, recovery);
        player.getPersistentData().putString(DIMENSION, level.dimension().identifier().toString());
        player.getAttribute(Attributes.GRAVITY).addOrUpdateTransientModifier(DROP_GRAVITY);
        GroundedEffect.apply(player, boss);
        player.stopRiding();
        move(player, start, drop.motion);
        return drop;
    }

    boolean tick(ServerPlayer player, BossMob boss, long now) {
        if (ACTIVE.get(player) != this) {
            return false;
        }
        if (!player.isAlive() || player.isRemoved() || player.level() != level || player.isSpectator()
            || player.isCreative()) {
            recover(player);
            return false;
        }
        if (now >= deadline) {
            complete(player);
            player.hurtServer(level, player.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            if (player.isAlive()) {
                move(player, recovery, Vec3.ZERO);
            }
            return false;
        }

        var expected = start.add(motion.scale(now - started));
        if (!GroundedEffect.blocksFlight(player)) {
            GroundedEffect.apply(player, boss);
        }
        player.stopRiding();
        if (player.onGround() || player.distanceToSqr(expected) > POSITION_TOLERANCE * POSITION_TOLERANCE) {
            move(player, expected, motion);
        } else {
            player.setDeltaMovement(motion);
            player.resetFallDistance();
            player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), motion));
        }
        return true;
    }

    void recover(ServerPlayer player) {
        if (ACTIVE.get(player) != this) {
            return;
        }
        complete(player);
        if (player.isAlive() && !player.isRemoved() && player.level() == level) {
            move(player, recovery, Vec3.ZERO);
        }
    }

    public static boolean isActive(ServerPlayer player) {
        return ACTIVE.containsKey(player);
    }

    public static @Nullable Vec3 findLanding(ServerPlayer player, int radius, Predicate<Vec3> canStand) {
        var drop = ACTIVE.get(player);
        if (drop == null || drop.level != player.level() || drop.level.getGameTime() >= drop.deadline) {
            return null;
        }
        for (var at : drop.landings) {
            if (player.distanceToSqr(at) <= (double) radius * radius && canStand.test(at)
                && ACTIVE.values().stream().noneMatch(other ->
                    other != drop && other.level == drop.level && other.landings.getFirst().equals(at))) {
                return at;
            }
        }
        return null;
    }

    public static void complete(ServerPlayer player) {
        if (ACTIVE.remove(player) != null) {
            player.getAttribute(Attributes.GRAVITY).removeModifier(DROP_GRAVITY.id());
            clearRecovery(player);
        }
    }

    private static void clearRecovery(ServerPlayer player) {
        player.getPersistentData().remove(RECOVERY);
        player.getPersistentData().remove(DIMENSION);
    }

    private static void move(ServerPlayer player, Vec3 position, Vec3 motion) {
        player.connection.teleport(new PositionMoveRotation(position, motion, 0, 0), Relative.ROTATION);
        player.resetFallDistance();
        player.setOnGround(false);
    }

    @SubscribeEvent
    static void preventTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isActive(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void preventTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isActive(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ACTIVE.remove(player) != null) {
            player.getAttribute(Attributes.GRAVITY).removeModifier(DROP_GRAVITY.id());
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        var data = player.getPersistentData();
        var recovery = data.read(RECOVERY, Vec3.CODEC).orElse(null);
        if (recovery != null
            && data.getStringOr(DIMENSION, "").equals(player.level().dimension().identifier().toString())) {
            move(player, recovery, Vec3.ZERO);
        }
        clearRecovery(player);
    }
}
