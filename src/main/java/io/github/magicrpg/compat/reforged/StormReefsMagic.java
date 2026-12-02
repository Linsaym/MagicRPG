package io.github.magicrpg.compat.reforged;

import static io.github.magicrpg.compat.reforged.ReforgedIntegration.diary;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.fieldNotes;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.mergeResearch;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.page;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.StormReefs;
import java.util.List;
import thaumcraft.aspect.Aspect;
import thaumcraft.aspect.AspectList;
import thaumcraft.aspect.AspectSync;
import thaumcraft.crafting.CraftingRecipeRef;
import thaumcraft.crafting.InfusionRecipe;
import thaumcraft.crafting.TcIngredient;
import thaumcraft.crafting.TcRecipes;
import thaumcraft.crafting.TcStack;
import thaumcraft.research.ResearchItem;
import thaumcraft.research.ResearchPage;

final class StormReefsMagic {
    private static final String ENTRY = "MAGICRPG_STORM_REEFS";
    private static final String PILOT = "MAGICRPG_STORM_PILOT";
    private static final String REEFHEART = "MAGICRPG_REEFHEART";
    private static final String AMULET = "MAGICRPG_LANDING_AMULET";
    private static final String BELL = "magicrpg:storm_bell";

    private StormReefsMagic() {}

    static void registerResearchAndRecipes() {
        diary(ENTRY, "minecraft:dark_prismarine", ReforgedIntegration.FANG_RESEARCH, 4, 3,
            Aspect.WATER, Aspect.WEATHER, page(ENTRY, 1), page(ENTRY, 2));
        TcRecipes.register(new CraftingRecipeRef(BELL, PILOT, MagicRpg.id("storm_bell"), TcStack.of(BELL)));
        fieldNotes(PILOT, BELL, ENTRY, 4, 5, page(PILOT, 2), page(PILOT, 1), ResearchPage.crafting(BELL),
            page(REEFHEART, 1));
        mergeResearch(REEFHEART, PILOT);
        var heart = StormReefs.REEFHEART.getId().toString();

        var recipe = MagicRpg.LANDING_AMULET.getId().toString();
        var amulet = TcStack.of(recipe);
        var feather = TcIngredient.item("minecraft:feather");
        var string = TcIngredient.item("minecraft:string");
        TcRecipes.register(new InfusionRecipe(recipe, AMULET, amulet, 4,
            new AspectList().add(Aspect.FLIGHT, 24).add(Aspect.TRAVEL, 24)
                .add(Aspect.MOTION, 16).add(Aspect.MAGIC, 12),
            TcIngredient.item("thaumcraft:mundane_amulet"),
            List.of(TcIngredient.item(heart), TcIngredient.item("minecraft:phantom_membrane"),
                feather, feather, string, string)));

        new ResearchItem(AMULET, ReforgedIntegration.BEASTS_CATEGORY,
            new AspectList().add(Aspect.TRAVEL, 3).add(Aspect.FLIGHT, 3).add(Aspect.MOTION, 2), 4, 7, 2, amulet)
            .setParents(PILOT).setParentsHidden("INFUSION").setSecondary()
            .setPages(page(AMULET, 1), ResearchPage.infusion(recipe))
            .registerResearchItem();
    }

    static void registerAspects() {
        AspectSync.addRegistrar(registry -> {
            registry.register(StormReefs.BELL.get(), new AspectList().add(Aspect.METAL, 3).add(Aspect.CRYSTAL, 3)
                .add(Aspect.WEATHER, 4));
            registry.register(StormReefs.REEFHEART.get(), new AspectList().add(Aspect.WATER, 8).add(Aspect.MOTION, 6)
                .add(Aspect.LIFE, 4).add(Aspect.MAGIC, 4));
            registry.registerEntity(StormReefs.STORM_PILOT.get(), new AspectList().add(Aspect.WEATHER, 10)
                .add(Aspect.MECHANISM, 8).add(Aspect.WATER, 6).add(Aspect.ENERGY, 5));
        });
    }
}
