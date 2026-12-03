package io.github.magicrpg.boss.test;

import com.mojang.authlib.GameProfile;
import io.github.magicrpg.Goldenwood;
import io.github.magicrpg.IronWastelands;
import io.github.magicrpg.StormReefs;
import io.github.magicrpg.boss.BossAbility;
import io.github.magicrpg.boss.BossAction;
import io.github.magicrpg.boss.BossActions;
import io.github.magicrpg.boss.BossArena;
import io.github.magicrpg.boss.BossContext.Scope;
import io.github.magicrpg.boss.BossDrop;
import io.github.magicrpg.boss.BossEncounter;
import io.github.magicrpg.boss.BossFight;
import io.github.magicrpg.boss.BossMob;
import io.github.magicrpg.boss.BossRespawns;
import io.github.magicrpg.boss.BossZone;
import io.github.magicrpg.boss.GroundedEffect;
import io.github.magicrpg.boss.animation.AnimationClip;
import io.github.magicrpg.boss.animation.AnimationCue;
import io.github.magicrpg.boss.animation.AnimationPlayer;
import io.github.magicrpg.boss.animation.BoneTransform;
import io.github.magicrpg.boss.animation.Curve;
import io.github.magicrpg.boss.animation.KeyframeTrack;
import io.github.magicrpg.compat.reforged.LandingAmulet;
import io.github.magicrpg.entity.MeridianKeeper;
import io.github.magicrpg.entity.MeridianKeeperFight;
import io.github.magicrpg.entity.StormPilotFight;
import io.github.magicrpg.item.AmberBinding;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(BossEngineGameTests.ID)
public final class BossEngineGameTests {
    public static final String ID = "magicrpg_boss_tests";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
        DeferredRegister.create(Registries.TEST_FUNCTION, ID);
    private static final DeferredHolder<EntityType<?>, EntityType<DummyBoss>> DUMMY =
        ENTITIES.register("dummy", key -> EntityType.Builder.of(DummyBoss::new, MobCategory.MISC)
            .sized(.8F, 2).build(ResourceKey.create(Registries.ENTITY_TYPE, key)));
    private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
        Map.entry("geometry_and_animation", BossEngineGameTests::geometryAndAnimation),
        Map.entry("scheduling_and_combos", BossEngineGameTests::schedulingAndCombos),
        Map.entry("attack_tuning", BossEngineGameTests::attackTuning),
        Map.entry("phase_and_cleanup", BossEngineGameTests::phaseAndCleanup),
        Map.entry("movement_and_wave", BossEngineGameTests::movementAndWave),
        Map.entry("charge_through_targets", BossEngineGameTests::chargeThroughTargets),
        Map.entry("expiry_and_reset", BossEngineGameTests::expiryAndReset),
        Map.entry("player_targeting", BossEngineGameTests::playerTargeting),
        Map.entry("floor_removal", BossEngineGameTests::floorRemoval),
        Map.entry("timed_drop", BossEngineGameTests::timedDrop),
        Map.entry("storm_pilot_eye", test -> stormPilotEye(test, false)),
        Map.entry("storm_pilot_inner_burst", test -> stormPilotEye(test, true)),
        Map.entry("meridian_keeper_eclipse", BossEngineGameTests::meridianKeeperEclipse),
        Map.entry("meridian_keeper_last_hour", BossEngineGameTests::meridianKeeperLastHour),
        Map.entry("meridian_keeper_last_hour_interrupt", BossEngineGameTests::meridianKeeperLastHourInterrupt),
        Map.entry("boss_respawn", BossEngineGameTests::bossRespawn),
        Map.entry("boss_awakening", BossEngineGameTests::bossAwakening),
        Map.entry("boss_recovery", BossEngineGameTests::bossRecovery),
        Map.entry("boss_grounding", BossEngineGameTests::bossGrounding),
        Map.entry("boss_vulnerability", BossEngineGameTests::bossVulnerability)
    );

    static {
        TESTS.forEach((name, test) -> FUNCTIONS.register(name, () -> test));
    }

    public BossEngineGameTests(IEventBus bus) {
        ENTITIES.register(bus);
        FUNCTIONS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) ->
            event.put(DUMMY.get(), DummyBoss.createMobAttributes().add(Attributes.MAX_HEALTH, 40).build()));
        bus.addListener((RegisterGameTestsEvent event) -> {
            var environment = event.registerEnvironment(id("normal"),
                new TestEnvironmentDefinition.SetDifficulty(Difficulty.NORMAL));
            TESTS.keySet().forEach(name -> {
                var function = ResourceKey.create(Registries.TEST_FUNCTION, id(name));
                int timeout = switch (name) {
                    case "boss_recovery" -> 1240;
                    case "boss_vulnerability" -> 620;
                    case "meridian_keeper_last_hour", "meridian_keeper_last_hour_interrupt" -> 240;
                    default -> 100;
                };
                event.registerTest(id(name), new FunctionGameTestInstance(function,
                    new TestData<>(environment, id("arena"), timeout, 0, true)));
            });
        });
    }

    private static void geometryAndAnimation(GameTestHelper test) {
        var origin = new Vec3(0, 10, 0);
        var circle = new BossZone.Circle(5).at(origin, 0, 2);
        test.assertTrue(circle.contains(origin.add(3, 2, 4)), "Circle includes its edge and vertical boundary");
        test.assertTrue(!circle.contains(origin.add(3, 2.1, 4)), "Circle rejects feet above the warning volume");
        var cone = new BossZone.Cone(5, 60).at(origin, 90, 1);
        test.assertTrue(cone.contains(origin.add(-4, 0, 0)), "Yaw 90 faces west");
        test.assertTrue(!cone.contains(origin.add(4, 0, 0)), "Cone excludes its rear");
        var line = new BossZone.Line(5, 1).at(origin, 0, 1);
        test.assertTrue(line.contains(origin.add(.95, 0, 4.9)), "Line includes a far corner");
        test.assertTrue(!line.contains(origin.add(1.1, 0, 4)), "Line rejects points outside its width");
        var ring = new BossZone.Ring(2, 5).at(origin, 0, 1);
        test.assertTrue(!ring.contains(origin) && ring.contains(origin.add(2, 0, 0)), "Ring preserves its safe interior");
        for (var zone : List.of(circle, cone, line, ring)) {
            var samples = new ArrayList<Vec3>();
            zone.outline(32, samples::add);
            test.assertValueEqual(samples.size(), 32, "Warning point budget");
            test.assertTrue(samples.stream().allMatch(zone.bounds().inflate(.001)::contains), "Warning stays in bounds");
        }

        var contact = new BoneTransform(0, 0, 10, 0, 0, 0);
        var track = new KeyframeTrack<>(List.of(new KeyframeTrack.Key<>(0, BoneTransform.IDENTITY, Curve.LINEAR),
            new KeyframeTrack.Key<>(4, contact, Curve.EASE_IN),
            new KeyframeTrack.Key<>(6, BoneTransform.IDENTITY, Curve.STEP)), BoneTransform::blend);
        test.assertValueEqual(track.sample(2).z(), 1.25F, "Cubic anticipation");
        test.assertValueEqual(track.sample(4), contact, "Exact contact key");
        test.assertValueEqual(track.sample(5.9F), contact, "Stepped hold");
        test.assertValueEqual(track.sample(12), BoneTransform.IDENTITY, "Clip holds final key");
        var cue = new AnimationCue(1, Integer.MAX_VALUE);
        test.assertValueEqual(AnimationCue.decode(cue.encode()), cue, "Atomic network cue");
        var player = new AnimationPlayer<>(Map.of(1, new AnimationClip<>(6, Map.of("body", track))), 2);
        long impact = (long) Integer.MAX_VALUE + 4;
        test.assertValueEqual(player.sample(cue, impact, 0).get("body"), contact, "Late tracking across clock wrap");
        var idle = new AnimationCue(0, (int) impact);
        test.assertValueEqual(player.sample(idle, impact, 0).get("body"), contact, "No jump on interruption");
        test.assertValueEqual(player.sample(idle, impact + 1, 0).get("body").z(), 5F, "Crossfade midpoint");
        test.assertTrue(player.sample(idle, impact + 2, 0).isEmpty(), "Transition releases animated bones");
        test.succeed();
    }

    private static void schedulingAndCombos(GameTestHelper test) {
        var trace = new ArrayList<String>();
        var high = BossAbility.<DummyBoss>builder(id("high"), 3).priority(10).cooldown(20).animation(4)
            .at(0, c -> {
                test.assertValueEqual(c.boss().animationCue().elapsed(c.level().getGameTime(), 0), 0F, "Start cue");
                trace.add("prepare");
            })
            .at(2, BossAction.all(c -> trace.add("hit"), c -> trace.add("sound")))
            .at(3, c -> trace.add("recover")).build();
        var followUp = BossAbility.<DummyBoss>builder(id("follow_up"), 2).priority(5).cooldown(20)
            .requires(c -> c.lastCompleted().filter(high.id()::equals).isPresent())
            .during(0, 2, 2, c -> trace.add("combo" + c.elapsed())).build();
        var fallback = BossAbility.<DummyBoss>builder(id("fallback"), 1).cooldown(30)
            .at(0, c -> trace.add("fallback")).build();
        spawn(test, encounter(new BossEncounter.Phase<>(id("opening"), List.of(fallback, followUp, high))));
        test.runAfterDelay(10, () -> {
            test.assertValueEqual(trace, List.of("prepare", "hit", "sound", "recover", "combo0", "combo2",
                "fallback"), "Priority, ordering, cooldown and combo sequence");
            test.succeed();
        });
    }

    private static void attackTuning(GameTestHelper test) {
        var starts = new ArrayList<Long>();
        var phaseStarts = new ArrayList<Long>();
        var strike = BossAbility.<DummyBoss>builder(id("tuned_strike"), 2).cooldown(60).attackDamage(4)
            .at(0, context -> starts.add(context.level().getGameTime()))
            .at(0, BossActions.hit(context -> new BossZone.Circle(4).at(context.boss().position(), 0, 2),
                new BossActions.Damage<>(boss -> boss.damageSources().mobAttack(boss), 4, 0, false)))
            .build();
        var rush = BossAbility.<DummyBoss>builder(id("tuned_rush"), 1).phaseInterval(25).attackDamage(3).priority(10)
            .at(0, context -> phaseStarts.add(context.phaseTicks())).build();
        var boss = spawn(test, encounter(new BossEncounter.Phase<>(id("opening"), List.of(strike, rush))));
        var victim = test.spawn(EntityTypes.PIG, new Vec3(4.5, 1, 2.5));
        victim.setNoAi(true);
        float fullHealth = victim.getHealth();
        test.assertTrue(boss.fight.tuneAttack(strike.id(), Optional.of(2F), Optional.of(12)), "Tune the strike");
        test.assertTrue(boss.fight.tuneAttack(rush.id(), Optional.empty(), Optional.of(5)), "Tune the phase interval");
        test.assertTrue(!boss.fight.tuneAttack(rush.id(), Optional.empty(), Optional.of(0)), "Reject a zero phase interval");

        var registries = test.getLevel().registryAccess();
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        boss.saveWithoutId(output);
        boss.fight.tuneAttack(strike.id(), Optional.empty(), Optional.empty());
        boss.fight.tuneAttack(rush.id(), Optional.empty(), Optional.empty());
        boss.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, output.buildResult()));

        test.runAfterDelay(3, () -> test.assertValueEqual(fullHealth - victim.getHealth(), 2F,
            "The restored damage applies to a hit"));
        test.runAfterDelay(16, () -> {
            test.assertValueEqual(starts.size(), 2, "The restored cooldown permits a second cast");
            test.assertValueEqual(starts.get(1) - starts.getFirst(), 12L, "Cooldown starts at the first cast");
            test.assertTrue(phaseStarts.size() >= 2, "The restored interval permits two periodic casts");
            test.assertValueEqual(phaseStarts.subList(0, 2), List.of(5L, 10L), "The restored period uses phase ticks");
            test.succeed();
        });
    }

    private static void phaseAndCleanup(GameTestHelper test) {
        var arenaPos = test.absolutePos(new BlockPos(4, 1, 4));
        var persistentPos = test.absolutePos(new BlockPos(5, 1, 4));
        var minions = new ArrayList<Mob>();
        var first = BossAbility.<DummyBoss>builder(id("guard"), 40).cooldown(80).animation(2)
            .interruptWhen((c, source, amount) -> amount >= 2)
            .at(0, c -> {
                c.damageMultiplier(id("shield"), 0, 2, Scope.CAST);
                test.assertTrue(c.temporaryBlock(arenaPos, Blocks.BARRIER.defaultBlockState(), 60, Scope.CAST),
                    "Place cast wall");
                test.assertTrue(c.temporaryBlock(persistentPos, Blocks.LIGHT.defaultBlockState(), 60, Scope.ENCOUNTER),
                    "Place encounter light");
                minions.add(c.summon(EntityTypes.PIG, test.absoluteVec(new Vec3(7.5, 1, 6.5)), 60, Scope.CAST).orElseThrow());
            })
            .build();
        var second = BossAbility.<DummyBoss>builder(id("frenzy"), 35).animation(3)
            .at(0, c -> c.damageMultiplier(id("vulnerable"), 2, 35, Scope.CAST)).build();
        var boss = spawn(test, encounter(
            new BossEncounter.Phase<>(id("enraged"), c -> c.boss().getHealth() <= 20, List.of(second)),
            new BossEncounter.Phase<>(id("opening"), List.of(first))));
        test.runAfterDelay(2, () -> {
            test.assertValueEqual(boss.animationCue().clip(), 2, "Guard cue is synchronized");
            test.assertTrue(!boss.hurtServer(test.getLevel(), boss.damageSources().magic(), 4), "Shield blocks damage");
            test.assertTrue(minions.getFirst().isAlive(), "Summon spawned");
            test.assertBlockPresent(Blocks.BARRIER, 4, 1, 4);
        });
        test.runAfterDelay(5, () -> {
            test.assertTrue(boss.hurtServer(test.getLevel(), boss.damageSources().magic(), 4), "Shield expired");
            test.assertValueEqual(boss.animationCue().clip(), 0, "Damage interrupts the cast");
            test.assertTrue(minions.getFirst().isRemoved(), "Interruption removes cast summon");
            test.assertBlockPresent(Blocks.AIR, 4, 1, 4);
            test.assertBlockPresent(Blocks.LIGHT, 5, 1, 4);
            boss.setHealth(20);
        });
        test.runAfterDelay(23, () -> {
            test.assertValueEqual(boss.bossFight().phase().orElseThrow(), id("enraged"), "Health changes combat phase");
            test.assertValueEqual(boss.animationCue().clip(), 3, "New phase starts a new ability");
            test.assertTrue(boss.hurtServer(test.getLevel(), boss.damageSources().magic(), 3), "Vulnerability hit");
            test.assertValueEqual(boss.getHealth(), 14F, "Vulnerability doubles incoming damage");
            boss.kill(test.getLevel());
            test.assertBlockPresent(Blocks.AIR, 5, 1, 4);
            test.succeed();
        });
    }

    private static void movementAndWave(GameTestHelper test) {
        var origin = test.absoluteVec(new Vec3(4.5, 1, 4.5));
        var wall = new BlockPos(3, 1, 4);
        test.setBlock(wall, Blocks.STONE);
        var damage = new BossActions.Damage<DummyBoss>(boss -> boss.damageSources().mobAttack(boss), 3, 0, false);
        var wave = BossActions.wave(4, 26, 5, 1, 2, c -> origin, damage, ParticleTypes.WITCH);
        var pulse = BossAbility.<DummyBoss>builder(id("pulse"), 27).cooldown(100)
            .at(0, c -> {
                test.assertTrue(!BossActions.tryTeleport(c, test.absoluteVec(new Vec3(3.5, 1, 4.5))),
                    "Reject teleport into solid block");
                test.assertTrue(BossActions.tryTeleport(c, origin), "Teleport to a free position");
                test.assertValueEqual(c.boss().position(), origin, "Server position updated");
            })
            .at(3, BossActions.dash(c -> new Vec3(0, 0, -1), .7))
            .at(3, c -> test.assertTrue(c.boss().getDeltaMovement().z < -.6, "Dash sets horizontal velocity"))
            .during(4, 26, 2, wave)
            .build();
        var near = test.spawn(EntityTypes.PIG, new Vec3(5.5, 1, 4.5));
        var far = test.spawn(EntityTypes.PIG, new Vec3(8.8, 1, 4.5));
        var outside = test.spawn(EntityTypes.PIG, new Vec3(10.5, 1, 4.5));
        for (var pig : List.of(near, far, outside)) {
            pig.setNoAi(true);
        }
        var boss = spawn(test, encounter(new BossEncounter.Phase<>(id("opening"), List.of(pulse))));
        test.runAfterDelay(31, () -> {
            test.assertValueEqual(near.getHealth(), 7F, "Near target hit once");
            test.assertValueEqual(far.getHealth(), 7F, "Far target hit once");
            test.assertValueEqual(outside.getHealth(), 10F, "Target past radius avoids damage");
            test.assertTrue(boss.getZ() < origin.z, "Movement is simulated by the server");
            test.succeed();
        });
    }

    private static void expiryAndReset(GameTestHelper test) {
        var summons = new ArrayList<Mob>();
        var timed = test.absolutePos(new BlockPos(3, 1, 3));
        var replaced = test.absolutePos(new BlockPos(4, 1, 3));
        var hardStop = test.absolutePos(new BlockPos(5, 1, 3));
        var ability = BossAbility.<DummyBoss>builder(id("field"), 50)
            .at(0, c -> {
                summons.add(c.summon(EntityTypes.PIG, test.absoluteVec(new Vec3(7.5, 1, 7.5)), 4, Scope.ENCOUNTER)
                    .orElseThrow());
                for (var pos : List.of(timed, replaced, hardStop)) {
                    test.assertTrue(c.temporaryBlock(pos, Blocks.LIGHT.defaultBlockState(),
                        pos.equals(hardStop) ? 100 : 4, Scope.ENCOUNTER), "Temporary light placed");
                }
                test.setBlock(4, 1, 3, Blocks.STONE);
            }).build();
        var boss = spawn(test, encounter(new BossEncounter.Phase<>(id("opening"), List.of(ability))));
        test.runAfterDelay(12, () -> {
            test.assertTrue(summons.getFirst().isRemoved(), "Summon expires during active ability");
            test.assertBlockPresent(Blocks.AIR, 3, 1, 3);
            test.assertBlockPresent(Blocks.STONE, 4, 1, 3);
            test.assertBlockPresent(Blocks.LIGHT, 5, 1, 3);
            boss.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            test.assertBlockPresent(Blocks.AIR, 5, 1, 3);
            test.succeed();
        });
    }

    private static void playerTargeting(GameTestHelper test) {
        var origin = test.absoluteVec(new Vec3(6.5, 1, 6.5));
        var hit = BossActions.hit(c -> new BossZone.Circle(3).at(origin, 0, 1),
            new BossActions.Damage<DummyBoss>(boss -> boss.damageSources().mobAttack(boss), 4, 0, false));
        var pulse = BossAbility.<DummyBoss>builder(id("players"), 5).cooldown(100).at(2, hit).build();
        var boss = spawn(test, new BossEncounter<>(List.of(new BossEncounter.Phase<>(id("opening"), List.of(pulse)))));

        var primary = addPlayer(test, "primary", origin.add(1, 0, 0), GameType.SURVIVAL);
        var secondary = addPlayer(test, "secondary", origin.add(0, 0, 1), GameType.SURVIVAL);
        boss.setTarget(primary);
        test.runAfterDelay(8, () -> {
            test.assertValueEqual(primary.getHealth(), 16F, "Primary player hit");
            test.assertValueEqual(secondary.getHealth(), 16F, "Second player hit by the same cast");
            for (var player : List.of(primary, secondary)) {
                test.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            test.succeed();
        });
    }

    private static void stormPilotEye(GameTestHelper test, boolean innerBurst) {
        var local = new Vec3(4.5, 1, 6.5);
        var origin = test.absoluteVec(local);
        var pilot = test.spawn(StormReefs.STORM_PILOT.get(), local);
        pilot.anchorAt(BlockPos.containing(origin));
        var near = addPlayer(test, "near", test.absoluteVec(local.add(2, 0, 0)), GameType.SURVIVAL);
        var far = addPlayer(test, "far", test.absoluteVec(local.add(8, 0, 0)), GameType.SURVIVAL);
        var exposed = innerBurst ? near : far;
        var sheltered = innerBurst ? far : near;
        pilot.setTarget(exposed);
        pilot.setHealth(pilot.getMaxHealth() / 2);

        test.runAfterDelay(StormPilotFight.EYE_CONTACT + 6, () -> {
            try {
                test.assertValueEqual(pilot.animationCue().clip(), StormPilotFight.EYE_CLIP,
                    "The Storm Pilot uses the eye at half health");
                test.assertTrue(exposed.getHealth() < 20F, "The discharge hits the chosen zone");
                test.assertValueEqual(sheltered.getHealth(), 20F, "The other distance is safe from this discharge");
            } finally {
                for (var player : List.of(near, far)) {
                    test.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                }
            }
            test.succeed();
        });
    }

    private static void chargeThroughTargets(GameTestHelper test) {
        var destination = test.absoluteVec(new Vec3(12.5, 1, 2.5));
        var onPath = test.spawn(EntityTypes.PIG, new Vec3(4.7, 1, 2.5));
        var toTheSide = test.spawn(EntityTypes.PIG, new Vec3(4.7, 1, 4));
        var behindWall = test.spawn(EntityTypes.PIG, new Vec3(9.5, 1, 2.5));
        for (var pig : List.of(onPath, toTheSide, behindWall)) {
            pig.setNoAi(true);
        }
        test.setBlock(new BlockPos(8, 1, 2), Blocks.STONE);

        var contacts = new ArrayList<LivingEntity>();
        var charge = BossAbility.<DummyBoss>builder(id("charge"), 8).cooldown(100)
            .during(1, 8, 1, BossActions.charge(c -> destination, 2.5, (c, target) -> contacts.add(target)))
            .at(8, c -> test.fail("The wall must interrupt the charge"))
            .build();
        var boss = spawn(test, encounter(new BossEncounter.Phase<>(id("opening"), List.of(charge))));
        test.runAfterDelay(10, () -> {
            test.assertValueEqual(contacts, List.of(onPath), "The charge crosses one target and contacts it once");
            test.assertTrue(boss.position().distanceToSqr(test.absoluteVec(new Vec3(7.5, 1, 2.5))) < .01,
                "The boss stops before the wall after passing the target");
            test.succeed();
        });
    }

    private static void meridianKeeperEclipse(GameTestHelper test) {
        var keeper = test.spawn(IronWastelands.MERIDIAN_KEEPER.get(), new Vec3(5.5, 1, 5.5));
        var origin = keeper.position();
        var firstSector = addPlayer(test, "first_sector", origin.add(-2, 0, 4), GameType.SURVIVAL);
        var secondSector = addPlayer(test, "second_sector", origin.add(2, 0, 4), GameType.SURVIVAL);
        keeper.setTarget(firstSector);
        keeper.setHealth(keeper.getMaxHealth() / 2);

        test.runAfterDelay(MeridianKeeperFight.ECLIPSE_FIRST + 6, () -> {
            test.assertValueEqual(keeper.animationCue().clip(), MeridianKeeperFight.ECLIPSE_CLIP,
                "Half health opens the eclipse");
            test.assertTrue(firstSector.getHealth() < 20F, "The first strike hits the orange sector");
            test.assertValueEqual(secondSector.getHealth(), 20F, "The first strike leaves the next sector clear");
        });
        test.runAfterDelay(MeridianKeeperFight.ECLIPSE_SECOND + 6, () -> {
            try {
                test.assertTrue(secondSector.getHealth() < 20F, "The second strike hits the blue sector");
                test.assertValueEqual(firstSector.getHealth(), secondSector.getHealth(),
                    "Each sector is struck once");
            } finally {
                for (var player : List.of(firstSector, secondSector)) {
                    test.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                }
            }
            test.succeed();
        });
    }

    private static void meridianKeeperLastHour(GameTestHelper test) {
        var keeper = test.spawn(IronWastelands.MERIDIAN_KEEPER.get(), new Vec3(2.5, 1, 5.5));
        var origin = keeper.position();
        var archer = addPlayer(test, "plain_bow", origin.add(4, 0, 1), GameType.SURVIVAL);
        var partner = addPlayer(test, "with_totem", origin.add(6, 0, 1.5), GameType.SPECTATOR);
        var dodger = addPlayer(test, "dodger", origin.add(4, 0, 5), GameType.SURVIVAL);
        keeper.setTarget(archer);
        float halfHealth = keeper.getMaxHealth() / 2;
        keeper.setHealth(halfHealth);

        test.startSequence()
            .thenWaitUntil(() -> test.assertValueEqual(keeper.animationCue().clip(), MeridianKeeperFight.LAST_HOUR_CLIP,
                "The Last Hour follows the eclipse"))
            .thenExecute(() -> {
                archer.setHealth(archer.getMaxHealth());
                partner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                shootAtKeeper(test, archer, keeper, new ItemStack(Items.BOW));
                partner.setGameMode(GameType.SURVIVAL);
            })
            .thenExecuteAfter(MeridianKeeperFight.LAST_HOUR_CONTACT - 4, () -> {
                test.assertTrue(keeper.getHealth() < halfHealth, "The ordinary arrow hit the Keeper");
                test.assertValueEqual(keeper.animationCue().clip(), MeridianKeeperFight.LAST_HOUR_CLIP,
                    "An ordinary arrow does not cancel the charge");
                test.assertTrue(archer.isAlive() && partner.isAlive(), "The cast waits through its warning");
                test.assertValueEqual(keeper.position(), origin, "The Keeper stays in place during preparation");
            })
            .thenExecuteAfter(12, () -> {
                try {
                    test.assertTrue(!archer.isAlive() && !partner.isAlive(),
                        "Contact kills both players in the lane, including the late totem holder");
                    test.assertTrue(dodger.isAlive(), "A player outside the lane survives");
                    test.assertTrue(keeper.getX() > partner.getX() + 3, "The Keeper travels through both players");
                } finally {
                    for (var player : List.of(archer, partner, dodger)) {
                        test.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                    }
                }
            })
            .thenSucceed();
    }

    private static void meridianKeeperLastHourInterrupt(GameTestHelper test) {
        var keeper = test.spawn(IronWastelands.MERIDIAN_KEEPER.get(), new Vec3(5.5, 1, 5.5));
        var origin = keeper.position();
        var archer = addPlayer(test, "amber_bow", origin.add(4, 0, 1), GameType.SURVIVAL);
        keeper.setTarget(archer);
        keeper.setHealth(keeper.getMaxHealth() / 2);

        test.startSequence()
            .thenWaitUntil(() -> test.assertValueEqual(keeper.animationCue().clip(), MeridianKeeperFight.LAST_HOUR_CLIP,
                "The Keeper begins charging the Last Hour"))
            .thenExecuteAfter(MeridianKeeperFight.LAST_HOUR_CONTACT - 12,
                () -> shootAtKeeper(test, archer, keeper, new ItemStack(Goldenwood.AMBER_BOW.get())))
            .thenExecuteAfter(8, () -> {
                test.assertTrue(AmberBinding.isBound(keeper), "An Amber Bow shot immobilizes the Keeper");
                test.assertValueEqual(keeper.animationCue().clip(), MeridianKeeperFight.OPEN_CORE_CLIP,
                    "Binding interrupts the charge and exposes the core");
            })
            .thenExecuteAfter(8, () -> {
                try {
                    test.assertTrue(archer.isAlive(), "The interrupted cast never hits");
                    test.assertValueEqual(keeper.position(), origin, "Binding prevents the Keeper from launching");
                } finally {
                    test.getLevel().removePlayerImmediately(archer, Entity.RemovalReason.DISCARDED);
                }
            })
            .thenSucceed();
    }

    private static void shootAtKeeper(GameTestHelper test, FakePlayer archer, MeridianKeeper keeper, ItemStack bow) {
        archer.setItemInHand(InteractionHand.MAIN_HAND, bow);
        archer.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
        archer.lookAt(EntityAnchorArgument.Anchor.EYES, keeper.getBoundingBox().getCenter());
        bow.releaseUsing(test.getLevel(), archer, bow.getUseDuration(archer) - 20);
    }

    private static void floorRemoval(GameTestHelper test) {
        var left = new BlockPos(4, 1, 4);
        var right = left.east();
        var chest = right.east();
        test.setBlock(left, Blocks.STONE);
        test.setBlock(right, Blocks.COBBLESTONE);
        test.setBlock(chest, Blocks.CHEST);
        var floor = List.of(test.absolutePos(left), test.absolutePos(right));
        var drop = BossAbility.<DummyBoss>builder(id("remove_floor"), 60).cooldown(100)
            .at(0, context -> {
                test.assertTrue(!context.removeFloor(List.of(floor.getFirst(), test.absolutePos(chest)),
                    state -> true, 60), "A floor batch cannot remove a block entity");
                test.assertBlockPresent(Blocks.STONE, left);
                test.assertBlockPresent(Blocks.CHEST, chest);
                test.assertTrue(context.removeFloor(floor, state -> state.is(Blocks.STONE)
                    || state.is(Blocks.COBBLESTONE), 60), "Both floor cells are removed");
                test.assertBlockPresent(Blocks.AIR, left);
                test.assertBlockPresent(Blocks.AIR, right);
            })
            .build();
        var boss = spawn(test, encounter(new BossEncounter.Phase<>(id("opening"), List.of(drop))));
        test.runAfterDelay(5, () -> {
            test.setBlock(right, Blocks.DEEPSLATE);
            boss.bossFight().interrupt();
            test.assertBlockPresent(Blocks.STONE, left);
            test.assertBlockPresent(Blocks.DEEPSLATE, right);
            test.succeed();
        });
    }

    private static void timedDrop(GameTestHelper test) {
        var start = test.absoluteVec(new Vec3(5.5, 3, 6.5));
        var firstPad = test.absoluteVec(new Vec3(3.5, 1, 8.5));
        var secondPad = test.absoluteVec(new Vec3(7.5, 1, 8.5));
        var rescuer = addPlayer(test, "rescuer", start, GameType.SURVIVAL);
        var unrescued = addPlayer(test, "unrescued", start.add(1, 0, 0), GameType.SURVIVAL);
        int ticks = 60;
        var drop = BossAbility.<DummyBoss>builder(id("controlled_fall"), ticks + 15).cooldown(100)
            .at(0, context -> {
                test.assertTrue(context.startDrop(rescuer, start, List.of(firstPad, secondPad),
                    firstPad, ticks, .1), "First participant starts falling");
                test.assertTrue(context.startDrop(unrescued, start.add(1, 0, 0), List.of(secondPad, firstPad),
                    secondPad, ticks, .1), "Second participant starts falling");
            })
            .build();
        spawn(test, new BossEncounter<>(context -> true, (boss, entity) -> entity == rescuer || entity == unrescued,
            List.of(new BossEncounter.Phase<>(id("opening"), List.of(drop)))));
        test.runAfterDelay(6, () -> {
            test.assertTrue(BossDrop.findLanding(rescuer, LandingAmulet.RADIUS, secondPad::equals) == null,
                "Another faller's reserved pad stays free");
            LandingAmulet.activate(rescuer);
            test.assertTrue(BossDrop.isActive(rescuer), "An unequipped player cannot use the amulet rescue");
        });
        test.runAfterDelay(ticks - 4, () -> {
            test.assertTrue(rescuer.isAlive() && unrescued.isAlive(), "Falling players get the full rescue window");
            test.assertValueEqual(BossDrop.findLanding(rescuer, LandingAmulet.RADIUS, firstPad::equals), firstPad,
                "The reserved pad can still be selected near the deadline");
            BossDrop.complete(rescuer);
        });
        test.runAfterDelay(ticks + 5, () -> {
            try {
                test.assertTrue(rescuer.isAlive() && !unrescued.isAlive(), "Only the completed rescue avoids the void");
                test.assertTrue(!BossDrop.isActive(rescuer) && !BossDrop.isActive(unrescued),
                    "Both outcomes clear the controlled fall");
            } finally {
                for (var player : List.of(rescuer, unrescued)) {
                    test.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                }
            }
            test.succeed();
        });
    }

    private static FakePlayer addPlayer(GameTestHelper test, String name, Vec3 at, GameType mode) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), name));
        player.setPos(at);
        player.setGameMode(mode);
        player.setPermanentlyInvulnerable(false);
        player.connection.markClientLoaded();
        test.getLevel().addNewPlayer(player);
        return player;
    }

    private static void bossRespawn(GameTestHelper test) {
        var level = test.getLevel();
        var local = new BlockPos(3, 1, 3);
        var origin = Vec3.atBottomCenterOf(local);
        var boss = test.spawn(DUMMY.get(), origin);
        int delay = 40;
        boss.respawnDelay = delay;
        var feet = test.absolutePos(local);
        var moved = test.absolutePos(local.offset(4, 0, 4));
        boss.setHomeTo(feet, 12);
        boss.reserveArenaForContainment(level);
        test.assertTrue(BossRespawns.isArenaReserved(level, DUMMY.get(), feet), "The captured boss reserves its starting arena");
        test.assertTrue(!BossRespawns.isPending(level, DUMMY.get(), feet), "Capture does not schedule a respawn");
        boss.setPos(Vec3.atBottomCenterOf(moved));
        boss.relocateArena(moved);
        test.assertValueEqual(boss.getHomePosition(), moved, "Release relocates the active arena");
        test.assertValueEqual(boss.getHomeRadius(), 12, "Relocation retains the arena radius");
        boss.kill(level);

        test.assertTrue(BossRespawns.isPending(level, DUMMY.get(), feet), "Death schedules the original spawn point");
        test.assertTrue(!BossRespawns.isArenaReserved(level, DUMMY.get(), feet), "Death releases the original arena reservation");
        test.setBlock(local.below(), Blocks.AIR);
        test.setBlock(local.below().east(), Blocks.COBBLESTONE);
        test.setBlock(local, Blocks.OBSIDIAN);
        test.setBlock(local.above(), Blocks.OBSIDIAN);
        test.setBlock(local.east(), Blocks.OBSIDIAN);

        test.runAfterDelay(delay - 1, () -> {
            test.assertTrue(BossRespawns.isPending(level, DUMMY.get(), feet), "The boss waits for the full delay");
            test.assertBlockPresent(Blocks.OBSIDIAN, local);
        });
        test.runAfterDelay(delay + 2, () -> {
            var living = level.getEntitiesOfClass(DummyBoss.class, new AABB(feet).inflate(1), DummyBoss::isAlive);
            test.assertValueEqual(living.size(), 1, "Exactly one boss returns");
            var replacement = living.getFirst();
            test.assertTrue(replacement.distanceToSqr(test.absoluteVec(origin)) < .01, "Respawns at its starting position");
            test.assertValueEqual(replacement.getHealth(), replacement.getMaxHealth(), "Respawns at full health");
            test.assertTrue(!BossRespawns.isPending(level, DUMMY.get(), feet), "The completed respawn leaves the queue");
            test.assertBlockPresent(Blocks.STONE, local.below());
            test.assertBlockPresent(Blocks.COBBLESTONE, local.below().east());
            test.assertBlockPresent(Blocks.AIR, local);
            test.assertBlockPresent(Blocks.AIR, local.above());
            test.assertBlockPresent(Blocks.OBSIDIAN, local.east());
            replacement.discard();
            test.succeed();
        });
    }

    private static void bossAwakening(GameTestHelper test) {
        var level = test.getLevel();
        var local = new BlockPos(4, 1, 4);
        var center = test.absolutePos(local);
        var boss = DUMMY.get().create(level, EntitySpawnReason.EVENT);
        if (boss == null) {
            throw new IllegalStateException("Could not create the ritual boss");
        }
        float width = boss.getBbWidth();
        boss.setHealth(1);
        boss.awaken();
        boss.awaken();
        boss.setPos(Vec3.atBottomCenterOf(center));
        test.assertTrue(boss.isAwakened(), "The ritual marks the boss as awakened");
        test.assertValueEqual(boss.getBbWidth(), width * 2, "The awakened collision box is twice as wide");
        test.assertValueEqual(boss.getHealth(), boss.getMaxHealth(), "The ritual restores health");

        var starts = new ArrayList<Long>();
        var strike = BossAbility.<DummyBoss>builder(id("awakened_strike"), 4).cooldown(30)
            .at(0, context -> starts.add(level.getGameTime())).build();
        boss.fight = new BossFight<>(boss, encounter(new BossEncounter.Phase<>(id("awakened"), List.of(strike))));
        var tile = local.east().below();
        test.setBlock(local.below(), Blocks.STONE);
        test.setBlock(tile, Blocks.CAVE_AIR);
        var floor = Map.of(center.below(), Blocks.REINFORCED_DEEPSLATE.defaultBlockState(),
            test.absolutePos(tile), Blocks.REINFORCED_DEEPSLATE.defaultBlockState());
        var obstacle = local.east().above(2);
        var chest = local.east();
        var outside = local.south(2).above(2);
        test.setBlock(obstacle, Blocks.OBSIDIAN);
        test.setBlock(chest, Blocks.CHEST);
        test.getBlockEntity(chest, ChestBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND));
        test.setBlock(outside, Blocks.OBSIDIAN);
        var protectedBlock = test.absolutePos(obstacle);
        test.assertTrue(!BossArena.spawnRitual(level, boss, center, 2, floor, pos -> !pos.equals(protectedBlock)),
            "The ritual checks permission to clear each obstructed cell");
        test.assertBlockPresent(Blocks.CAVE_AIR, tile);
        test.assertBlockPresent(Blocks.STONE, local.below());
        test.assertBlockPresent(Blocks.OBSIDIAN, obstacle);
        test.assertContainerContainsSingle(chest, Items.DIAMOND);
        var activator = addPlayer(test, "ritual_activator", boss.position().add(-0.9, 0, 0), GameType.SURVIVAL);
        try {
            test.assertTrue(activator.getBoundingBox().intersects(boss.getBoundingBox()),
                "The player stands within the awakened boss's hitbox");
            test.assertTrue(!BossArena.spawnRitual(level, boss, center, 2, floor, pos -> true),
                "The ritual checks for other living entities in the boss's hitbox");
            test.assertTrue(BossArena.spawnRitual(level, boss, center, 2, floor, pos -> true, activator),
                "The ritual can clear its space and spawn while the player stands beside the jar");
        } finally {
            level.removePlayerImmediately(activator, Entity.RemovalReason.DISCARDED);
        }
        test.assertBlockPresent(Blocks.REINFORCED_DEEPSLATE, tile);
        test.assertBlockPresent(Blocks.REINFORCED_DEEPSLATE, local.below());
        test.assertBlockPresent(Blocks.AIR, obstacle);
        test.assertBlockPresent(Blocks.AIR, chest);
        test.assertBlockPresent(Blocks.OBSIDIAN, outside);
        test.assertItemEntityNotPresent(Items.DIAMOND);

        var victim = test.spawn(EntityTypes.PIG, new Vec3(8.5, 1, 4.5));
        float health = victim.getHealth();
        victim.hurtServer(level, level.damageSources().mobAttack(boss), 4);
        test.assertValueEqual(health - victim.getHealth(), 6F, "The awakened boss deals fifty percent more damage");
        test.runAfterDelay(25, () -> {
            test.assertValueEqual(starts.size(), 2, "The awakened boss starts its second attack sooner");
            test.assertValueEqual(starts.get(1) - starts.getFirst(), 21L, "Awakened cooldown is seventy percent");
            boss.discard();
            test.runAfterDelay(6, () -> {
                test.assertBlockPresent(Blocks.CAVE_AIR, tile);
                test.assertBlockPresent(Blocks.STONE, local.below());
                test.assertBlockPresent(Blocks.OBSIDIAN, obstacle);
                test.assertContainerContainsSingle(chest, Items.DIAMOND);
                test.succeed();
            });
        });
    }

    private static void bossRecovery(GameTestHelper test) {
        var level = test.getLevel();
        var boss = test.spawn(DUMMY.get(), new Vec3(4.5, 1, 4.5));
        var origin = boss.position();
        var boundary = origin.add(0, 40, 0);
        var beyond = origin.add(0, 42, 0);
        var first = addPlayer(test, "first_fighter", origin.add(3, 0, 0), GameType.SURVIVAL);
        var second = addPlayer(test, "second_fighter", origin.add(0, 0, 3), GameType.SURVIVAL);
        var passerby = addPlayer(test, "passerby", origin.add(3, 0, 3), GameType.SURVIVAL);
        var players = List.of(first, second, passerby);
        players.forEach(player -> player.setNoGravity(true));
        boss.fight = new BossFight<>(boss, new BossEncounter<>(context -> false,
            (owner, entity) -> (entity == first || entity == second) && owner.distanceToSqr(entity) <= 36,
            List.of(new BossEncounter.Phase<>(id("guard"), List.of()))));
        boss.setHealth(12);

        test.runAfterDelay(5, () -> {
            first.setPos(beyond);
            second.setPos(boundary);
        });
        test.runAfterDelay(310, () -> {
            test.assertValueEqual(boss.getHealth(), 12F, "A fighter at exactly 40 blocks prevents recovery");
            second.setPos(beyond.add(0, 0, 3));
        });
        test.runAfterDelay(605, () -> {
            test.assertValueEqual(boss.getHealth(), 12F, "The boss waits the full 15 seconds");
            second.setPos(boundary);
        });
        test.runAfterDelay(615, () -> second.setPos(beyond.add(0, 0, 3)));
        test.runAfterDelay(910, () -> {
            test.assertValueEqual(boss.getHealth(), 12F, "Returning resets the retreat timer");
            test.assertTrue(boss.hurtServer(level, boss.damageSources().playerAttack(first), 2F),
                "A fighter beyond 40 blocks can still continue the fight");
        });
        test.runAfterDelay(930,
            () -> test.assertValueEqual(boss.getHealth(), 10F, "An accepted hit restarted the delay"));
        test.runAfterDelay(1218, () -> {
            try {
                test.assertValueEqual(boss.getHealth(), boss.getMaxHealth(), "The boss recovers all health");
            } finally {
                boss.discard();
                players.forEach(player -> level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED));
            }
            test.succeed();
        });
    }

    private static void bossGrounding(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absoluteVec(new Vec3(5.5, 1, 4.5));
        var player = addPlayer(test, "grounded", origin, GameType.SURVIVAL);
        var creative = addPlayer(test, "creative_flyer", origin.add(1, 0, 0), GameType.CREATIVE);
        player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT).setBaseValue(1);
        player.getAttribute(NeoForgeMod.GLIDING_FLIGHT).setBaseValue(1);
        player.getAbilities().flying = true;
        player.startFallFlying();
        var boss = spawn(test, new BossEncounter<>(List.of(new BossEncounter.Phase<>(id("opening"), List.of()))));
        boss.setTarget(player);

        test.runAfterDelay(5, () -> {
            try {
                boolean flightStopped = !player.getAbilities().flying && !player.isFallFlying() && !player.mayFly()
                    && player.getAttributeValue(NeoForgeMod.GLIDING_FLIGHT) == 0;
                test.assertTrue(GroundedEffect.blocksFlight(player) && flightStopped,
                    "The debuff stops and prevents flight");
                test.assertTrue(!creative.hasEffect(GroundedEffect.GROUNDED),
                    "Creative players are excluded from the effect");
                player.setDeltaMovement(Vec3.ZERO);
                player.jumpFromGround();
                test.assertTrue(player.getDeltaMovement().y > 0, "Grounded players can jump normally");
            } finally {
                boss.discard();
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                level.removePlayerImmediately(creative, Entity.RemovalReason.DISCARDED);
            }
            test.succeed();
        });
    }

    private static void bossVulnerability(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absoluteVec(new Vec3(5.5, 1, 4.5));
        var player = addPlayer(test, "series", origin, GameType.SURVIVAL);
        var ally = addPlayer(test, "series_ally", origin.add(1, 0, 0), GameType.SURVIVAL);
        var encounter = new BossEncounter<DummyBoss>(List.of(new BossEncounter.Phase<>(id("opening"), List.of())));
        var boss = spawn(test, encounter);
        var otherBoss = spawn(test, encounter);
        var strike = boss.damageSources().mobAttack(boss);
        var bolt = test.spawn(Goldenwood.BOLT.get(), new Vec3(2.5, 3, 2.5));

        assertPlayerDamage(test, player, strike, 4F);
        test.assertTrue(!player.hurtServer(level, strike, 4F), "Damage cooldown rejects an immediate repeat");
        assertPlayerDamage(test, player, boss.damageSources().indirectMagic(bolt, boss), 5F);
        bolt.discard();

        assertPlayerDamage(test, ally, strike, 4F);
        assertPlayerDamage(test, player, otherBoss.damageSources().mobAttack(otherBoss), 4F);
        assertPlayerDamage(test, player, player.damageSources().magic(), 4F);
        for (int expected = 6; expected <= 9; expected++) {
            assertPlayerDamage(test, player, strike, expected);
        }

        test.runAfterDelay(599, () -> assertPlayerDamage(test, player, strike, 10F));
        test.runAfterDelay(600, () -> {
            try {
                assertPlayerDamage(test, player, strike, 11F);
                assertPlayerDamage(test, ally, strike, 4F);
            } finally {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                level.removePlayerImmediately(ally, Entity.RemovalReason.DISCARDED);
            }
            test.succeed();
        });
    }

    private static void assertPlayerDamage(GameTestHelper test, FakePlayer player, DamageSource source, float expected) {
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        test.assertTrue(player.hurtServer(test.getLevel(), source, 4F), "The test hit landed");
        test.assertValueEqual(player.getMaxHealth() - player.getHealth(), expected, "Damage from the hit");
    }

    @SafeVarargs
    private static BossEncounter<DummyBoss> encounter(BossEncounter.Phase<DummyBoss>... phases) {
        return new BossEncounter<>(c -> true, (boss, victim) -> testTarget(victim), List.of(phases));
    }

    private static boolean testTarget(LivingEntity victim) {
        return victim.getType() == EntityTypes.PIG;
    }

    private static DummyBoss spawn(GameTestHelper test, BossEncounter<DummyBoss> definition) {
        var dummy = test.spawn(DUMMY.get(), new Vec3(2.5, 1, 2.5));
        dummy.fight = new BossFight<>(dummy, definition);
        return dummy;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static final class DummyBoss extends BossMob {
        private BossFight<DummyBoss> fight = new BossFight<>(this,
            new BossEncounter<>(List.of(new BossEncounter.Phase<>(id("idle"), List.of()))));
        private int respawnDelay;

        private DummyBoss(EntityType<? extends BossMob> type, Level level) { super(type, level); }

        @Override
        protected BossFight<DummyBoss> bossFight() { return fight; }

        @Override
        protected int respawnDelayTicks() { return respawnDelay; }
    }
}
