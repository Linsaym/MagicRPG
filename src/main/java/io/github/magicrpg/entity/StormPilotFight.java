package io.github.magicrpg.entity;

import io.github.magicrpg.BossSounds;
import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.boss.BossAbility;
import io.github.magicrpg.boss.BossAction;
import io.github.magicrpg.boss.BossActions;
import io.github.magicrpg.boss.BossContext;
import io.github.magicrpg.boss.BossEncounter;
import io.github.magicrpg.boss.BossZone;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

public final class StormPilotFight {
    public static final int LINE_CLIP = 1;
    public static final int LINE_LOCK = 6;
    public static final int LINE_CONTACT = 29;
    public static final int LINE_DURATION = 48;
    public static final int SURF_CLIP = 2;
    public static final int SURF_CONTACT = 24;
    public static final int SURF_END = 52;
    public static final int SURF_DURATION = 62;
    public static final int EYE_CLIP = 3;
    public static final int EYE_CONTACT = 64;
    public static final int EYE_DURATION = EYE_CONTACT + 32;

    private static final BossContext.Key<BossZone.Placed> LINE_ZONE = new BossContext.Key<>(BossZone.Placed.class);
    private static final BossContext.Key<BossZone.Placed> EYE_ZONE = new BossContext.Key<>(BossZone.Placed.class);
    private static final BossContext.Key<Fork> FORK_MARKS = new BossContext.Key<>(Fork.class);
    private static final BossZone.Line LANE = new BossZone.Line(StormPilot.ARENA_RADIUS + 1, 2);
    private static final BossZone.Ring OUTER_RING = new BossZone.Ring(4.5, StormPilot.ARENA_RADIUS);
    private static final BossZone.Circle INNER_BURST = new BossZone.Circle(7.5);
    private static final double EYE_SWITCH_DISTANCE = 6;
    private static final BossZone.Circle SURF_SOURCE = new BossZone.Circle(2.5);
    private static final BossZone.Circle FORK_COLUMN = new BossZone.Circle(1.7);
    private static final DustParticleOptions SPRAY = new DustParticleOptions(0x6FE8EE, 1.15F);
    private static final Identifier SHELL = MagicRpg.id("storm_pilot_shell");
    private static final BossActions.Damage<StormPilot> FORK_HIT = magicDamage(20.5F, .4);

    private static final BossAbility<StormPilot> LINE = lightningLane();
    private static final BossAbility<StormPilot> SURF = surf();
    private static final BossAbility<StormPilot> EYE = eyeOfTheStorm();
    private static final BossAbility<StormPilot> FORK = stormFork();
    static final BossEncounter<StormPilot> ENCOUNTER = new BossEncounter<>(context -> context.target().isPresent(),
        StormPilot::isParticipant, List.of(
            new BossEncounter.Phase<>(MagicRpg.id("storm_pilot_storm"),
                context -> context.boss().getHealth() <= context.boss().getMaxHealth() / 2, List.of(FORK, EYE, SURF, LINE)),
            new BossEncounter.Phase<>(MagicRpg.id("storm_pilot_tide"), List.of(FORK, SURF, LINE))));

    private StormPilotFight() {}

    private static BossAbility<StormPilot> stormFork() {
        return BossAbility.<StormPilot>builder(MagicRpg.id("storm_pilot_storm_fork"), LINE_DURATION)
            .animation(LINE_CLIP).priority(35).cooldown(163).attackDamage(FORK_HIT.amount())
            .requires(c -> c.boss().isAwakened())
            .at(0, c -> {
                var pilot = c.boss();
                var target = c.target().orElseThrow();
                var mark = new Vec3(target.getX(), pilot.getY(), target.getZ());
                var side = Vec3.directionFromRotation(0, pilot.aimAt(target) + 90).scale(3.8);
                var centers = List.of(mark, mark.add(side), mark.subtract(side)).stream()
                    .filter(at -> at.distanceToSqr(pilot.position()) <= StormPilot.ARENA_RADIUS * StormPilot.ARENA_RADIUS)
                    .toList();
                c.remember(FORK_MARKS, new Fork(centers));
            })
            .at(0, BossActions.sound(SoundEvents.CONDUIT_ATTACK_TARGET, 1.4F, .77F))
            .during(0, LINE_CONTACT - 1, 3, c -> {
                for (Vec3 point : c.recall(FORK_MARKS).orElseThrow().centers()) {
                    BossActions.<StormPilot>warning(cast -> FORK_COLUMN.at(point, 0, 4), ParticleTypes.WAX_ON, 28).run(c);
                }
            })
            .at(LINE_CONTACT, BossAction.all(
                BossActions.sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.15F, 1.55F),
                StormPilotFight::strikeFork))
            .build();
    }

    private static void strikeFork(BossContext<StormPilot> context) {
        for (Vec3 point : context.recall(FORK_MARKS).orElseThrow().centers()) {
            BossActions.<StormPilot>particleLine(c -> point, c -> point.add(0, 9, 0), ParticleTypes.END_ROD, 22)
                .run(context);
            BossActions.hit(c -> FORK_COLUMN.at(point, 0, 4), FORK_HIT).run(context);
        }
    }

    private record Fork(List<Vec3> centers) {}

    private static BossAbility<StormPilot> lightningLane() {
        Function<BossContext<StormPilot>, BossZone.Placed> zone = c -> c.recall(LINE_ZONE).orElseThrow();
        var damage = magicDamage(17.5F, .45);
        return BossAbility.<StormPilot>builder(MagicRpg.id("storm_pilot_lightning"), LINE_DURATION)
            .priority(10).cooldown(69).attackDamage(damage.amount()).animation(LINE_CLIP)
            .at(0, BossActions.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, .85F, .7F))
            .at(LINE_LOCK, c -> {
                var target = c.target().orElseGet(c.boss()::getTarget);
                if (target == null) {
                    c.interrupt();
                } else {
                    float yaw = c.boss().aimAt(target);
                    c.remember(LINE_ZONE, LANE.at(c.boss().position(), yaw, StormPilot.ARENA_HEIGHT));
                }
            })
            .during(LINE_LOCK, LINE_CONTACT - 1, 3, BossActions.warning(zone, ParticleTypes.ELECTRIC_SPARK, 48))
            .at(LINE_CONTACT, BossActions.warning(zone, ParticleTypes.END_ROD, 64))
            .at(LINE_CONTACT, BossActions.sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1, 1.25F))
            .at(LINE_CONTACT, BossActions.hit(zone, damage))
            .build();
    }

    private static BossAbility<StormPilot> surf() {
        var damage = magicDamage(12.5F, .65);
        return BossAbility.<StormPilot>builder(MagicRpg.id("storm_pilot_surf"), SURF_DURATION)
            .priority(20).cooldown(155).attackDamage(damage.amount()).animation(SURF_CLIP)
            .at(0, BossActions.sound(SoundEvents.CONDUIT_AMBIENT, 1.4F, .8F))
            .during(0, SURF_CONTACT - 1, 4, BossActions.warning(
                c -> SURF_SOURCE.at(c.boss().position(), 0, 1), SPRAY, 24))
            .at(SURF_CONTACT, BossActions.sound(BossSounds.PILOT_SURF_BREAK, 1.7F, 1))
            .during(SURF_CONTACT, SURF_END, 2, BossActions.wave(SURF_CONTACT, SURF_END, StormPilot.ARENA_RADIUS, 1.15,
                .68, c -> c.boss().position(), damage, SPRAY))
            .build();
    }

    private static BossAbility<StormPilot> eyeOfTheStorm() {
        Function<BossContext<StormPilot>, BossZone.Placed> zone =
            c -> c.recall(EYE_ZONE).orElseThrow();
        var warnInner = BossActions.warning(zone, ParticleTypes.FLAME, 80);
        var warnOuter = BossActions.warning(zone, ParticleTypes.SOUL_FIRE_FLAME, 80);
        var damage = magicDamage(22.5F, .35);
        return BossAbility.<StormPilot>builder(MagicRpg.id("storm_pilot_eye"), EYE_DURATION)
            .priority(30).cooldown(180).attackDamage(damage.amount()).animation(EYE_CLIP)
            .at(0, c -> {
                Vec3 origin = c.boss().position();
                double distance = c.target().orElseThrow().position().subtract(origin).horizontalDistanceSqr();
                boolean close = distance < EYE_SWITCH_DISTANCE * EYE_SWITCH_DISTANCE;
                BossZone shape = close ? INNER_BURST : OUTER_RING;
                c.remember(EYE_ZONE, shape.at(origin, 0, StormPilot.ARENA_HEIGHT));
                c.damageMultiplier(SHELL, .25F, EYE_CONTACT, BossContext.Scope.CAST);
                BossActions.<StormPilot>sound(SoundEvents.CONDUIT_ACTIVATE, 1.2F, close ? 1.2F : .65F).run(c);
            })
            .during(0, EYE_CONTACT - 1, 4, c ->
                (zone.apply(c).shape() == INNER_BURST ? warnInner : warnOuter).run(c))
            .during(0, EYE_CONTACT - 1, 6, BossActions.particles(c -> c.boss().position().add(0, 2, 0),
                ParticleTypes.ELECTRIC_SPARK, 12, new Vec3(.85, .7, .7), .07))
            .at(EYE_CONTACT, BossActions.warning(zone, ParticleTypes.ELECTRIC_SPARK, 96))
            .at(EYE_CONTACT, BossActions.sound(SoundEvents.GUARDIAN_ATTACK, 1.5F, .75F))
            .at(EYE_CONTACT, BossActions.hit(zone, damage))
            .at(EYE_CONTACT, c -> c.damageMultiplier(SHELL, 1.5F, EYE_DURATION - EYE_CONTACT, BossContext.Scope.CAST))
            .build();
    }

    private static BossActions.Damage<StormPilot> magicDamage(float amount, double knockback) {
        return new BossActions.Damage<>(boss -> boss.damageSources().indirectMagic(boss, boss), amount, knockback, false);
    }
}
