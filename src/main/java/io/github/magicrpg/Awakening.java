package io.github.magicrpg;

import io.github.magicrpg.boss.BossMob;
import io.github.magicrpg.entity.AmberArcher;
import io.github.magicrpg.entity.MeadowPaladin;
import io.github.magicrpg.entity.MeridianKeeper;
import io.github.magicrpg.entity.StormPilot;
import io.github.magicrpg.world.AwakeningArenaBlock;
import io.github.magicrpg.world.AwakeningSealBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.Nullable;

public final class Awakening {
    public static final DeferredBlock<AwakeningSealBlock> SEAL = MagicRpg.BLOCKS.registerBlock(
        "awakening_seal", AwakeningSealBlock::new, () -> BlockBehaviour.Properties.of()
            .strength(3, 1200).sound(SoundType.DEEPSLATE).pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredItem<BlockItem> SEAL_ITEM = MagicRpg.ITEMS.registerItem("awakening_seal",
        properties -> SEAL.get().createItem(properties.useBlockDescriptionPrefix().rarity(Rarity.RARE)));
    public static final DeferredBlock<AwakeningArenaBlock> ARENA_BLOCK = MagicRpg.BLOCKS.registerBlock(
        "awakening_arena", AwakeningArenaBlock::new, () -> BlockBehaviour.Properties.of()
            .strength(-1, 3600000).sound(SoundType.STONE).pushReaction(PushReaction.IMMOVEABLE)
            .lightLevel(state -> state.getValue(AwakeningArenaBlock.TILE).light()).noLootTable());

    private Awakening() {}

    static void register() {
        Trial.values(); // Register the trophies before the item registry is bound.
        NeoForge.EVENT_BUS.addListener(Awakening::dropTrophy);
    }

    public static @Nullable Trial trial(BossMob boss) {
        return switch (boss) {
            case MeadowPaladin ignored -> Trial.PALADIN;
            case AmberArcher ignored -> Trial.ARCHER;
            case MeridianKeeper ignored -> Trial.KEEPER;
            case StormPilot ignored -> Trial.PILOT;
            default -> null;
        };
    }

    private static void dropTrophy(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof BossMob boss) || !boss.isAwakened()
            || !(boss.level() instanceof ServerLevel level) || !level.getGameRules().get(GameRules.MOB_DROPS)) {
            return;
        }
        var trial = trial(boss);
        if (trial != null) {
            var drop = new ItemEntity(level, boss.getX(), boss.getY() + .25, boss.getZ(), trial.trophy().toStack());
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
    }

    public enum Trial {
        PALADIN("ichor_oath_crest", "ICHORCLOTH_BOOTS_GEM", 14),
        ARCHER("ichor_heartwood", "ICHORCLOTH_CHEST_GEM", 14),
        KEEPER("ichor_sun_disc", "ICHORCLOTH_LEGS_GEM", 16),
        PILOT("ichor_storm_lens", "ICHORCLOTH_HELM_GEM", 20);

        private final DeferredItem<Item> trophy;
        private final String recipe;
        private final int radius;

        Trial(String trophy, String recipe, int radius) {
            this.trophy = MagicRpg.ITEMS.registerSimpleItem(trophy, properties -> properties.rarity(Rarity.EPIC));
            this.recipe = recipe;
            this.radius = radius;
        }

        public DeferredItem<Item> trophy() { return trophy; }
        public String recipe() { return recipe; }
        public int radius() { return radius; }

        public boolean contains(double x, double z) {
            double u = Math.abs(x), v = Math.abs(z);
            return switch (this) {
                case PALADIN -> u <= radius && v <= radius && u + v <= radius + 8;
                case ARCHER -> u <= radius && v <= radius - 2 && u + v <= radius + 7;
                case KEEPER, PILOT -> x * x + z * z <= radius * radius;
            };
        }
    }
}
