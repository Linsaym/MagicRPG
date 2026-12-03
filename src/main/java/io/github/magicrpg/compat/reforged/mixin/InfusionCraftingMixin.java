package io.github.magicrpg.compat.reforged.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.magicrpg.compat.reforged.FortressArmorMagic;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import thaumcraft.crafting.InfusionCrafting;

@Mixin(value = InfusionCrafting.class, remap = false)
abstract class InfusionCraftingMixin {
    @ModifyExpressionValue(method = "result", at = @At(value = "INVOKE",
        target = "Lthaumcraft/crafting/TcStack;create()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack magicrpg$transferArmorComponents(ItemStack output, Level level, int type,
                                                               String recipeKey, ItemStack input) {
        return FortressArmorMagic.transferArmorComponents(recipeKey, input, output);
    }
}
