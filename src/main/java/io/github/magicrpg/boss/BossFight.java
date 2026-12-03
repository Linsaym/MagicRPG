package io.github.magicrpg.boss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.magicrpg.boss.BossContext.Scope;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public final class BossFight<B extends BossMob> {
    private static final int MAX_SUMMONS = 12;
    private static final int MAX_BLOCKS = 128;
    private static final int MAX_MODIFIERS = 16;
    private static final String ATTACK_TUNING = "BossAttackTuning";
    private static final Codec<Map<Identifier, AttackTuning>> TUNING_CODEC =
        Codec.unboundedMap(Identifier.CODEC, AttackTuning.CODEC);

    private final B boss;
    private final BossEncounter<B> encounter;
    private final List<BossAbility<B>> attacks;
    private final Map<Identifier, AttackTuning> tuning = new HashMap<>();
    private final Map<Identifier, Long> lastStarts = new HashMap<>();
    private final HashMap<Identifier, Modifier> modifiers = new HashMap<>();
    private final ArrayList<Summon> summons = new ArrayList<>();
    private final ArrayList<Placement> placements = new ArrayList<>();
    private final HashMap<ServerPlayer, BossDrop> drops = new HashMap<>();
    private BossEncounter.Phase<B> phase;
    private long phaseStarted;
    private BossContext<B> cast;
    private Identifier lastCompleted;
    private int particlesLeft;
    private int soundsLeft;

    public BossFight(B boss, BossEncounter<B> encounter) {
        this.boss = Objects.requireNonNull(boss);
        this.encounter = Objects.requireNonNull(encounter);
        attacks = encounter.phases().stream().flatMap(phase -> phase.abilities().stream())
            .filter(ability -> ability.attackDamage() != null).distinct().toList();
    }

    public B boss() { return boss; }
    public Optional<Identifier> phase() { return Optional.ofNullable(phase).map(BossEncounter.Phase::id); }
    public Optional<Identifier> lastCompleted() { return Optional.ofNullable(lastCompleted); }
    public Optional<BossAbility<B>> activeAbility() { return cast == null ? Optional.empty() : cast.ability(); }
    public long phaseTicks(long now) { return phase == null ? 0 : Math.max(0, now - phaseStarted); }

    List<BossAbility<B>> attacks() { return attacks; }

    public boolean tuneAttack(Identifier id, Optional<Float> damage, Optional<Integer> interval) {
        var ability = attacks.stream().filter(attack -> attack.id().equals(id)).findFirst().orElse(null);
        if (ability == null || damage.filter(amount -> !Float.isFinite(amount) || amount < 0).isPresent()
            || interval.filter(ticks -> ticks < (ability.periodic() ? 1 : 0)).isPresent()) {
            return false;
        }
        damage = damage.filter(amount -> !amount.equals(ability.attackDamage().amount()));
        interval = interval.filter(ticks -> ticks != ability.cooldown());
        if (damage.isEmpty() && interval.isEmpty()) {
            tuning.remove(id);
        } else {
            tuning.put(id, new AttackTuning(damage, interval));
        }
        return true;
    }

    Optional<Float> attackDamage(BossAbility<?> ability) {
        var definition = ability.attackDamage();
        if (definition == null) {
            return Optional.empty();
        }
        var override = tuning.getOrDefault(ability.id(), AttackTuning.DEFAULT);
        return override.damage().or(() -> Optional.ofNullable(definition.amount()));
    }

    int baseInterval(BossAbility<?> ability) {
        return tuning.getOrDefault(ability.id(), AttackTuning.DEFAULT).interval().orElse(ability.cooldown());
    }

    void saveTuning(ValueOutput output) {
        if (!tuning.isEmpty()) {
            output.store(ATTACK_TUNING, TUNING_CODEC, tuning);
        }
    }

    void loadTuning(ValueInput input) {
        tuning.clear();
        input.read(ATTACK_TUNING, TUNING_CODEC).ifPresent(saved ->
            saved.forEach((id, edit) -> tuneAttack(id, edit.damage(), edit.interval())));
    }

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (boss.isNoAi() || level.getDifficulty() == Difficulty.PEACEFUL) {
            reset(level);
            return;
        }

        var selection = new BossContext<>(this, level, null, boss.getTarget(), now);
        if (!encounter.activeWhen().test(selection)) {
            reset(level);
            return;
        }

        particlesLeft = 96;
        soundsLeft = 8;
        expire(level, now);
        if (!boss.isAlive()) {
            return;
        }
        BossEncounter.Phase<B> next = null;
        for (var candidate : encounter.phases()) {
            if (candidate.condition().test(selection)) {
                next = candidate;
                break;
            }
        }
        if (next != phase) {
            interrupt();
            phase = next;
            phaseStarted = now;
            selection = new BossContext<>(this, level, null, boss.getTarget(), now);
        }
        if (phase == null) {
            return;
        }
        if (phaseStarted == now || now % GroundedEffect.REFRESH_TICKS == 0) {
            var range = boss.getBoundingBox().inflate(BossZone.MAX_REACH);
            for (var player : level.getEntitiesOfClass(ServerPlayer.class, range, this::isHostile)) {
                GroundedEffect.apply(player, boss);
            }
        }
        if (cast != null) {
            var current = cast;
            var ability = current.ability().orElseThrow();
            int elapsed = current.elapsed();
            ability.run(current, elapsed);
            if (cast == current && elapsed >= ability.duration()) {
                lastCompleted = ability.id();
                interrupt();
            }
            return;
        }
        for (var ability : phase.abilities()) {
            if (isReady(ability, now) && ability.canStart(selection)) {
                lastStarts.put(ability.id(), now);
                cast = new BossContext<>(this, level, ability, selection.target().orElse(null), now);
                boss.playAnimation(ability.clip(), now);
                ability.run(cast, 0);
                return;
            }
        }
    }

    private boolean isReady(BossAbility<B> ability, long now) {
        if (ability.periodic()) {
            long elapsed = phaseTicks(now);
            return elapsed > 0 && elapsed % baseInterval(ability) == 0;
        }
        var previousStart = lastStarts.get(ability.id());
        return previousStart == null || now - previousStart >= attackInterval(ability);
    }

    int attackInterval(BossAbility<?> ability) {
        int base = baseInterval(ability);
        if (ability.periodic() || !boss.isAwakened() || base <= ability.duration() + 1) {
            return base;
        }
        // Keep a gap after long casts so that other abilities can still be selected.
        return Math.max(ability.duration() + 1, Math.round(base * .7F));
    }

    public boolean interrupt() {
        if (cast == null) {
            return false;
        }
        var level = cast.level();
        cast = null;
        boss.playAnimation(0, level.getGameTime());
        clear(level, Scope.CAST);
        return true;
    }

    void reset(ServerLevel level) {
        interrupt();
        clear(level, Scope.ENCOUNTER);
        phase = null;
        lastCompleted = null;
        lastStarts.clear();
    }

    void onHurt(DamageSource source, float amount) {
        if (cast != null && cast.ability().orElseThrow().canInterrupt(cast, source, amount)) {
            interrupt();
        }
    }

    boolean isCurrent(BossContext<B> context) {
        return cast == context;
    }

    boolean isHostile(LivingEntity entity) {
        return entity != boss && entity.isAlive() && entity.level() == boss.level() && !entity.isSpectator()
            && (!(entity instanceof Player player) || !player.isCreative()) && !boss.isAlliedTo(entity)
            && !BossResources.isSummonOf(entity, boss) && encounter.canHit().test(boss, entity);
    }

    int takeParticles(int requested) {
        int granted = Math.min(requested, particlesLeft);
        particlesLeft -= granted;
        return granted;
    }

    boolean takeSound() {
        if (soundsLeft == 0) {
            return false;
        }
        soundsLeft--;
        return true;
    }

    void damageMultiplier(Identifier key, float factor, int ticks, Scope scope, long now) {
        if (!Float.isFinite(factor) || factor < 0 || factor > 8 || ticks < 1) {
            throw new IllegalArgumentException("Invalid damage multiplier or duration");
        }
        Objects.requireNonNull(key);
        Objects.requireNonNull(scope);
        if (modifiers.containsKey(key) || modifiers.size() < MAX_MODIFIERS) {
            modifiers.put(key, new Modifier(factor, now + ticks, scope));
        }
    }

    float damageMultiplier(long now) {
        double factor = 1;
        for (var modifier : modifiers.values()) {
            if (now < modifier.expires()) {
                factor *= modifier.factor();
            }
        }
        return (float) Math.min(factor, 8);
    }

    <M extends Mob> Optional<M> summon(BossContext<B> context, EntityType<M> type, Vec3 at, int ticks, Scope scope) {
        Objects.requireNonNull(scope);
        if (ticks < 1) {
            throw new IllegalArgumentException("Summon duration must be positive");
        }
        if (summons.size() >= MAX_SUMMONS || !BossActions.loadedAndInside(context.level(), at, boss.position())) {
            return Optional.empty();
        }

        M mob = type.create(context.level(), EntitySpawnReason.MOB_SUMMONED);
        if (mob == null || mob instanceof BossMob) {
            return Optional.empty();
        }
        mob.setPos(at);
        if (!BossActions.canOccupy(context.level(), mob, mob.getBoundingBox())) {
            return Optional.empty();
        }
        BossResources.markSummon(mob, boss);
        if (!context.level().addFreshEntity(mob)) {
            return Optional.empty();
        }
        if (!context.isCasting()) {
            mob.discard();
            return Optional.empty();
        }
        summons.add(new Summon(mob, context.level().getGameTime() + ticks, scope));
        mob.setTarget(context.target().orElse(null));
        return mob.isRemoved() ? Optional.empty() : Optional.of(mob);
    }

    void retargetSummons(LivingEntity target) {
        for (var summon : List.copyOf(summons)) {
            if (summon.mob().isAlive()) {
                summon.mob().setTarget(target);
            }
        }
    }

    boolean temporaryBlock(ServerLevel level, BlockPos pos, BlockState state, int ticks, Scope scope) {
        Objects.requireNonNull(scope);
        if (placements.size() >= MAX_BLOCKS || !BossActions.loadedAndInside(level, Vec3.atCenterOf(pos), boss.position())) {
            return false;
        }
        var originalCast = cast;
        var entry = BossArena.get(level).place(level, pos, state, ticks);
        if (entry == null) {
            return false;
        }
        if (cast != originalCast) {
            BossArena.get(level).release(level, entry);
            return false;
        }
        placements.add(new Placement(entry, scope));
        return true;
    }

    boolean removeFloor(BossContext<B> context, List<BlockPos> positions, Predicate<BlockState> removable, int ticks) {
        if (ticks < 1) {
            throw new IllegalArgumentException("Floor removal duration must be positive");
        }
        var cells = positions.stream().map(BlockPos::immutable).distinct().toList();
        if (cells.isEmpty() || cells.size() + placements.size() > MAX_BLOCKS) {
            return false;
        }
        var level = context.level();
        var arena = BossArena.get(level);
        for (var cell : cells) {
            if (!BossActions.loadedAndInside(level, Vec3.atCenterOf(cell), boss.position())
                || !arena.canRemove(level, cell, removable)) {
                return false;
            }
        }
        var removed = new ArrayList<BossArena.Entry>(cells.size());
        for (var cell : cells) {
            var entry = arena.remove(level, cell, removable, ticks);
            if (entry != null) {
                removed.add(entry);
            }
            if (entry == null || !context.isCasting()) {
                for (var change : removed) {
                    arena.release(level, change);
                }
                return false;
            }
        }
        for (var entry : removed) {
            placements.add(new Placement(entry, Scope.CAST));
        }
        return true;
    }

    boolean startDrop(ServerPlayer player, Vec3 start, List<Vec3> landings, Vec3 recovery, int ticks, double speed) {
        var originalCast = cast;
        var drop = BossDrop.begin(player, boss, start, landings, recovery, ticks, speed);
        if (drop == null) {
            return false;
        }
        if (cast != originalCast) {
            drop.recover(player);
            return false;
        }
        drops.put(player, drop);
        return true;
    }

    private void expire(ServerLevel level, long now) {
        if (!drops.isEmpty()) {
            for (var entry : List.copyOf(drops.entrySet())) {
                if (!entry.getValue().tick(entry.getKey(), boss, now)) {
                    drops.remove(entry.getKey(), entry.getValue());
                }
            }
        }
        modifiers.values().removeIf(modifier -> now >= modifier.expires());
        if (!summons.isEmpty()) {
            var expired = summons.stream().filter(summon -> now >= summon.expires() || summon.mob().isRemoved()).toList();
            summons.removeAll(expired);
            for (var summon : expired) {
                if (!summon.mob().isRemoved()) {
                    summon.mob().discard();
                }
            }
        }
        if (!placements.isEmpty()) {
            var arena = BossArena.get(level);
            placements.removeIf(placement -> !arena.contains(placement.entry()));
        }
    }

    private void clear(ServerLevel level, Scope scope) {
        if (scope == Scope.CAST && !drops.isEmpty()) {
            var falling = new HashMap<>(drops);
            drops.clear();
            falling.forEach((player, drop) -> drop.recover(player));
        }
        modifiers.values().removeIf(modifier -> modifier.scope() == scope);
        List<Summon> expiredSummons = summons.isEmpty() ? List.of()
            : summons.stream().filter(summon -> summon.scope() == scope).toList();
        List<Placement> expiredBlocks = placements.isEmpty() ? List.of()
            : placements.stream().filter(placement -> placement.scope() == scope).toList();
        summons.removeAll(expiredSummons);
        placements.removeAll(expiredBlocks);
        for (var summon : expiredSummons) {
            if (!summon.mob().isRemoved()) {
                summon.mob().discard();
            }
        }
        for (var placement : expiredBlocks) {
            BossArena.get(level).release(level, placement.entry());
        }
    }

    private record AttackTuning(Optional<Float> damage, Optional<Integer> interval) {
        private static final AttackTuning DEFAULT = new AttackTuning(Optional.empty(), Optional.empty());
        private static final Codec<AttackTuning> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("damage").forGetter(AttackTuning::damage),
            Codec.INT.optionalFieldOf("interval").forGetter(AttackTuning::interval)
        ).apply(instance, AttackTuning::new));
    }

    private record Modifier(float factor, long expires, Scope scope) {}
    private record Summon(Mob mob, long expires, Scope scope) {}
    private record Placement(BossArena.Entry entry, Scope scope) {}
}
