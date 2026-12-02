package io.github.magicrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.client.animation.BossModelAnimator;
import io.github.magicrpg.entity.RiftWeaver;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

final class RiftWeaverRenderer extends MobRenderer<RiftWeaver, RiftWeaverModel.State, RiftWeaverModel> {
    private static final Identifier TEXTURE = MagicRpg.id("textures/entity/rift_weaver.png");
    private static final RenderType GLOW = RenderTypes.eyes(MagicRpg.id("textures/entity/rift_weaver_glow.png"));
    private final BossModelAnimator<RiftWeaverModel.Bone> animator = new BossModelAnimator<>(RiftWeaverAnimations.CLIPS, 3);

    RiftWeaverRenderer(EntityRendererProvider.Context context) {
        super(context, new RiftWeaverModel(context.bakeLayer(RiftWeaverModel.LAYER)), 1.15F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                               RiftWeaverModel.State state, float yaw, float pitch) {
                collector.order(1).submitModel(getParentModel(), state, pose, GLOW, light, OverlayTexture.NO_OVERLAY,
                    -1, null, state.outlineColor);
            }
        });
    }

    @Override
    public RiftWeaverModel.State createRenderState() {
        return new RiftWeaverModel.State();
    }

    @Override
    public void extractRenderState(RiftWeaver weaver, RiftWeaverModel.State state, float partialTick) {
        super.extractRenderState(weaver, state, partialTick);
        state.pose = animator.sample(weaver, partialTick);
    }

    @Override
    public Identifier getTextureLocation(RiftWeaverModel.State state) {
        return TEXTURE;
    }
}
