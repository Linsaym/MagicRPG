package io.github.magicrpg.entity;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.boss.BossAbility;
import io.github.magicrpg.boss.BossAction;
import io.github.magicrpg.boss.BossActions;
import io.github.magicrpg.boss.BossContext;
import io.github.magicrpg.boss.BossEncounter;
import io.github.magicrpg.boss.BossZone;
import io.github.magicrpg.world.RiftVaultArena;
import io.github.magicrpg.world.RiftVaultArena.FloorPatch;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class RiftWeaverFight {
    public static final int LASH_CLIP = 1;
    public static final int LASH_CONTACT = 23;
    public static final int LASH_END = 43;
    public static final int SPLINTER_CLIP = 2;
    public static final int SPLINTER_CONTACT = 31;
    public static final int SPLINTER_END = 51;
    public static final int COLLAPSE_CLIP = 3;
    public static final int COLLAPSE_CONTACT = 0;
    public static final int COLLAPSE_RECOVERY = COLLAPSE_CONTACT + 14;
    private static final int FLOOR_OPEN_TICKS = 80;
    private static final int COLLAPSE_END = COLLAPSE_CONTACT + FLOOR_OPEN_TICKS;
    private static final int REPOSITION_INTERVAL = 10 * 20;
    private static final int RUSH_END = 39;
    private static final double RUSH_SPEED = .85;
    private static final double RUSH_MIN_DISTANCE_SQR = 10 * 10;
    private static final double RUSH_TARGET_CLEARANCE_SQR = 8 * 8;

    private static final int LASH_REACH = 16;
    private static final BossZone LASH = new BossZone.Line(LASH_REACH, .85);
    private static final double SPLINTER_HALF_WIDTH = 2.6;
    private static final BossContext.Key<BossZone.Placed> AIM = new BossContext.Key<>(BossZone.Placed.class);
    private static final BossContext.Key<FloorPatch> FLOOR = new BossContext.Key<>(FloorPatch.class);
    private static final BossContext.Key<Vec3> RUSH_DESTINATION = new BossContext.Key<>(Vec3.class);
    private static final DustParticleOptions THREAD = new DustParticleOptions(0x45eddb, 1.1F);
    private static final DustParticleOptions COPPER = new DustParticleOptions(0xe2a266, 1.05F);
    private static final BossActions.Damage<RiftWeaver> CUT = new BossActions.Damage<>(
        boss -> boss.damageSources().mobAttack(boss), 15, .55, false);
    private static final BossActions.Damage<RiftWeaver> BURST = new BossActions.Damage<>(
        boss -> boss.damageSources().indirectMagic(boss, boss), 12.5F, .35, false);

    static final BossAbility<RiftWeaver> RUSH = rush();
    static final BossEncounter<RiftWeaver> ENCOUNTER = new BossEncounter<>(
        context -> context.target().isPresent() || context.boss().isCollapsing() || context.boss().isRushing(),
        RiftWeaver::canHit, List.of(new BossEncounter.Phase<>(MagicRpg.id("rift_weaver_vault"),
            List.of(RUSH, collapse(), splinter(), lash()))));

    private RiftWeaverFight() {}

    private static BossAbility<RiftWeaver> rush() {
        return BossAbility.<RiftWeaver>builder(MagicRpg.id("rift_weaver_rush"), RUSH_END)
            .priority(40).phaseInterval(REPOSITION_INTERVAL).attackDamage(12.5F)
            .requires(context -> context.boss().inArena() && context.target().isPresent())
            .at(0, context -> {
                var boss = context.boss();
                var destination = rushDestination(boss.position(), context.target().orElseThrow().position());
                if (destination == null) {
                    context.interrupt();
                    return;
                }
                context.remember(RUSH_DESTINATION, destination);
                boss.faceTowards(destination);
            })
            .during(0, RUSH_END, 1, BossActions.charge(
                context -> context.recall(RUSH_DESTINATION).orElseThrow(), RUSH_SPEED,
                (context, target) -> {
                    float damage = context.attackDamage().orElseThrow();
                    if (damage > 0) {
                        target.hurtServer(context.level(), context.boss().damageSources().mobAttack(context.boss()), damage);
                    }
                }))
            .build();
    }

    private static @Nullable Vec3 rushDestination(Vec3 start, Vec3 target) {
        Vec3 best = null;
        double bestApproach = Double.POSITIVE_INFINITY;
        var toTarget = target.subtract(start).multiply(1, 0, 1);
        for (var spot : RiftVaultArena.rushSpots()) {
            var end = new Vec3(spot.x, start.y, spot.z);
            var route = end.subtract(start);
            double distanceSqr = route.horizontalDistanceSqr();
            if (distanceSqr < RUSH_MIN_DISTANCE_SQR || end.subtract(target).horizontalDistanceSqr()
                < RUSH_TARGET_CLEARANCE_SQR) {
                continue;
            }

            // Prefer a crossing that comes close to the target and ends out of reach.
            double along = Mth.clamp(toTarget.dot(route) / distanceSqr, 0, 1);
            double approach = route.scale(along).distanceToSqr(toTarget);
            if (approach < bestApproach) {
                best = end;
                bestApproach = approach;
            }
        }
        return best;
    }

    private static boolean finishesBeforeRush(BossContext<RiftWeaver> context, int duration) {
        // The current cast still owns its final tick.
        int interval = context.attackInterval(RUSH);
        return !context.boss().inArena() || interval <= duration || context.phaseTicks() % interval + duration < interval;
    }

    private static BossAbility<RiftWeaver> lash() {
        return BossAbility.<RiftWeaver>builder(MagicRpg.id("rift_weaver_lash"), LASH_END)
            .priority(10).cooldown(86).attackDamage(CUT.amount()).animation(LASH_CLIP)
            .requires(context -> finishesBeforeRush(context, LASH_END) && context.target().filter(target -> target.position().subtract(context.boss().position())
                .horizontalDistanceSqr() <= LASH_REACH * LASH_REACH).isPresent())
            .at(0, context -> {
                var boss = context.boss();
                float yaw = boss.faceTowards(context.target().orElseThrow().position());
                context.remember(AIM, LASH.at(boss.position(), yaw, 3));
            })
            .at(0, BossActions.sound(SoundEvents.COPPER_HIT, 1.5F, .65F))
            .during(0, LASH_CONTACT - 1, 4, BossActions.warning(RiftWeaverFight::aimed, THREAD, 44))
            .at(LASH_CONTACT, BossAction.all(
                BossActions.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, .62F),
                BossActions.warning(RiftWeaverFight::aimed, ParticleTypes.ELECTRIC_SPARK, 64),
                BossActions.hit(RiftWeaverFight::aimed, CUT)))
            .build();
    }

    private static BossAbility<RiftWeaver> splinter() {
        return BossAbility.<RiftWeaver>builder(MagicRpg.id("rift_weaver_splinter"), SPLINTER_END)
            .priority(20).cooldown(130).attackDamage(BURST.amount()).animation(SPLINTER_CLIP)
            .requires(context -> finishesBeforeRush(context, SPLINTER_END))
            .at(0, context -> {
                var boss = context.boss();
                var feet = context.target().orElseThrow().position();
                boss.faceTowards(feet);
                double distance = feet.subtract(boss.position()).horizontalDistance();
                var ring = new BossZone.Ring(Math.max(0, distance - SPLINTER_HALF_WIDTH),
                    distance + SPLINTER_HALF_WIDTH);
                context.remember(AIM, ring.at(boss.position(), 0, 2.9));
            })
            .at(0, BossActions.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .72F))
            .during(0, SPLINTER_CONTACT - 1, 4, BossActions.warning(RiftWeaverFight::aimed, COPPER, 80))
            .at(SPLINTER_CONTACT, BossAction.all(
                BossActions.sound(SoundEvents.DEEPSLATE_BREAK, 1.3F, .75F),
                BossActions.warning(RiftWeaverFight::aimed, ParticleTypes.WAX_OFF, 80),
                BossActions.hit(RiftWeaverFight::aimed, BURST)))
            .build();
    }

    private static BossAbility<RiftWeaver> collapse() {
        return BossAbility.<RiftWeaver>builder(MagicRpg.id("rift_weaver_collapse"), COLLAPSE_END)
            .priority(30).cooldown(230).animation(COLLAPSE_CLIP)
            .specialAttack(Component.translatable("gui.magicrpg.tuning_wand.collapse_damage"))
            .requires(RiftWeaverFight::canCollapse)
            .at(COLLAPSE_CONTACT, RiftWeaverFight::collapseFloor)
            .at(COLLAPSE_CONTACT, BossAction.all(
                BossActions.sound(SoundEvents.DEEPSLATE_BREAK, 2.4F, .46F),
                BossActions.particles(context -> context.recall(FLOOR).orElseThrow().center(),
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()),
                    64, new Vec3(3.2, .15, 3.2), .17)))
            .during(COLLAPSE_CONTACT + 1, COLLAPSE_END, 1, RiftWeaverFight::rememberCollapseDamage)
            .at(COLLAPSE_END, BossActions.sound(SoundEvents.DEEPSLATE_PLACE, 2, .65F))
            .build();
    }

    private static boolean canCollapse(BossContext<RiftWeaver> context) {
        return context.boss().inArena() && context.phaseTicks() >= 65 && finishesBeforeRush(context, COLLAPSE_END)
            && context.target().filter(target -> RiftVaultArena.floorUnder(target.position())
                .covers(target.getBoundingBox())).isPresent();
    }

    private static void collapseFloor(BossContext<RiftWeaver> context) {
        var target = context.target().orElseThrow();
        var patch = RiftVaultArena.floorUnder(target.position());
        if (!context.removeFloor(patch.tiles(), RiftVaultArena::isFloor, FLOOR_OPEN_TICKS)) {
            context.interrupt();
            return;
        }
        context.remember(FLOOR, patch);
        context.boss().faceTowards(patch.center());

        var message = Component.translatable("entity.magicrpg.rift_weaver.collapse",
            Component.keybind("key.magicrpg.landing_amulet"));
        for (var player : context.level().players()) {
            if (RiftVaultArena.isOnDeck(player.position()) && context.isHostile(player)
                && patch.covers(player.getBoundingBox())) {
                player.sendOverlayMessage(message);
            }
        }
    }

    private static BossZone.Placed aimed(BossContext<RiftWeaver> context) {
        return context.recall(AIM).orElseThrow();
    }

    private static void rememberCollapseDamage(BossContext<RiftWeaver> context) {
        var amount = context.attackDamage();
        if (amount.isEmpty()) {
            return;
        }
        var patch = context.recall(FLOOR).orElseThrow();
        for (var player : context.level().players()) {
            if (RiftVaultArena.isInShaft(player.position()) && context.isHostile(player)
                && patch.covers(player.getBoundingBox())) {
                RiftVaultArena.rememberCollapseDamage(player, amount.get());
            }
        }
    }
}
