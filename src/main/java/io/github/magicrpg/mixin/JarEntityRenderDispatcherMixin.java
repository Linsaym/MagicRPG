package io.github.magicrpg.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.magicrpg.client.JarVisuals;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class JarEntityRenderDispatcherMixin {
    @Inject(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V",
        ordinal = 0, shift = At.Shift.AFTER))
    private void magicrpg$applyJarScale(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
                                        PoseStack pose, SubmitNodeCollector collector, CallbackInfo callback) {
        JarVisuals.applyAnimationScale(state, pose);
    }
}
