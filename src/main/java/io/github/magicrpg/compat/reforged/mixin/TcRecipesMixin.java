package io.github.magicrpg.compat.reforged.mixin;

import io.github.magicrpg.compat.reforged.AwakeningMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import thaumcraft.crafting.TcRecipe;
import thaumcraft.crafting.TcRecipes;

@Mixin(value = TcRecipes.class, remap = false)
public abstract class TcRecipesMixin {
    @ModifyVariable(method = "register", at = @At("HEAD"), argsOnly = true)
    private static TcRecipe magicrpg$requireAwakeningTrophy(TcRecipe recipe) {
        return AwakeningMagic.requireAwakeningTrophy(recipe);
    }
}
