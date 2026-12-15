package io.github.magicrpg.compat.reforged.client.mixin;

import io.github.magicrpg.item.PacificationPotion;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.client.WarpEffectClient;

@Mixin(value = WarpEffectClient.class, remap = false)
abstract class PacificationWarpClientMixin {
    @Shadow private static int warpVignetteTicks;
    @Shadow private static int fogTicks;
    @Shadow private static float fogTarget;

    @Inject(method = "clientTick", at = @At("RETURN"))
    private static void magicrpg$clearWarpVisuals(CallbackInfo callback) {
        var player = Minecraft.getInstance().player;
        if (player != null && PacificationPotion.protects(player)) {
            warpVignetteTicks = 0;
            fogTicks = 0;
            fogTarget = 0;
        }
    }
}
