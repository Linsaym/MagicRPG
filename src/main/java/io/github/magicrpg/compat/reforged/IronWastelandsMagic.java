package io.github.magicrpg.compat.reforged;

import static io.github.magicrpg.compat.reforged.ReforgedIntegration.diary;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.fieldNotes;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.mergeResearch;
import static io.github.magicrpg.compat.reforged.ReforgedIntegration.page;

import io.github.magicrpg.IronWastelands;
import io.github.magicrpg.MagicRpg;
import java.util.List;
import thaumcraft.aspect.Aspect;
import thaumcraft.aspect.AspectList;
import thaumcraft.aspect.AspectSync;
import thaumcraft.crafting.InfusionRecipe;
import thaumcraft.crafting.TcIngredient;
import thaumcraft.crafting.TcRecipes;
import thaumcraft.crafting.TcStack;
import thaumcraft.research.ResearchItem;
import thaumcraft.research.ResearchPage;

final class IronWastelandsMagic {
    private static final String ENTRY = "MAGICRPG_IRON_WASTELANDS";
    private static final String HISTORY = "MAGICRPG_IRON_WASTELANDS_HISTORY";
    private static final String INHABITANTS = "MAGICRPG_IRON_WASTELANDS_INHABITANTS";

    private static final String KEEPER = "MAGICRPG_MERIDIAN_KEEPER";
    private static final String DIAL = "MAGICRPG_CELESTIAL_DIAL";

    private IronWastelandsMagic() {}

    static void registerResearchAndRecipe() {
        diary(ENTRY, "minecraft:iron_block", ReforgedIntegration.FANG_RESEARCH, 4, -3,
            Aspect.METAL, Aspect.ENTROPY, page(ENTRY, 1), page(ENTRY, 2));
        diary(INHABITANTS, "magicrpg:rusted_iron", ENTRY, 2, -4, Aspect.LIFE, Aspect.ENTROPY,
            page(HISTORY, 1), page(INHABITANTS, 1), page(INHABITANTS, 2));
        mergeResearch(HISTORY, INHABITANTS);

        var core = IronWastelands.MERIDIAN_CORE.getId().toString();
        fieldNotes(KEEPER, core, ENTRY, 4, -5, page(KEEPER, 1), page(KEEPER, 2), page(KEEPER, 3));

        var recipe = MagicRpg.CELESTIAL_DIAL.getId().toString();
        var dial = TcStack.of(recipe);
        var gold = TcIngredient.item("minecraft:gold_ingot");
        var dust = TcIngredient.item("minecraft:glowstone_dust");
        TcRecipes.register(new InfusionRecipe(recipe, DIAL, dial, 5,
            new AspectList().add(Aspect.LIGHT, 32).add(Aspect.MECHANISM, 24)
                .add(Aspect.ORDER, 16).add(Aspect.MAGIC, 16),
            TcIngredient.item(core),
            List.of(TcIngredient.item("minecraft:clock"), TcIngredient.item("minecraft:daylight_detector"),
                gold, gold, dust, dust)));

        new ResearchItem(DIAL, ReforgedIntegration.BEASTS_CATEGORY,
            new AspectList().add(Aspect.LIGHT, 3).add(Aspect.ORDER, 3).add(Aspect.MECHANISM, 2), 4, -7, 2, dial)
            .setParents(KEEPER).setParentsHidden("INFUSION").setSecondary()
            .setPages(page(DIAL, 1), ResearchPage.infusion(recipe))
            .registerResearchItem();
    }

    static void registerAspects() {
        AspectSync.addRegistrar(registry -> {
            registry.register(IronWastelands.RUSTED_IRON_ITEM.get(), new AspectList()
                .add(Aspect.METAL, 4).add(Aspect.ENTROPY, 2));
            registry.register(IronWastelands.METAL_PLATES_ITEM.get(), new AspectList()
                .add(Aspect.METAL, 4).add(Aspect.ORDER, 2));
            registry.register(IronWastelands.IRON_RUBBLE_ITEM.get(), new AspectList()
                .add(Aspect.METAL, 2).add(Aspect.EARTH, 1).add(Aspect.ENTROPY, 1));
            registry.register(IronWastelands.ASHEN_SOIL_ITEM.get(), new AspectList()
                .add(Aspect.EARTH, 2).add(Aspect.FIRE, 1));
            registry.register(IronWastelands.MERIDIAN_CORE.get(), new AspectList()
                .add(Aspect.MECHANISM, 6).add(Aspect.LIGHT, 5).add(Aspect.ORDER, 4));
            registry.registerEntity(IronWastelands.MERIDIAN_KEEPER.get(), new AspectList()
                .add(Aspect.METAL, 12).add(Aspect.MECHANISM, 10).add(Aspect.LIGHT, 8).add(Aspect.ORDER, 6));
            registry.registerEntity(IronWastelands.IRON_COLOSSUS.get(), new AspectList()
                .add(Aspect.METAL, 10).add(Aspect.MECHANISM, 6).add(Aspect.MOTION, 4));
            registry.registerEntity(IronWastelands.LARGE_IRON_GOLEM.get(), new AspectList()
                .add(Aspect.METAL, 7).add(Aspect.MECHANISM, 4).add(Aspect.MOTION, 3));
            registry.registerEntity(IronWastelands.FLESH_TITAN.get(), new AspectList()
                .add(Aspect.FLESH, 9).add(Aspect.ENTROPY, 5).add(Aspect.BEAST, 4));
            registry.registerEntity(IronWastelands.HOLLOWED.get(), new AspectList()
                .add(Aspect.UNDEAD, 4).add(Aspect.FLESH, 3));
            registry.registerEntity(IronWastelands.ZOMBIE_THAUMATURGE.get(), new AspectList()
                .add(Aspect.UNDEAD, 4).add(Aspect.MAGIC, 3).add(Aspect.MOTION, 2));
        });
    }
}
