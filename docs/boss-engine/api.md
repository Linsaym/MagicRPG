# Справочник Java API

Основной пакет — `io.github.magicrpg.boss`. Сигнатуры ниже приведены для `B extends BossMob`.

## Описание боя

| Java API | Поведение |
| --- | --- |
| `new BossFight<B>(B boss, BossEncounter<B> encounter)` | Контроллер. Верни его из `protected BossFight<?> bossFight()` своей сущности. |
| `new BossEncounter<B>(Predicate<BossContext<B>> activeWhen, BiPredicate<B, LivingEntity> canHit, List<Phase<B>> phases)` | Условия активности, дополнительный фильтр целей и упорядоченные фазы. Перегрузка с одним списком использует текущую цель для активации. |
| `new BossEncounter.Phase<B>(Identifier id, Predicate<BossContext<B>> condition, List<BossAbility<B>> abilities)` | Условная фаза. Перегрузка `(Identifier, List<BossAbility<B>>)` всегда доступна. |
| `BossAbility.<B>builder(Identifier id, int duration)` | Положительная длительность в тиках. Один ID может использоваться несколькими фазами, если они ссылаются на одно определение. |
| `Builder<B> cooldown(int ticks)`, `priority(int value)`, `animation(int clipId)` | Настройки выбора и воспроизведения. Положительный ID клипа связывает способность с клиентским клипом. ID 0 зарезервирован для обычной позы. |
| `Builder<B> phaseInterval(int ticks)` | Проверяет возможность старта на положительных кратных интервала от начала фазы. Используй для атак с фиксированным расписанием, например рывка Ткача. |
| `Builder<B> attackDamage(float amount)`, `attackDamage(float amount, Component hint)`, `specialAttack(Component hint)` | Добавляют атаку в редактор палочки. Число задаёт исходный базовый урон. Для особого правила `specialAttack` добавь пояснение и прочитай числовое значение в действии. |
| `Builder<B> requires(Predicate<BossContext<B>> predicate)` | Дополнительное условие старта. Последовательные вызовы объединяются через И. |
| `Builder<B> interruptWhen(InterruptRule<B> rule)` | Правило принимает контекст, `DamageSource` и величину после временных множителей, до брони. Вызывается после успешного получения урона выжившим боссом. |
| `Builder<B> at(int tick, BossAction<B> action)`, `during(int first, int last, int interval, BossAction<B> action)`, `BossAbility<B> build()` | Расписание и создание способности. Допускается до 128 записей. |
| `BossAction.all(BossAction<B>... actions)`, `BossAction.when(Predicate<BossContext<B>> condition, BossAction<B> action)` | Последовательное исполнение и условное действие. Прерывание останавливает оставшиеся действия. |
| `BossFight<B>.interrupt()` | Явно прерывает текущую способность. Возвращает `true`, если она была активна. |
| `BossFight<B>.tuneAttack(Identifier id, Optional<Float> damage, Optional<Integer> interval)` | Задаёт урон и интервал на конкретном боссе. Пустое значение возвращает соответствующий исходный параметр. Возвращает `false` для неизвестной атаки, неконечного или отрицательного урона и недопустимого интервала. |

## Возвращение после смерти

- `protected int BossMob.respawnDelayTicks()` задаёт срок возвращения. По умолчанию 12 000 тиков. Переопредели с `0`, чтобы отключить возвращение для конкретного босса.
- `protected Vec3 BossMob.legacyRespawnPosition()` восстанавливает исходную точку сущности из старого сохранения. По умолчанию использует пост из `Mob.getHomePosition()`, а при его отсутствии текущую позицию.
- `BossRespawns.isPending(ServerLevel level, EntityType<? extends BossMob> type, BlockPos pos)` проверяет ожидающее возвращение в точке. Используй при ручном призыве в ту же точку.
- `BossMob.reserveArenaForContainment(ServerLevel level)` сохраняет за пойманным боссом его исходную точку до смерти. `BossRespawns.isArenaReserved(ServerLevel level, EntityType<? extends BossMob> type, BlockPos pos)` проверяет, занята ли точка. Проверяй её при ручном призыве, как у Грозового колокола.
- `BossMob.relocateArena(BlockPos pos)` переносит активную арену в точку освобождения и сохраняет исходную точку возвращения. Переопредели этот метод, если босс хранит собственный пост или якорь.

## Пробуждение

- `BossMob.awaken()` подготавливает восстановленного босса перед добавлением в мир. Повторный вызов безопасен. Исходная точка возвращения сохраняется. `BossMob.isAwakened()` доступен в предикатах выбора атак и в клиентских рендерах.
- `BossArena.spawnRitual(ServerLevel level, BossMob boss, BlockPos center, int radius, Map<BlockPos, BlockState> floor, Predicate<BlockPos> mayPlace)` принимает босса, уже поставленного в точку с центром `center`, и плитки на один блок ниже. Ритуал проверяет `mayPlace` для каждой меняемой клетки, заменяет блоки пола и расчищает столбцы над ними на высоту хитбокса босса. После `true` вызывающий код освобождает клетку `center`, например убирает банку. При отказе движок восстанавливает все клетки, которые успел изменить.
- Перегрузка `spawnRitual(..., Player activator)` позволяет инициатору стоять в пределах хитбокса босса во время пробуждения.

## Контекст исполнения

- `B boss()`, `ServerLevel level()`, `Optional<LivingEntity> target()`, `boolean isHostile(LivingEntity entity)`.
- `Optional<Identifier> phase()`, `long phaseTicks()`, `Optional<Identifier> lastCompleted()`, `Optional<BossAbility<B>> ability()`, `int elapsed()`, `boolean isCasting()`, `void interrupt()`.
- `Optional<Float> attackDamage()` возвращает базовый урон текущей атаки с учётом настройки. В собственной логике выстрела или попадания используй это значение. Для `specialAttack` пустое значение выбирает исходное правило.
- `int attackInterval(BossAbility<B> attack)` возвращает интервал с учётом настройки и модификатора пробуждения для обычных кулдаунов.
- `new BossContext.Key<T>(Class<T> type)`, `<T> void remember(Key<T> key, T value)`, `<T> Optional<T> recall(Key<T> key)`. Объявляй ключ один раз, храни значения в контексте конкретного исполнения.
- `void damageMultiplier(Identifier key, float factor, int ticks, Scope scope)`. `0` создаёт щит, значения выше `1` усиливают входящий урон. Повтор ключа заменяет эффект, разные ключи перемножаются. Множители обходятся источниками с тегом `BYPASSES_INVULNERABILITY`.
- `<M extends Mob> Optional<M> summon(EntityType<M> type, Vec3 at, int ticks, Scope scope)`, `void retargetSummons()`. Призыв назначает цель способности. Повторное наведение использует текущую цель босса или сбрасывает её у призванных мобов.
- `boolean temporaryBlock(BlockPos pos, BlockState state, int ticks, Scope scope)`. Возвращает `false`, если клетка занята, тип блока не поддерживается или исчерпан лимит. См. [ограничения арены](architecture.md#временные-ресурсы).
- `boolean removeFloor(List<BlockPos> positions, Predicate<BlockState> removable, int ticks)`. Снимает пол пачкой на время способности. Все исходные блоки должны быть загружены, пройти предикат и не содержать жидкости или блочной сущности. При отказе пачка возвращается в исходное состояние.
- `boolean startDrop(ServerPlayer player, Vec3 start, List<Vec3> landings, Vec3 recovery, int ticks, double speed)`. Запускает управляемый спуск против допустимой цели. Первый элемент `landings` резервируется за ней. Вызывающая способность проверяет свободные опоры в радиусе спасения по всей траектории. Точка `recovery` вне съёмного пола нужна при отмене. Допустимы 1–120 тиков и скорость до 0,25 блока за тик.
- `BossDrop.findLanding(ServerPlayer player, int radius, Predicate<Vec3> canStand)` проверяет срок, фактическую дистанцию и занятость опоры. Вызывай `BossDrop.complete(player)` перед разрешённой телепортацией. При истечении срока спуск поражает уроном пустоты.

Методы, создающие временные ресурсы или меняющие память, вызывай только из действий активной способности. Предикаты выбора используют контекст для чтения.

## Геометрия, эффекты и движение

| Java API | Поведение |
| --- | --- |
| `new BossZone.Circle(double radius)`, `new BossZone.Cone(double radius, double halfAngleDegrees)`, `new BossZone.Line(double length, double halfWidth)`, `new BossZone.Ring(double innerRadius, double outerRadius)` | Геометрия в горизонтальной плоскости. Полуугол конуса измеряется в градусах. Линия — прямоугольная полоса вперёд от точки установки. |
| `BossZone.Placed at(Vec3 origin, float yaw, double halfHeight)` | Устанавливает фигуру. Minecraft yaw 0 направлен вдоль +Z. Установленная зона даёт `bounds()`, `contains(Vec3 feet)` и `outline(int points, Consumer<Vec3> visitor)`. |
| `BossActions.warning(Function<BossContext<B>, BossZone.Placed> zone, ParticleOptions particle, int points)` | Рисует контур из 8–96 точек. Зафиксируй одну зону для предупреждения и удара. |
| `BossActions.hit(Function<BossContext<B>, BossZone.Placed> zone, Damage<B> damage)` | Применяет `new Damage<B>(Function<B, DamageSource> source, float amount, double knockback, boolean requireSight)`. Урон берётся из контекста атаки, если там задано число, иначе из `Damage`. Проверка видимости идёт от босса. |
| `BossActions.wave(int first, int last, double radius, double thickness, double halfHeight, Function<BossContext<B>, Vec3> origin, Damage<B> damage, ParticleOptions particle)` | Расширяющийся фронт. Вызывай одним экземпляром действия через `during` от `first` до `last`, включая финальный тик. Волна запоминает уже затронутые цели и покрывает радиальный промежуток между вызовами. |
| `BossActions.dash(Function<BossContext<B>, Vec3> direction, double speed)`, `leap(Function<BossContext<B>, Vec3> direction, double speed, double rise)` | Устанавливают импульс, дальше действуют обычные столкновения Minecraft. Прыжок начинается на земле. Скорости в блоках за тик. |
| `BossActions.charge(Function<BossContext<B>, Vec3> destination, double speed, BiConsumer<BossContext<B>, LivingEntity> onContact)` | Движется к точке, зафиксированной при первом вызове. Вызывай один экземпляр действия через `during` с шагом 1. Скорость до 3 блоков за тик, начальная дистанция до 48 блоков. Действие проходит сквозь сущностей и вызывает `onContact` один раз для каждой допустимой цели на пути. Препятствие, граница мира или незагруженный чанк прерывают способность. |
| `BossActions.pinPlayer()` | Каждый вызов удерживает выбранного игрока в точке первого вызова и гасит скорость. Используй один экземпляр через `during` с шагом 1. Направление взгляда и активное использование предмета сохраняются. Потеря цели или загромождение точки прерывает способность. |
| `BossActions.teleport(Function<BossContext<B>, Vec3> destination)`, `boolean tryTeleport(BossContext<?> context, Vec3 at)` | Телепортирует при наличии свободного места в загруженной области. Выбор поверхности и проверку пола при необходимости добавляет способность. |
| `BossActions.particles(Function<BossContext<B>, Vec3> position, ParticleOptions particle, int count, Vec3 spread, double speed)`, `sound(SoundEvent sound, float volume, float pitch)` | Отправляют эффекты с сервера с учётом общего бюджета босса. |
| `BossActions.particleLine(Function<BossContext<B>, Vec3> start, Function<BossContext<B>, Vec3> end, ParticleOptions particle, int points)` | Рисует отрезок в пространстве. Отрезок ограничен 48 блоками и общим бюджетом частиц. |

См. [API клипов и дорожек](animation.md#java-api).
