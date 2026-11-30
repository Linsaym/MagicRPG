package io.github.magicrpg.entity;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.boss.BossAbility;
import io.github.magicrpg.boss.BossAction;
import io.github.magicrpg.boss.BossActions;
import io.github.magicrpg.boss.BossContext;
import io.github.magicrpg.boss.BossEncounter;
import io.github.magicrpg.boss.BossZone;
import io.github.magicrpg.item.AmberBinding;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

public final class MeridianKeeperFight {
    public static final int RAM_CLIP = 1;
    public static final int RAM_LOCK = 8;
    public static final int RAM_CONTACT = 26;
    public static final int RAM_DURATION = 48;
    public static final int LINE_CLIP = 2;
    public static final int LINE_LOCK = 9;
    public static final int LINE_CONTACT = 32;
    public static final int LINE_DURATION = 53;
    public static final int ECLIPSE_CLIP = 3;
    public static final int ECLIPSE_FIRST = 29;
    public static final int ECLIPSE_SECOND = 58;
    public static final int ECLIPSE_DURATION = 84;
    public static final int LAST_HOUR_CLIP = 4;
    public static final int LAST_HOUR_CONTACT = 100;
    public static final int LAST_HOUR_DURATION = 124;

    private static final double STRIKE_HEIGHT = 2.4;
    private static final double RAM_REACH = 5.8;
    private static final BossZone RAM_ARC = new BossZone.Cone(RAM_REACH, 56);
    private static final BossZone SUN_LINE = new BossZone.Line(MeridianKeeper.ARENA_RADIUS, 1.25);
    private static final BossZone ECLIPSE_LINE = new BossZone.Line(MeridianKeeper.ARENA_RADIUS * 2, 1.2);
    private static final BossZone COURTYARD = new BossZone.Circle(MeridianKeeper.ARENA_RADIUS);
    private static final DustParticleOptions LAST_HOUR_DUST = new DustParticleOptions(0xed324e, 1.4F);
    private static final String LAST_HOUR_MESSAGE = "entity.magicrpg.meridian_keeper.last_hour.";
    private static final BossContext.Key<BossZone.Placed> AIMED_ZONE = new BossContext.Key<>(BossZone.Placed.class);
    private static final BossContext.Key<WarnedPlayers> WARNED_PLAYERS = new BossContext.Key<>(WarnedPlayers.class);
    private static final BossActions.Damage<MeridianKeeper> RAM_HIT = new BossActions.Damage<>(
        boss -> boss.damageSources().mobAttack(boss), 16, .65, true);
    private static final BossActions.Damage<MeridianKeeper> LIGHT_HIT = new BossActions.Damage<>(
        boss -> boss.damageSources().indirectMagic(boss, boss), 11, .28, true);
    private static final BossAbility<MeridianKeeper> RAM = ram();
    private static final BossAbility<MeridianKeeper> MERIDIAN = meridian();
    private static final BossAbility<MeridianKeeper> ECLIPSE = eclipse();
    private static final BossAbility<MeridianKeeper> LAST_HOUR = lastHour();

    static final BossEncounter<MeridianKeeper> ENCOUNTER = new BossEncounter<>(
        context -> context.target().isPresent(), MeridianKeeper::isParticipant,
        List.of(new BossEncounter.Phase<>(MagicRpg.id("meridian_keeper_eclipse"),
                context -> context.boss().getHealth() <= context.boss().getMaxHealth() * .5F,
                List.of(ECLIPSE, LAST_HOUR, RAM, MERIDIAN)),
            new BossEncounter.Phase<>(MagicRpg.id("meridian_keeper_day"), List.of(RAM, MERIDIAN))));

    private MeridianKeeperFight() {}

    private static BossAbility<MeridianKeeper> ram() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_ram"), RAM_DURATION)
            .priority(20).cooldown(88).animation(RAM_CLIP)
            .requires(context -> context.target().filter(target -> context.boss().distanceToSqr(target)
                <= RAM_REACH * RAM_REACH).isPresent())
            .at(0, BossActions.sound(SoundEvents.IRON_GOLEM_ATTACK, 1, .55F))
            .at(RAM_LOCK, context -> lockAim(context, RAM_ARC))
            .during(RAM_LOCK, RAM_CONTACT - 1, 3, BossActions.warning(
                MeridianKeeperFight::aimedZone, ParticleTypes.WAX_ON, 40))
            .at(RAM_CONTACT, BossActions.warning(MeridianKeeperFight::aimedZone, ParticleTypes.LAVA, 48))
            .at(RAM_CONTACT, BossActions.sound(SoundEvents.ANVIL_LAND, .9F, .65F))
            .at(RAM_CONTACT, BossActions.hit(MeridianKeeperFight::aimedZone, RAM_HIT))
            .build();
    }

    private static BossAbility<MeridianKeeper> meridian() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_noon"), LINE_DURATION)
            .priority(10).cooldown(110).animation(LINE_CLIP)
            .at(0, BossActions.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, .55F))
            .at(LINE_LOCK, context -> lockAim(context, SUN_LINE))
            .during(LINE_LOCK, LINE_CONTACT - 1, 3, BossActions.warning(
                MeridianKeeperFight::aimedZone, ParticleTypes.FLAME, 44))
            .at(LINE_CONTACT, BossActions.warning(MeridianKeeperFight::aimedZone, ParticleTypes.ELECTRIC_SPARK, 52))
            .at(LINE_CONTACT, BossActions.sound(SoundEvents.GUARDIAN_ATTACK, 1.4F, 1.2F))
            .at(LINE_CONTACT, BossActions.hit(MeridianKeeperFight::aimedZone, LIGHT_HIT))
            .build();
    }

    private static BossAbility<MeridianKeeper> eclipse() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_cross"), ECLIPSE_DURATION)
            .priority(30).cooldown(200).animation(ECLIPSE_CLIP)
            .at(0, BossActions.sound(SoundEvents.CONDUIT_ACTIVATE, 1.2F, .6F))
            .during(0, ECLIPSE_FIRST - 1, 4, warnCross(0, ParticleTypes.FLAME))
            .at(ECLIPSE_FIRST, crossStrike(0, .9F))
            .during(ECLIPSE_FIRST + 1, ECLIPSE_SECOND - 1, 4, warnCross(45, ParticleTypes.SOUL_FIRE_FLAME))
            .at(ECLIPSE_SECOND, crossStrike(45, 1.25F))
            .build();
    }

    private static BossAbility<MeridianKeeper> lastHour() {
        return BossAbility.<MeridianKeeper>builder(MagicRpg.id("meridian_keeper_last_hour"), LAST_HOUR_DURATION)
            .priority(25).cooldown(360).animation(LAST_HOUR_CLIP)
            .requires(context -> !AmberBinding.isBound(context.boss()))
            .at(0, context -> {
                var warned = context.level().players().stream().filter(context::isHostile)
                    .map(ServerPlayer::getUUID).collect(Collectors.toUnmodifiableSet());
                context.remember(WARNED_PLAYERS, new WarnedPlayers(warned));
            })
            .during(0, LAST_HOUR_CONTACT, 1, BossAction.when(context -> AmberBinding.isBound(context.boss()),
                BossAction.all(BossActions.sound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.4F, .7F),
                    context -> notifyLastHour(context, Component.translatable(LAST_HOUR_MESSAGE + "interrupted")),
                    BossContext::interrupt)))
            .during(0, LAST_HOUR_CONTACT - 1, 20, BossAction.all(
                BossActions.sound(SoundEvents.BELL_BLOCK, 1.6F, .65F),
                context -> notifyLastHour(context, Component.translatable(LAST_HOUR_MESSAGE + "countdown",
                    (LAST_HOUR_CONTACT - context.elapsed()) / 20))))
            .during(0, LAST_HOUR_CONTACT - 1, 8, BossActions.warning(
                MeridianKeeperFight::courtyard, LAST_HOUR_DUST, 48))
            .during(0, LAST_HOUR_CONTACT - 1, 4, BossActions.particles(
                context -> context.boss().position().add(0, 1.5, 0),
                LAST_HOUR_DUST, 16, new Vec3(.7, .35, .7), 0))
            .at(LAST_HOUR_CONTACT, BossActions.sound(SoundEvents.WARDEN_SONIC_BOOM, 1.4F, .65F))
            .at(LAST_HOUR_CONTACT, BossActions.warning(MeridianKeeperFight::courtyard, ParticleTypes.GUST, 32))
            .at(LAST_HOUR_CONTACT, MeridianKeeperFight::strikeLastHour)
            .build();
    }

    private static BossZone.Placed courtyard(BossContext<MeridianKeeper> context) {
        return COURTYARD.at(context.boss().position(), 0, STRIKE_HEIGHT);
    }

    private static void notifyLastHour(BossContext<MeridianKeeper> context, Component message) {
        for (var player : warnedParticipants(context)) {
            player.sendOverlayMessage(message);
        }
    }

    private static void strikeLastHour(BossContext<MeridianKeeper> context) {
        for (var player : warnedParticipants(context)) {
            player.kill(context.level());
        }
    }

    private static List<ServerPlayer> warnedParticipants(BossContext<MeridianKeeper> context) {
        var warned = context.recall(WARNED_PLAYERS).orElseThrow();
        return context.level().players().stream()
            .filter(player -> warned.ids().contains(player.getUUID()) && context.isHostile(player))
            .toList();
    }

    private record WarnedPlayers(Set<UUID> ids) {}

    private static void lockAim(BossContext<MeridianKeeper> context, BossZone shape) {
        var keeper = context.boss();
        context.target().ifPresent(keeper::faceTarget);
        context.remember(AIMED_ZONE, shape.at(keeper.position(), keeper.getYRot(), STRIKE_HEIGHT));
    }

    private static BossZone.Placed aimedZone(BossContext<MeridianKeeper> context) {
        return context.recall(AIMED_ZONE).orElseThrow();
    }

    private static BossAction<MeridianKeeper> warnCross(float yaw, ParticleOptions particles) {
        return BossAction.all(
            BossActions.warning(context -> eclipseLine(context, yaw), particles, 48),
            BossActions.warning(context -> eclipseLine(context, yaw + 90), particles, 48));
    }

    private static BossAction<MeridianKeeper> crossStrike(float yaw, float pitch) {
        return BossAction.all(
            warnCross(yaw, ParticleTypes.ELECTRIC_SPARK),
            BossActions.sound(SoundEvents.ANVIL_LAND, .9F, pitch),
            BossActions.hit(context -> eclipseLine(context, yaw), LIGHT_HIT),
            BossActions.hit(context -> eclipseLine(context, yaw + 90), LIGHT_HIT));
    }

    private static BossZone.Placed eclipseLine(BossContext<MeridianKeeper> context, float yaw) {
        var forward = Vec3.directionFromRotation(0, yaw);
        var start = context.boss().position().subtract(forward.scale(MeridianKeeper.ARENA_RADIUS));
        return ECLIPSE_LINE.at(start, yaw, STRIKE_HEIGHT);
    }
}
