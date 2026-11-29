package io.github.magicrpg.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.magicrpg.MagicRpg;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;

final class BossJarAura {
    private static final Tile SMOKE = new Tile(0, 0, 32, 32);
    private static final Tile ASH = new Tile(32, 0, 48, 16);
    private static final Tile SPARK = new Tile(48, 0, 64, 16);
    private static final Tile RING = new Tile(32, 16, 64, 32);

    private BossJarAura() {}

    static void submit(double time, BlockPos pos, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var delta = camera.pos.subtract(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        float yaw = (float) Math.atan2(delta.z, delta.x);
        float nx = (float) Math.cos(yaw);
        float nz = (float) Math.sin(yaw);
        var sprites = new ArrayList<Sprite>(17);
        for (int i = 0; i < 9; i++) {
            double angle = time * 0.065 + i * Math.TAU / 9;
            double height = 0.46 + Math.sin(angle * 2 - time * 0.04) * 0.155;
            float radius = 0.235F + (float) Math.sin(angle * 3 + 0.4) * 0.035F;
            float x = radius * (float) Math.cos(angle);
            float z = radius * (float) Math.sin(angle);
            int opacity = x * nx + z * nz > 0 ? 114 : 193;
            sprites.add(new Sprite(x, (float) height, z, 0.103F + (i % 3) * 0.014F, opacity, SMOKE));
        }
        for (int i = 0; i < 8; i++) {
            double angle = time * (0.046 + i % 3 * 0.008) + i * Math.TAU / 8;
            float y = (float) (0.43 + Math.sin(angle * 1.8 + i) * 0.20);
            float radius = 0.28F + (i % 2) * 0.025F;
            boolean spark = i % 3 == 0;
            int opacity = spark ? 110 + (int) (100 * (0.5 + Math.sin(time * 0.18 + i) * 0.5)) : 222;
            sprites.add(new Sprite(radius * (float) Math.cos(angle), y, radius * (float) Math.sin(angle),
                spark ? 0.033F : 0.021F, opacity, spark ? SPARK : ASH));
        }
        sprites.sort(Comparator.comparingDouble(sprite -> sprite.x * nx + sprite.z * nz));
        int ringOpacity = 120 + (int) (33 * Math.sin(time * 0.095));
        var renderType = RenderTypes.entityTranslucentEmissive(MagicRpg.id("textures/effect/boss_jar_aura.png"));
        collector.submitCustomGeometry(pose, renderType, (transform, vertices) -> {
            floorRing(vertices, transform, ringOpacity);
            for (var sprite : sprites) {
                billboard(vertices, transform, sprite, nx, nz);
            }
        });
    }

    private static void floorRing(VertexConsumer out, PoseStack.Pose pose, int opacity) {
        float near = 0.14F;
        float far = 0.86F;
        float y = 0.145F;
        vertex(out, pose, near, y, far, RING.u0(), RING.v1(), opacity, 0, 1, 0);
        vertex(out, pose, far, y, far, RING.u1(), RING.v1(), opacity, 0, 1, 0);
        vertex(out, pose, far, y, near, RING.u1(), RING.v0(), opacity, 0, 1, 0);
        vertex(out, pose, near, y, near, RING.u0(), RING.v0(), opacity, 0, 1, 0);
    }

    private static void billboard(VertexConsumer out, PoseStack.Pose pose, Sprite sprite, float nx, float nz) {
        float x = sprite.x + 0.5F;
        float z = sprite.z + 0.5F;
        float rightX = nz * sprite.radius;
        float rightZ = -nx * sprite.radius;
        float low = sprite.y - sprite.radius;
        float high = sprite.y + sprite.radius;
        var tile = sprite.tile;
        vertex(out, pose, x - rightX, low, z - rightZ, tile.u0(), tile.v1(), sprite.opacity, nx, 0, nz);
        vertex(out, pose, x + rightX, low, z + rightZ, tile.u1(), tile.v1(), sprite.opacity, nx, 0, nz);
        vertex(out, pose, x + rightX, high, z + rightZ, tile.u1(), tile.v0(), sprite.opacity, nx, 0, nz);
        vertex(out, pose, x - rightX, high, z - rightZ, tile.u0(), tile.v0(), sprite.opacity, nx, 0, nz);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int opacity, float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(255, 255, 255, opacity).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    private record Sprite(float x, float y, float z, float radius, int opacity, Tile tile) {}

    private record Tile(int left, int top, int right, int bottom) {
        float u0() { return (left + 0.5F) / 64; }
        float u1() { return (right - 0.5F) / 64; }
        float v0() { return (top + 0.5F) / 32; }
        float v1() { return (bottom - 0.5F) / 32; }
    }
}
