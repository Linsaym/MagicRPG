package io.github.magicrpg.compat.reforged.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import thaumcraft.client.render.ThaumometerItemRenderer;
import thaumcraft.client.render.WorldRendering;

@Mixin(value = ThaumometerItemRenderer.class, remap = false)
abstract class ThaumometerLensLightMixin {
    @Redirect(method = "beginScreen", at = @At(value = "INVOKE",
        target = "Lthaumcraft/client/render/ThaumometerItemRenderer;screenLight(I)I"))
    private static int magicrpg$steadyLensLight(int phase) {
        // Use the midpoint of Reforged's 190–210 light range for the glass quad.
        return WorldRendering.emissiveLight(200.0F);
    }
}
