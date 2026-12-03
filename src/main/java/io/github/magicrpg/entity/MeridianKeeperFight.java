package io.github.magicrpg.entity;

import io.github.magicrpg.IronWastelands;
import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.boss.BossAbility;
import io.github.magicrpg.boss.BossAction;
import io.github.magicrpg.boss.BossActions;
import io.github.magicrpg.boss.BossContext;
import io.github.magicrpg.boss.BossEncounter;
import io.github.magicrpg.boss.BossZone;
import io.github.magicrpg.item.AmberBinding;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class MeridianKeeperFight {
    private static final double CHARGE_SPEED = 2.5;

    public static final int RAM_CLIP = 1;
    public static final int RAM_LOCK = 8;
    public static final int RAM_CONTACT = 26;
    public static final int RAM_DURATION = 48;
    public static final int LINE_CLIP = 2;
    public static final int LINE_LOCK = 9;
    public static final int LINE_CONTACT = 32;
    public static final int LINE_DURATION = 53;
    public static final int ECLIPSE_CLIP = 3;
    public static final int ECLIPSE_FIRST = 40;
    public static final int ECLIPSE_SECOND = 80;
    public static final int ECLIPSE_DURATION = ECLIPSE_SECOND + 32;
    public static final int LAST_HOUR_CLIP = 4;
    private static final int LAST_HOUR_WARNING = 60;
    public static final int LAST_HOUR_CONTACT = 100;
    public static final int LAST_HOUR_FLIGHT_END = LAST_HOUR_CONTACT
        + (int) Math.ceil(2 * IronWastelands.KEEPER_DASH_RADIUS / CHARGE_SPEED) - 1;
    public static final int LAST_HOUR_DURATION = LAST_HOUR_FLIGHT_END + 21;
    public static final int OPEN_CORE_CLIP = 5;
    public static final int OPEN_CORE_DURATION = 20;

    private static final double STRIKE_HEIGHT = 2.4;
    private static final double RAM_REACH = 5.8;
    private static final BossZone RAM_ARC = new BossZone.Cone(RAM_REACH, 56);
    private static final BossZone AWAKENED_RAM_ARC = new BossZone.Cone(8.7, 56);
    private static final DustParticleOptions LAST_HOUR_DUST = new DustParticleOptions(0xed324e, 1.4F);
    private static final String LAST_HOUR_MESSAGE = "entity.magicrpg.meridian_keeper.last_hour.";
    private static final Identifier CORE_EXPOSURE = MagicRpg.id("meridian_keeper_core_exposure");
    private static final BossContext.Key<BossZone.Placed> AIMED_ZONE = new BossContext.Key<>(BossZone.Placed.class);
    private static final BossContext.Key<ServerPlayer> CHARGE_TARGET = new BossContext.Key<>(ServerPlayer.class);
    private static final BossContext.Key<Boolean> CHARGE_RESOLVED = new BossContext.Key<>(Boolean.class);
    private static final BossActions.Damage<MeridianKeeper> RAM_HIT = new BossActions.Damage<>(
        boss -> boss.damageSources().mobAttack(boss), 20, .65, true);
    private static final BossActions.Damage<MeridianKeeper> LIGHT_HIT = new BossActions.Damage<>(
        boss -> boss.damageSources().indirectMagic(boss, boss), 13.75F, .28, true);
    private static final BossAbility<MeridianKeeper> RAM = ram();
    private static final BossAbility<MeridianKeeper> MERIDIAN = meridian();
    private static final BossAbility<MeridianKeeper> ECLIPSE = eclipse();
    private static final BossAbility<MeridianKeeper> LAST_HOUR = lastHour();
    private static final BossAbility<MeridianKeeper> OPEN_CORE = openCore();
    private static final BossAbility<MeridianKeeper> ORBIT = orbit();

    static final BossEncounter<MeridianKeeper> ENCOUNTER = new BossEncounter<>(
        context -> context.target().isPresent() || context.boss().isCasting(LAST_HOUR), MeridianKeeper::isParticipant,
        List.of(new BossEncounter.Phase<>(MagicRpg.id("meridian_keeper_eclipse"),
                context -> context.boss().getHealth() <= context.boss().getMaxHealth() * .5F,
                List.of(OPEN_CORE, ORBIT, ECLIPSE, LAST_HOUR, RAM, MERIDIAN)),
            new BossEncounter.Phase<>(MagicRpg.id("meridian_keeper_day"), List.of(ORBIT, RAM, MERIDIAN))));

    private MeridianKeeperFight() {}

    private static BossAbility<MeridianKeeper> ram() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_ram"), RAM_DURATION)
            .priority(20).cooldown(88).attackDamage(RAM_HIT.amount()).animation(RAM_CLIP)
            .requires(context -> {
                double reach = ramZone(context.boss()).reach();
                return context.target().filter(target ->
                    context.boss().distanceToSqr(target) <= reach * reach).isPresent();
            })
            .at(0, BossActions.sound(SoundEvents.IRON_GOLEM_ATTACK, 1, .55F))
            .at(RAM_LOCK, context -> lockAim(context, MeridianKeeperFight::ramZone))
            .during(RAM_LOCK, RAM_CONTACT - 1, 3, BossActions.warning(
                MeridianKeeperFight::aimedZone, ParticleTypes.WAX_ON, 40))
            .at(RAM_CONTACT, BossActions.warning(MeridianKeeperFight::aimedZone, ParticleTypes.LAVA, 48))
            .at(RAM_CONTACT, BossActions.sound(SoundEvents.ANVIL_LAND, .9F, .65F))
            .at(RAM_CONTACT, BossActions.hit(MeridianKeeperFight::aimedZone, RAM_HIT))
            .build();
    }

    private static BossZone ramZone(MeridianKeeper keeper) {
        return keeper.isAwakened() ? AWAKENED_RAM_ARC : RAM_ARC;
    }

    private static BossAbility<MeridianKeeper> orbit() {
        Function<BossContext<MeridianKeeper>, BossZone.Placed> outer = c -> {
            var boss = c.boss();
            return new BossZone.Ring(7, boss.arenaRadius()).at(boss.arenaCenter(), 0, MeridianKeeper.ARENA_HEIGHT);
        };
        var inner = new BossZone.Circle(7);
        Function<BossContext<MeridianKeeper>, BossZone.Placed> core = c ->
            inner.at(c.boss().arenaCenter(), 0, MeridianKeeper.ARENA_HEIGHT);
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_solar_orbit"), ECLIPSE_DURATION)
            .animation(ECLIPSE_CLIP).priority(35).cooldown(222).attackDamage(LIGHT_HIT.amount())
            .requires(c -> c.boss().isAwakened())
            .at(0, BossActions.sound(SoundEvents.BELL_BLOCK, 1.5F, .9F))
            .during(0, ECLIPSE_FIRST - 1, 4, BossActions.warning(outer, ParticleTypes.WAX_ON, 88))
            .at(ECLIPSE_FIRST, BossAction.all(
                BossActions.warning(outer, ParticleTypes.FLAME, 88),
                BossActions.sound(SoundEvents.ANVIL_LAND, 1.1F, .82F),
                BossActions.hit(outer, LIGHT_HIT)))
            .during(ECLIPSE_FIRST + 1, ECLIPSE_SECOND - 1, 4, BossActions.warning(core, ParticleTypes.FLAME, 68))
            .at(ECLIPSE_SECOND, BossAction.all(
                BossActions.warning(core, ParticleTypes.END_ROD, 76),
                BossActions.sound(SoundEvents.GUARDIAN_ATTACK, 1.5F, 1.15F),
                BossActions.hit(core, LIGHT_HIT)))
            .build();
    }

    private static BossAbility<MeridianKeeper> meridian() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_noon"), LINE_DURATION)
            .priority(10).cooldown(110).attackDamage(LIGHT_HIT.amount()).animation(LINE_CLIP)
            .at(0, BossActions.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, .55F))
            .at(LINE_LOCK, context -> lockAim(context, keeper -> new BossZone.Line(Math.clamp(
                distanceToRim(keeper, Vec3.directionFromRotation(0, keeper.getYRot()), keeper.arenaRadius()),
                1, BossZone.MAX_REACH - 1), 1.25)))
            .during(LINE_LOCK, LINE_CONTACT - 1, 3, BossActions.warning(
                MeridianKeeperFight::aimedZone, ParticleTypes.FLAME, 44))
            .at(LINE_CONTACT, BossActions.warning(MeridianKeeperFight::aimedZone, ParticleTypes.ELECTRIC_SPARK, 52))
            .at(LINE_CONTACT, BossActions.sound(SoundEvents.GUARDIAN_ATTACK, 1.4F, 1.2F))
            .at(LINE_CONTACT, BossActions.hit(MeridianKeeperFight::aimedZone, LIGHT_HIT))
            .build();
    }

    private static BossAbility<MeridianKeeper> eclipse() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_cross"), ECLIPSE_DURATION)
            .priority(30).cooldown(200).attackDamage(LIGHT_HIT.amount()).animation(ECLIPSE_CLIP)
            .at(0, BossActions.sound(SoundEvents.CONDUIT_ACTIVATE, 1.2F, .6F))
            .during(0, ECLIPSE_FIRST - 1, 4, eclipseSectors(22.5F, ParticleTypes.FLAME, false))
            .at(ECLIPSE_FIRST, BossActions.sound(SoundEvents.ANVIL_LAND, .9F, .9F))
            .at(ECLIPSE_FIRST, eclipseSectors(22.5F, ParticleTypes.ELECTRIC_SPARK, true))
            .during(ECLIPSE_FIRST + 1, ECLIPSE_SECOND - 1, 4,
                eclipseSectors(67.5F, ParticleTypes.SOUL_FIRE_FLAME, false))
            .at(ECLIPSE_SECOND, BossActions.sound(SoundEvents.ANVIL_LAND, .9F, 1.25F))
            .at(ECLIPSE_SECOND, eclipseSectors(67.5F, ParticleTypes.ELECTRIC_SPARK, true))
            .at(ECLIPSE_SECOND, context -> context.damageMultiplier(CORE_EXPOSURE, 1.35F,
                ECLIPSE_DURATION - ECLIPSE_SECOND, BossContext.Scope.CAST))
            .during(ECLIPSE_SECOND + 1, ECLIPSE_DURATION - 1, 5, coreSparks())
            .build();
    }

    private static BossAbility<MeridianKeeper> lastHour() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_last_hour"), LAST_HOUR_DURATION)
            .priority(25).cooldown(360).animation(LAST_HOUR_CLIP)
            .specialAttack(Component.translatable("gui.magicrpg.tuning_wand.last_hour_damage"))
            .requires(context -> context.target().isPresent() && !AmberBinding.isBound(context.boss()))
            .at(0, context -> context.remember(CHARGE_TARGET, (ServerPlayer) context.target().orElseThrow()))
            .during(0, LAST_HOUR_CONTACT, 1, BossAction.when(context -> AmberBinding.isBound(context.boss()), context -> {
                context.boss().markChargeInterrupted(context.level().getGameTime());
                context.interrupt();
            }))
            .during(0, LAST_HOUR_CONTACT - 1, 1, context -> {
                var target = context.recall(CHARGE_TARGET).orElseThrow();
                if (canChase(context, target)) {
                    var keeper = context.boss();
                    keeper.facePosition(keeper.chargeDestination(target.position()));
                } else {
                    context.interrupt();
                }
            })
            .during(0, LAST_HOUR_CONTACT - 1, 20, BossAction.all(
                BossActions.sound(SoundEvents.BELL_BLOCK, 1.6F, .65F),
                context -> context.recall(CHARGE_TARGET).orElseThrow().sendOverlayMessage(
                    Component.translatable(LAST_HOUR_MESSAGE + "countdown",
                        (LAST_HOUR_CONTACT - context.elapsed()) / 20))))
            .during(LAST_HOUR_WARNING, LAST_HOUR_CONTACT - 1, 4, BossActions.warning(
                MeridianKeeperFight::chargeLane, LAST_HOUR_DUST, 72))
            .during(0, LAST_HOUR_CONTACT - 1, 5, BossActions.particles(
                context -> context.boss().position().add(0, 1.5, 0),
                LAST_HOUR_DUST, 16, new Vec3(.7, .35, .7), 0))
            .at(LAST_HOUR_CONTACT, BossActions.sound(SoundEvents.WARDEN_SONIC_BOOM, 1.4F, .65F))
            .during(LAST_HOUR_CONTACT, LAST_HOUR_FLIGHT_END, 1, MeridianKeeperFight::chaseChargeTarget)
            .during(LAST_HOUR_CONTACT, LAST_HOUR_FLIGHT_END, 2, BossActions.particles(
                context -> context.boss().position().add(0, 1.5, 0),
                ParticleTypes.ELECTRIC_SPARK, 12, new Vec3(.9, .6, .9), .03))
            .build();
    }

    private static BossAbility<MeridianKeeper> openCore() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_open_core"), OPEN_CORE_DURATION)
            .priority(40).animation(OPEN_CORE_CLIP)
            .requires(context -> context.boss().chargeInterruptedLastTick(context.level().getGameTime()))
            .at(0, BossActions.sound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.4F, .7F))
            .at(0, context -> notifyLastHour(context, Component.translatable(LAST_HOUR_MESSAGE + "interrupted")))
            .at(0, context -> context.damageMultiplier(CORE_EXPOSURE, 1.5F, OPEN_CORE_DURATION, BossContext.Scope.CAST))
            .during(0, OPEN_CORE_DURATION - 1, 5, coreSparks())
            .build();
    }

    private static BossAction<MeridianKeeper> coreSparks() {
        return BossActions.particles(context -> {
            var keeper = context.boss();
            return keeper.position().add(0, 2.85, 0).add(Vec3.directionFromRotation(0, keeper.getYRot()).scale(.85));
        }, ParticleTypes.ELECTRIC_SPARK, 16, new Vec3(.22, .26, .22), .04);
    }

    private static BossZone.Placed chargeLane(BossContext<MeridianKeeper> context) {
        var keeper = context.boss();
        var target = context.recall(CHARGE_TARGET).orElseThrow();
        double distance = keeper.chargeDestination(target.position()).distanceTo(keeper.position());
        var lane = new BossZone.Line(Math.max(1, distance), keeper.getBbWidth() * .5);
        return lane.at(keeper.position(), keeper.getYRot(), STRIKE_HEIGHT);
    }

    private static boolean canChase(BossContext<MeridianKeeper> context, ServerPlayer target) {
        return target.isAlive() && target.level() == context.level() && !target.isChangingDimension()
            && !target.isCreative() && !target.isSpectator() && !context.boss().isAlliedTo(target);
    }

    private static void chaseChargeTarget(BossContext<MeridianKeeper> context) {
        var target = context.recall(CHARGE_TARGET).orElseThrow();
        if (context.recall(CHARGE_RESOLVED).isPresent() || !canChase(context, target)) {
            return;
        }
        var keeper = context.boss();
        var destination = keeper.chargeDestination(target.position());
        keeper.facePosition(destination);
        var offset = destination.subtract(keeper.position());
        double distance = offset.horizontalDistance();
        if (distance > 1.0E-6 && !keeper.isPassenger() && !keeper.isVehicle()
            && !keeper.getBoundingBox().intersects(target.getBoundingBox())) {
            var step = offset.scale(Math.min(1, CHARGE_SPEED / distance));
            var swept = keeper.getBoundingBox().expandTowards(step);
            var min = BlockPos.containing(swept.minX, swept.minY, swept.minZ);
            var max = BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ);
            if (context.level().getWorldBorder().isWithinBounds(swept) && context.level().hasChunksAt(min, max)) {
                keeper.move(MoverType.SELF, step);
            }
        }
        // Resolve the locked hit even if elevation, the rim or an obstacle prevents physical contact.
        if (keeper.getBoundingBox().intersects(target.getBoundingBox()) || context.elapsed() == LAST_HOUR_FLIGHT_END) {
            context.remember(CHARGE_RESOLVED, true);
            breakRaisedShield(target);
            var damage = context.attackDamage();
            if (damage.isEmpty()) {
                target.kill(context.level());
            } else if (damage.get() > 0) {
                target.hurtServer(context.level(), keeper.damageSources().mobAttack(keeper), damage.get());
            }
        }
    }

    private static void breakRaisedShield(ServerPlayer player) {
        var shield = player.getUseItem();
        if (shield.is(Items.SHIELD)) {
            var hand = player.getUsedItemHand();
            var broken = shield.copy();
            shield.shrink(1);
            player.onEquippedItemBroken(broken, hand.asEquipmentSlot());
            EventHooks.onPlayerDestroyItem(player, broken, hand);
            player.stopUsingItem();
        }
    }

    private static double distanceToRim(MeridianKeeper keeper, Vec3 forward, double radius) {
        var offset = keeper.position().subtract(keeper.arenaCenter());
        double along = offset.x * forward.x + offset.z * forward.z;
        return Math.max(0, Math.sqrt(Math.max(0, along * along + radius * radius - offset.horizontalDistanceSqr())) - along);
    }

    private static void notifyLastHour(BossContext<MeridianKeeper> context, Component message) {
        for (var player : context.level().players()) {
            if (context.isHostile(player)) {
                player.sendOverlayMessage(message);
            }
        }
    }

    private static void lockAim(BossContext<MeridianKeeper> context, Function<MeridianKeeper, BossZone> shape) {
        var keeper = context.boss();
        context.target().ifPresent(keeper::faceTarget);
        context.remember(AIMED_ZONE, shape.apply(keeper).at(keeper.position(), keeper.getYRot(), STRIKE_HEIGHT));
    }

    private static BossZone.Placed aimedZone(BossContext<MeridianKeeper> context) {
        return context.recall(AIMED_ZONE).orElseThrow();
    }

    private static BossAction<MeridianKeeper> eclipseSectors(float firstYaw, ParticleOptions particles, boolean strike) {
        return context -> {
            var keeper = context.boss();
            Vec3 center = keeper.arenaCenter();
            var shape = new BossZone.Cone(keeper.arenaRadius(), 23);
            for (float yaw = firstYaw; yaw < 360 && context.isCasting(); yaw += 90) {
                var zone = shape.at(center, yaw, MeridianKeeper.ARENA_HEIGHT);
                BossActions.<MeridianKeeper>warning(c -> zone, particles, 24).run(context);
                if (strike) {
                    BossActions.hit(c -> zone, LIGHT_HIT).run(context);
                }
            }
        };
    }
}
