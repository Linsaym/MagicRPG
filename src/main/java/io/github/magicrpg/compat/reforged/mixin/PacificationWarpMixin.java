package io.github.magicrpg.compat.reforged.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.magicrpg.item.PacificationPotion;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.research.WarpEvents;

@Mixin(value = WarpEvents.class, remap = false)
abstract class PacificationWarpMixin {
    // Keep Reforged's research discoveries while suppressing the symptoms of a warp event.
    @Inject(method = "applyWarpEvent", at = @At("HEAD"), cancellable = true)
    private static void magicrpg$preventWarpSymptoms(ServerPlayer player, int intensity, int roll,
                                                       CallbackInfo callback) {
        if (PacificationPotion.protects(player)) {
            callback.cancel();
        }
    }

    @WrapWithCondition(method = "checkWarpEvent(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/util/RandomSource;)V",
        at = @At(value = "INVOKE", target = "Lthaumcraft/platform/ModNetwork;sendToPlayer("
            + "Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"))
    private static boolean magicrpg$allowWarpFlash(ServerPlayer player, CustomPacketPayload payload) {
        return !PacificationPotion.protects(player);
    }

    @Inject(method = "whisper", at = @At("HEAD"), cancellable = true)
    private static void magicrpg$preventWhispers(ServerPlayer player, int message, CallbackInfo callback) {
        if (PacificationPotion.protects(player)) {
            callback.cancel();
        }
    }
}
