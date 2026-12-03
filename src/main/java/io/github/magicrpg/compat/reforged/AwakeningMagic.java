package io.github.magicrpg.compat.reforged;

import io.github.magicrpg.Awakening;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.fml.ModList;
import thaumcraft.aspect.Aspect;
import thaumcraft.aspect.AspectList;
import thaumcraft.aspect.AspectSync;
import thaumcraft.crafting.InfusionRecipe;
import thaumcraft.crafting.ShapedArcaneRecipe;
import thaumcraft.crafting.TcIngredient;
import thaumcraft.crafting.TcRecipe;
import thaumcraft.crafting.TcRecipes;
import thaumcraft.crafting.TcStack;
import thaumcraft.research.ResearchPage;

public final class AwakeningMagic {
    private static final String RESEARCH = "MAGICRPG_AWAKENING_SEAL";
    private static final String TINKERER = "thaumictinkerer";

    private AwakeningMagic() {}

    static void registerResearchAndRecipe() {
        String seal = Awakening.SEAL_ITEM.getId().toString();
        var gold = TcIngredient.item("minecraft:gold_ingot");
        var brick = TcIngredient.item("thaumcraft:arcane_stone_bricks");
        TcRecipes.register(new ShapedArcaneRecipe(seal, RESEARCH, TcStack.of(seal),
            new AspectList().add(Aspect.EARTH, 20).add(Aspect.FIRE, 20).add(Aspect.ORDER, 30), 3, 3,
            List.of(gold, brick, gold, brick, TcIngredient.item("minecraft:crying_obsidian"), brick, gold, brick, gold)));

        var pages = new ArrayList<>(List.of(ReforgedIntegration.page(RESEARCH, 1), ResearchPage.arcane(seal),
            ReforgedIntegration.page(RESEARCH, 2)));
        if (ModList.get().isLoaded(TINKERER)) {
            pages.add(ReforgedIntegration.page(RESEARCH, 3));
        }
        ReforgedIntegration.diary(RESEARCH, seal, ContainmentJarMagic.RESEARCH, 2, 2, Aspect.MAGIC, Aspect.ORDER,
            pages.toArray(ResearchPage[]::new));
    }

    static void registerAspects() {
        AspectSync.addRegistrar(registry -> {
            registry.register(Awakening.SEAL_ITEM.get(),
                new AspectList().add(Aspect.MAGIC, 8).add(Aspect.EARTH, 6).add(Aspect.ORDER, 6).add(Aspect.FIRE, 4));
            for (var trial : Awakening.Trial.values()) {
                Aspect affinity = switch (trial) {
                    case PALADIN -> Aspect.ARMOR;
                    case ARCHER -> Aspect.TREE;
                    case KEEPER -> Aspect.FIRE;
                    case PILOT -> Aspect.WEATHER;
                };
                registry.register(trial.trophy().get(),
                    new AspectList().add(Aspect.MAGIC, 12).add(Aspect.LIGHT, 8).add(affinity, 10));
            }
        });
    }

    public static TcRecipe requireAwakeningTrophy(TcRecipe original) {
        if (!(original instanceof InfusionRecipe recipe) || !recipe.result().item().getNamespace().equals(TINKERER)
            || recipe.components().isEmpty()) {
            return original;
        }
        for (var trial : Awakening.Trial.values()) {
            if (trial.recipe().equals(recipe.key())) {
                var pedestalItems = new ArrayList<>(recipe.components());
                // Exchange one reagent so the infusion still fits on the same twelve pedestals.
                pedestalItems.set(pedestalItems.size() - 1, TcIngredient.item(trial.trophy().getId().toString()));
                return new InfusionRecipe(recipe.key(), recipe.research(), recipe.result(), recipe.instability(),
                    recipe.aspects(), recipe.central(), List.copyOf(pedestalItems));
            }
        }
        return original;
    }
}
