package io.github.magicrpg.entity;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.boss.BossAbility;
import io.github.magicrpg.boss.BossAction;
import io.github.magicrpg.boss.BossActions;
import io.github.magicrpg.boss.BossContext;
import io.github.magicrpg.boss.BossEncounter;
import io.github.magicrpg.boss.BossZone;
import io.github.magicrpg.world.RiftVaultArena;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class RiftWeaverFight {
    public static final int LASH_CLIP = 1;
    public static final int LASH_CONTACT = 23;
    public static final int LASH_END = 43;
    public static final int SPLINTER_CLIP = 2;
    public static final int SPLINTER_CONTACT = 31;
    public static final int SPLINTER_END = 51;
    public static final int COLLAPSE_CLIP = 3;
    public static final int COLLAPSE_CONTACT = 36;
    public static final int RESCUE_TICKS = 60;
    public static final int COLLAPSE_END = COLLAPSE_CONTACT + RESCUE_TICKS + 18;

    private static final BossZone LASH = new BossZone.Line(16, .85);
    private static final BossZone SPLINTER = new BossZone.Circle(2.6);
    private static final BossContext.Key<BossZone.Placed> AIM = new BossContext.Key<>(BossZone.Placed.class);
    private static final DustParticleOptions THREAD = new DustParticleOptions(0x45eddb, 1.1F);
    private static final DustParticleOptions COPPER = new DustParticleOptions(0xe2a266, 1.05F);
    private static final BossActions.Damage<RiftWeaver> CUT = new BossActions.Damage<>(
        boss -> boss.damageSources().mobAttack(boss), 12, .55, false);
    private static final BossActions.Damage<RiftWeaver> BURST = new BossActions.Damage<>(
        boss -> boss.damageSources().indirectMagic(boss, boss), 10, .35, false);

    static final BossEncounter<RiftWeaver> ENCOUNTER = new BossEncounter<>(
        context -> context.target().isPresent(), RiftWeaver::isParticipant,
        List.of(new BossEncounter.Phase<>(MagicRpg.id("rift_weaver_vault"), List.of(collapse(), splinter(), lash()))));

    private RiftWeaverFight() {}

    private static BossAbility<RiftWeaver> lash() {
        return BossAbility.<RiftWeaver>builder(MagicRpg.id("rift_weaver_lash"), LASH_END)
            .priority(10).cooldown(86).animation(LASH_CLIP)
            .at(0, context -> {
                var boss = context.boss();
                var target = context.target().orElseThrow();
                var offset = target.position().subtract(boss.position());
                float yaw = (float) (Mth.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90;
                var feet = new Vec3(boss.getX(), boss.atPost() ? RiftVaultArena.SURFACE.y : boss.getY(), boss.getZ());
                context.remember(AIM, LASH.at(feet, yaw, 3));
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
            .priority(20).cooldown(130).animation(SPLINTER_CLIP)
            .at(0, context -> {
                var feet = context.target().orElseThrow().position();
                if (context.boss().atPost()) {
                    feet = new Vec3(feet.x, RiftVaultArena.SURFACE.y, feet.z);
                }
                context.remember(AIM, SPLINTER.at(feet, 0, 2.9));
            })
            .at(0, BossActions.sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .72F))
            .during(0, SPLINTER_CONTACT - 1, 4, BossActions.warning(RiftWeaverFight::aimed, COPPER, 36))
            .at(SPLINTER_CONTACT, BossAction.all(
                BossActions.sound(SoundEvents.DEEPSLATE_BREAK, 1.3F, .75F),
                BossActions.warning(RiftWeaverFight::aimed, ParticleTypes.WAX_OFF, 48),
                BossActions.hit(RiftWeaverFight::aimed, BURST)))
            .build();
    }

    private static BossAbility<RiftWeaver> collapse() {
        return BossAbility.<RiftWeaver>builder(MagicRpg.id("rift_weaver_collapse"), COLLAPSE_END)
            .priority(30).cooldown(230).animation(COLLAPSE_CLIP)
            .requires(context -> context.boss().atPost() && context.phaseTicks() >= 65)
            .at(0, context -> {
                if (!RiftVaultArena.closeGate(context, COLLAPSE_END + 1)) {
                    context.interrupt();
                    return;
                }
                var message = Component.translatable("entity.magicrpg.rift_weaver.collapse");
                for (var player : context.level().players()) {
                    if (context.isHostile(player)) {
                        player.sendOverlayMessage(message);
                    }
                }
            })
            .at(0, BossActions.sound(SoundEvents.CHAIN_BREAK, 2, .6F))
            .during(0, COLLAPSE_CONTACT - 1, 3, seamThreads())
            .at(COLLAPSE_CONTACT, context -> {
                if (!RiftVaultArena.collapse(context, RESCUE_TICKS, COLLAPSE_END - COLLAPSE_CONTACT + 1)) {
                    context.interrupt();
                    return;
                }
                context.damageMultiplier(MagicRpg.id("rift_weaver_braced"), 0, RESCUE_TICKS, BossContext.Scope.CAST);
            })
            .at(COLLAPSE_CONTACT, BossAction.all(
                BossActions.sound(SoundEvents.DEEPSLATE_BREAK, 2.4F, .46F),
                BossActions.particles(context -> RiftVaultArena.SURFACE,
                    new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()),
                    56, new Vec3(3.6, .08, 3.6), .15),
                snapThread(-1), snapThread(1)))
            .during(COLLAPSE_CONTACT + 5, COLLAPSE_CONTACT + RESCUE_TICKS - 1, 5, RiftVaultArena::keepRescueOpen)
            .at(COLLAPSE_CONTACT + RESCUE_TICKS, BossActions.sound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.7F, .6F))
            .build();
    }

    private static BossZone.Placed aimed(BossContext<RiftWeaver> context) {
        return context.recall(AIM).orElseThrow();
    }

    private static BossAction<RiftWeaver> seamThreads() {
        return BossAction.all(thread(-1), thread(1));
    }

    private static BossAction<RiftWeaver> thread(int side) {
        var perchSocket = socket(side, -1);
        var gateSocket = socket(-side, 1);
        var northSeam = RiftVaultArena.SURFACE.add(side * 3, .16, -3);
        var southSeam = RiftVaultArena.SURFACE.add(-side * 3, .16, 3);
        return BossAction.all(
            BossActions.particleLine(context -> context.boss().position().add(side * 2.05, .8, 2.1),
                context -> perchSocket, THREAD, 12),
            BossActions.particleLine(context -> perchSocket, context -> northSeam, THREAD, 5),
            BossActions.particleLine(context -> northSeam, context -> southSeam, THREAD, 24),
            BossActions.particleLine(context -> southSeam, context -> gateSocket, THREAD, 5));
    }

    private static BossAction<RiftWeaver> snapThread(int side) {
        var perchSocket = socket(side, -1);
        var gateSocket = socket(-side, 1);
        var spread = new Vec3(.22, .2, .22);
        return BossAction.all(
            BossActions.particles(context -> perchSocket, ParticleTypes.ELECTRIC_SPARK, 8, spread, .12),
            BossActions.particles(context -> gateSocket, ParticleTypes.ELECTRIC_SPARK, 8, spread, .12));
    }

    private static Vec3 socket(int side, int end) {
        return RiftVaultArena.SURFACE.add(side * 3, 1.5, end * 4.44);
    }
}
