package io.github.magicrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.client.animation.BossModelAnimator;
import io.github.magicrpg.entity.AmberArcher;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

final class AmberArcherRenderer extends MobRenderer<AmberArcher, AmberArcherModel.State, AmberArcherModel> {
    private static final Identifier TEXTURE = MagicRpg.id("textures/entity/amber_archer.png");
    private static final Identifier AWAKENED_TEXTURE = MagicRpg.id("textures/entity/amber_archer_awakened.png");
    private static final RenderType AWAKENED_STITCHING =
        RenderTypes.eyes(MagicRpg.id("textures/entity/amber_archer_awakened_glow.png"));
    private final BossModelAnimator<AmberArcherModel.Bone> animator = new BossModelAnimator<>(AmberArcherAnimations.CLIPS, 2);

    AmberArcherRenderer(EntityRendererProvider.Context context) {
        super(context, new AmberArcherModel(AmberArcherGeometry.createRoot()), .43F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                               AmberArcherModel.State state, float yaw, float pitch) {
                if (state.awakened) {
                    collector.order(1).submitModel(getParentModel(), state, pose, AWAKENED_STITCHING, light,
                        OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
                }
            }
        });
    }

    @Override
    public AmberArcherModel.State createRenderState() {
        return new AmberArcherModel.State();
    }

    @Override
    public void extractRenderState(AmberArcher entity, AmberArcherModel.State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.awakened = entity.isAwakened();
        state.pose = animator.sample(entity, partialTick);
        var cue = entity.animationCue();
        var clip = AmberArcherAnimations.CLIPS.get(cue.clip());
        state.walkWeight = 1;
        if (clip != null) {
            float elapsed = cue.elapsed(entity.level().getGameTime(), partialTick);
            state.walkWeight = Mth.clamp(1 - Math.min(elapsed, clip.duration() - elapsed) / 5, 0, 1);
        }
    }

    @Override
    public Identifier getTextureLocation(AmberArcherModel.State state) {
        return state.awakened ? AWAKENED_TEXTURE : TEXTURE;
    }
}
