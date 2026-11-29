package io.github.magicrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.magicrpg.jar.ContainmentJarEntity;
import io.github.magicrpg.jar.JarContents;
import io.github.magicrpg.jar.JarSize;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class ContainmentJarRenderer implements BlockEntityRenderer<ContainmentJarEntity, ContainmentJarRenderer.State> {
    private final EntityRenderDispatcher dispatcher;
    private final Map<ContainmentJarEntity, Preview> previews = new WeakHashMap<>();

    ContainmentJarRenderer(BlockEntityRendererProvider.Context context) {
        dispatcher = context.entityRenderer();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ContainmentJarEntity jar, State state, float partialTick, Vec3 camera,
                                   @Nullable CrumblingOverlay crumble) {
        BlockEntityRenderer.super.extractRenderState(jar, state, partialTick, camera, crumble);
        state.mob = null;
        state.bossAura = false;
        var level = jar.getLevel();
        var contents = jar.contents();
        if (level == null || contents == null) {
            previews.remove(jar);
            return;
        }
        var size = jar.size();
        double time = level.getGameTime() + partialTick;
        double phase = time * 0.075 + (jar.getBlockPos().asLong() & 31);
        state.bossAura = size == JarSize.BOSS;
        state.time = time + (jar.getBlockPos().asLong() & 63);
        var preview = previews.get(jar);
        if (preview == null || !preview.contents.equals(contents)) {
            preview = new Preview(contents, JarCreaturePreview.create(contents, level));
            previews.put(jar, preview);
        }
        var mob = preview.mob;
        if (mob == null) {
            return;
        }

        float front = jar.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        float facing = front - 18 + (float) Math.sin(phase * 0.52) * 16;
        boolean floating = JarCreaturePreview.floatsInJar(mob);
        var position = Vec3.atBottomCenterOf(jar.getBlockPos()).add(0, size.innerFloor(), 0);
        state.mob = JarCreaturePreview.extract(dispatcher, mob, position, facing, (int) (time % 24_000), partialTick);
        state.mob.lightCoords = state.bossAura ? LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, 7)
            : state.lightCoords;
        if (state.mob instanceof LivingEntityRenderState living) {
            living.yRot = (float) Math.sin(phase) * 14;
            living.xRot = (float) Math.sin(phase * 0.72) * 6;
            living.walkAnimationPos = (float) (phase * 3);
            living.walkAnimationSpeed = floating ? 0 : 0.12F + (float) Math.sin(phase * 0.71) * 0.06F;
        }
        state.scale = JarCreaturePreview.scale(size, mob);
        state.lift = size.innerFloor() + (floating ? 0.061 + Math.sin(phase * 1.25) * 0.024
            : (Math.sin(phase * 1.4) + 1) * 0.008);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.mob != null) {
            pose.pushPose();
            pose.translate(0.5, state.lift, 0.5);
            pose.scale(state.scale, state.scale, state.scale);
            dispatcher.getRenderer(state.mob).submit(state.mob, pose, collector, camera);
            pose.popPose();
        }
        if (state.bossAura) {
            BossJarAura.submit(state.time, state.blockPos, pose, collector, camera);
        }
    }

    static final class State extends BlockEntityRenderState {
        private @Nullable EntityRenderState mob;
        private float scale;
        private double lift;
        private double time;
        private boolean bossAura;
    }

    private record Preview(JarContents contents, @Nullable LivingEntity mob) {}
}
