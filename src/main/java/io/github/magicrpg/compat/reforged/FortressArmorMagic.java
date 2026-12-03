package io.github.magicrpg.compat.reforged;

import static io.github.magicrpg.compat.reforged.ReforgedIntegration.page;

import io.github.magicrpg.MagicRpg;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.registries.DeferredItem;
import thaumcraft.aspect.Aspect;
import thaumcraft.aspect.AspectList;
import thaumcraft.aspect.AspectSync;
import thaumcraft.crafting.InfusionCrafting;
import thaumcraft.crafting.InfusionRecipe;
import thaumcraft.crafting.TcIngredient;
import thaumcraft.crafting.TcRecipes;
import thaumcraft.crafting.TcStack;
import thaumcraft.item.armor.FortressArmorItem;
import thaumcraft.item.gear.TcMaterials;
import thaumcraft.platform.TcArmorMaterial;
import thaumcraft.registry.ModItems;
import thaumcraft.research.ResearchItem;
import thaumcraft.research.ResearchPage;

public final class FortressArmorMagic {
    private static final String RESEARCH = "MAGICRPG_REINFORCED_FORTRESS_ARMOR";
    private static final ArmorMaterial REINFORCED_MATERIAL = reinforcedMaterial(TcMaterials.FORTRESS_ARMOR);

    private FortressArmorMagic() {}

    public static Item createArmor(Item.Properties properties, ArmorType type) {
        return new FortressArmorItem(properties.humanoidArmor(REINFORCED_MATERIAL, type).rarity(Rarity.RARE));
    }

    private static ArmorMaterial reinforcedMaterial(TcArmorMaterial base) {
        return new ArmorMaterial(base.durabilityMultiplier(),
            Map.of(ArmorType.HELMET, base.helmetDefense() + 2, ArmorType.CHESTPLATE, base.chestplateDefense() + 3,
                ArmorType.LEGGINGS, base.leggingsDefense() + 3),
            base.enchantability(), base.equipSound(), ArmorMaterials.NETHERITE.toughness() + 0.5F,
            base.knockbackResistance(), base.repairItems(), ResourceKey.create(EquipmentAssets.ROOT_ID, base.assetId()));
    }

    static void registerResearchAndRecipes() {
        String helmet = registerRecipe(ModItems.FORTRESS_HELMET, MagicRpg.REINFORCED_FORTRESS_HELMET, 24);
        String chestplate = registerRecipe(ModItems.FORTRESS_CHESTPLATE, MagicRpg.REINFORCED_FORTRESS_CHESTPLATE, 36);
        String leggings = registerRecipe(ModItems.FORTRESS_LEGGINGS, MagicRpg.REINFORCED_FORTRESS_LEGGINGS, 32);
        allowHelmetAugmentations(TcIngredient.item(helmet));

        new ResearchItem(RESEARCH, ReforgedIntegration.BEASTS_CATEGORY,
            new AspectList().add(Aspect.ARMOR, 5).add(Aspect.METAL, 4).add(Aspect.ORDER, 3),
            11, 4, 2, TcStack.of(chestplate))
            .setParentsHidden("ARMORFORTRESS")
            .setSecondary()
            .setPages(page(RESEARCH, 1), ResearchPage.infusion(helmet), ResearchPage.infusion(chestplate),
                ResearchPage.infusion(leggings))
            .registerResearchItem();
    }

    private static String registerRecipe(DeferredItem<? extends Item> base, DeferredItem<Item> reinforced,
                                         int armorEssentia) {
        String key = reinforced.getId().toString();
        var thaumium = TcIngredient.item(ModItems.THAUMIUM_INGOT.getId().toString());
        TcRecipes.register(new InfusionRecipe(key, RESEARCH, TcStack.of(key), 5,
            new AspectList().add(Aspect.ARMOR, armorEssentia).add(Aspect.METAL, 32).add(Aspect.ORDER, 16)
                .add(Aspect.MAGIC, 16),
            TcIngredient.item(base.getId().toString()), List.of(TcIngredient.item("minecraft:netherite_ingot"),
                thaumium, thaumium, TcIngredient.item(MagicRpg.ECHO_RIVET.getId().toString()))));
        return key;
    }

    private static void allowHelmetAugmentations(TcIngredient reinforcedHelmet) {
        for (String key : List.of("HelmGoggles", "MaskGrinningDevil", "MaskAngryGhost", "MaskSippingFiend")) {
            if (TcRecipes.get(key) instanceof InfusionRecipe recipe && InfusionCrafting.isTagResult(recipe.result())) {
                // Reforged applies these augmentations to a copy of the input helmet.
                TcRecipes.register(new InfusionRecipe(key, recipe.research(), recipe.result(), recipe.instability(),
                    recipe.aspects(), TcIngredient.anyOf(recipe.central(), reinforcedHelmet), recipe.components()));
            }
        }
    }

    public static ItemStack transferArmorComponents(String key, ItemStack input, ItemStack output) {
        if (output.isEmpty() || !(TcRecipes.get(key) instanceof InfusionRecipe recipe)
            || !RESEARCH.equals(recipe.research())) {
            return output;
        }
        if (!recipe.central().test(input)) {
            return ItemStack.EMPTY;
        }

        ItemStack result = input.transmuteCopy(output.getItem(), output.getCount());
        result.copyFrom(DataComponents.ATTRIBUTE_MODIFIERS, output);
        return result;
    }

    static void registerAspects() {
        AspectSync.addRegistrar(registry -> {
            registry.register(MagicRpg.REINFORCED_FORTRESS_HELMET.get(), armorAspects(8));
            registry.register(MagicRpg.REINFORCED_FORTRESS_CHESTPLATE.get(), armorAspects(12));
            registry.register(MagicRpg.REINFORCED_FORTRESS_LEGGINGS.get(), armorAspects(10));
        });
    }

    private static AspectList armorAspects(int armor) {
        return new AspectList().add(Aspect.ARMOR, armor).add(Aspect.METAL, 10).add(Aspect.MAGIC, 5);
    }
}
