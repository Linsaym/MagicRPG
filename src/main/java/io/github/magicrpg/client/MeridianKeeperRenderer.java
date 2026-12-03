package io.github.magicrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.client.animation.BossModelAnimator;
import io.github.magicrpg.entity.MeridianKeeper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

final class MeridianKeeperRenderer
        extends MobRenderer<MeridianKeeper, MeridianKeeperModel.State, MeridianKeeperModel> {
    private static final Identifier TEXTURE = MagicRpg.id("textures/entity/meridian_keeper.png");
    private static final Identifier AWAKENED_TEXTURE = MagicRpg.id("textures/entity/meridian_keeper_awakened.png");
    private static final RenderType LIGHT = RenderTypes.eyes(MagicRpg.id("textures/entity/meridian_keeper_glow.png"));
    private static final RenderType AWAKENED_LIGHT =
        RenderTypes.eyes(MagicRpg.id("textures/entity/meridian_keeper_awakened_glow.png"));
    private final BossModelAnimator<MeridianKeeperModel.Bone> animator =
        new BossModelAnimator<>(MeridianKeeperAnimations.CLIPS, 3);

    MeridianKeeperRenderer(EntityRendererProvider.Context context) {
        super(context, new MeridianKeeperModel(context.bakeLayer(MeridianKeeperModel.LAYER)), .95F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                               MeridianKeeperModel.State state, float yaw, float pitch) {
                collector.order(1).submitModel(getParentModel(), state, pose, state.awakened ? AWAKENED_LIGHT : LIGHT,
                    light, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
            }
        });
    }

    @Override
    public MeridianKeeperModel.State createRenderState() {
        return new MeridianKeeperModel.State();
    }

    @Override
    public void extractRenderState(MeridianKeeper keeper, MeridianKeeperModel.State state, float partialTick) {
        super.extractRenderState(keeper, state, partialTick);
        state.awakened = keeper.isAwakened();
        state.pose = animator.sample(keeper, partialTick);
    }

    @Override
    public Identifier getTextureLocation(MeridianKeeperModel.State state) {
        return state.awakened ? AWAKENED_TEXTURE : TEXTURE;
    }
}
