package io.github.magicrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.magicrpg.ContainmentJars;
import io.github.magicrpg.jar.JarContents;
import io.github.magicrpg.jar.JarSize;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

final class ContainmentJarItemRenderer implements SpecialModelRenderer<ContainmentJarItemRenderer.Miniature> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final CameraRenderState DISPLAY_CAMERA = new CameraRenderState();
    private final JarSize size;
    private final Map<JarContents, Optional<Miniature>> miniatures = new WeakHashMap<>();
    private WeakReference<ClientLevel> previewLevel = new WeakReference<>(null);

    private ContainmentJarItemRenderer(JarSize size) {
        this.size = size;
    }

    @Override
    public @Nullable Miniature extractArgument(ItemStack stack) {
        var contents = stack.get(ContainmentJars.CONTENTS.get());
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level != previewLevel.get()) {
            miniatures.clear();
            previewLevel = new WeakReference<>(level);
        }
        if (contents == null || level == null) {
            return null;
        }
        // The GUI item atlas uses this snapshot as part of the icon's cache key.
        return miniatures.computeIfAbsent(contents, key -> Optional.ofNullable(createMiniature(key, level)))
            .orElse(null);
    }

    private @Nullable Miniature createMiniature(JarContents contents, ClientLevel level) {
        var mob = JarCreaturePreview.create(contents, level);
        if (mob == null) {
            return null;
        }
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var position = player == null ? Vec3.ZERO : player.position();
        try {
            var state = JarCreaturePreview.extract(minecraft.getEntityRenderDispatcher(), mob, position, 195, 8, 1);
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
            double lift = size.innerFloor() + (JarCreaturePreview.floatsInJar(mob) ? 0.06 : 0);
            return new Miniature(state, JarCreaturePreview.scale(size, mob), lift);
        } catch (RuntimeException failure) {
            LOGGER.warn("Could not render the containment jar icon for {}", contents.type(), failure);
            return null;
        }
    }

    @Override
    public void getExtents(Consumer<Vector3fc> points) {
        points.accept(new Vector3f(0.22F, 0.05F, 0.22F));
        points.accept(new Vector3f(0.78F, 0.81F, 0.78F));
    }

    @Override
    public void submit(@Nullable Miniature miniature, PoseStack pose, SubmitNodeCollector collector, int light, int overlay,
                       boolean foil, int outline) {
        if (miniature == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5, miniature.lift, 0.5);
        pose.scale(miniature.scale, miniature.scale, miniature.scale);
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.getRenderer(miniature.state).submit(miniature.state, pose, collector, DISPLAY_CAMERA);
        pose.popPose();
    }

    record Miniature(EntityRenderState state, float scale, double lift) {}

    record Unbaked(boolean boss) implements SpecialModelRenderer.Unbaked<Miniature> {
        static final MapCodec<Unbaked> CODEC = Codec.BOOL.optionalFieldOf("boss", false)
            .xmap(Unbaked::new, Unbaked::boss);

        @Override
        public SpecialModelRenderer<Miniature> bake(SpecialModelRenderer.BakingContext context) {
            return new ContainmentJarItemRenderer(boss ? JarSize.BOSS : JarSize.REGULAR);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }
    }
}
