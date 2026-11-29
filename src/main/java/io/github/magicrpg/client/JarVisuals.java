package io.github.magicrpg.client;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.jar.JarAnimationPayload;
import io.github.magicrpg.jar.JarSize;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = MagicRpg.ID, value = Dist.CLIENT)
public final class JarVisuals {
    private static final ContextKey<Float> MODEL_SCALE = new ContextKey<>(MagicRpg.id("jar_animation_scale"));
    private static final DustParticleOptions VIOLET = new DustParticleOptions(0x9C59DB, 1.2F);
    private static final Map<UUID, Capture> captures = new HashMap<>();
    private static final Map<UUID, Release> releases = new HashMap<>();
    private static @Nullable ClientLevel activeLevel;

    private JarVisuals() {}

    @SubscribeEvent
    public static void registerPayload(RegisterClientPayloadHandlersEvent event) {
        event.register(JarAnimationPayload.TYPE, (payload, context) -> receive(payload));
    }

    @SubscribeEvent
    public static void registerGrowth(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(
            new TypeToken<EntityRenderer<Entity, EntityRenderState>>() {}, JarVisuals::animateRelease);
    }

    private static void receive(JarAnimationPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        syncLevel(level);
        if (payload.capture()) {
            if (level.getEntity(payload.entityId()) instanceof LivingEntity mob && mob.getUUID().equals(payload.entityUuid())) {
                captures.putIfAbsent(payload.entityUuid(),
                    new Capture(mob, mob.position(), payload.jar(), level.getGameTime(), payload.boss() ? 24 : 16,
                        payload.boss()));
            }
        } else {
            var size = payload.boss() ? JarSize.BOSS : JarSize.REGULAR;
            releases.put(payload.entityUuid(), new Release(payload.jar(), level.getGameTime(), payload.boss() ? 30 : 22,
                size));
            int count = payload.boss() ? 24 : 16;
            double speed = payload.boss() ? 0.16 : 0.095;
            for (int i = 0; i < count; i++) {
                double angle = i * Math.TAU / count;
                var particle = payload.boss() ? (i % 3 == 0 ? ParticleTypes.SMOKE : VIOLET) : ParticleTypes.END_ROD;
                level.addParticle(particle, payload.jar().x, payload.jar().y + 0.23, payload.jar().z,
                    Math.cos(angle) * speed, 0.045 + (i % 3) * 0.025, Math.sin(angle) * speed);
            }
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        syncLevel(level);
        if (level == null) {
            return;
        }
        long time = level.getGameTime();
        captures.values().removeIf(effect -> time - effect.start >= effect.duration);
        releases.values().removeIf(effect -> time - effect.start >= effect.duration);
        for (var effect : captures.values()) {
            float progress = progress(time, effect.start, 0, effect.duration);
            var center = capturePosition(effect, progress).add(0, effect.mob.getBbHeight() * 0.45 * (1 - progress), 0);
            int count = effect.boss ? 6 : 3;
            for (int i = 0; i < count; i++) {
                double angle = progress * Math.PI * 5 + i * Math.TAU / count;
                double radius = (1 - progress) * Math.min(effect.boss ? 2 : 0.85, effect.mob.getBbWidth() * 0.65) + 0.07;
                var particle = effect.boss ? (i % 3 == 0 ? ParticleTypes.SMOKE : VIOLET) : ParticleTypes.END_ROD;
                level.addParticle(particle,
                    center.x + Math.cos(angle) * radius, center.y + (i - 1) * radius * 0.3,
                    center.z + Math.sin(angle) * radius, 0, 0.012, 0);
            }
        }
    }

    @SubscribeEvent
    public static void extractCapture(ExtractLevelRenderStateEvent event) {
        if (event.getLevel() != activeLevel || captures.isEmpty()) {
            return;
        }
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        var frame = event.getRenderState();
        for (var effect : captures.values()) {
            float progress = progress(event.getLevel().getGameTime(), effect.start, frame.worldPartialTicks, effect.duration);
            if (progress >= 1 || !effect.mob.isRemoved()) {
                continue;
            }
            var pos = capturePosition(effect, progress);
            if (pos.distanceToSqr(event.getCamera().position()) > 64 * 64
                || !event.getFrustum().isVisible(AABB.ofSize(pos, 3, 4, 3))) {
                continue;
            }
            var state = dispatcher.extractEntity(effect.mob, frame.worldPartialTicks);
            cleanPreview(state);
            state.x = pos.x;
            state.y = pos.y;
            state.z = pos.z;
            state.ageInTicks += progress * effect.duration;
            scale(state, Mth.lerp(smooth(progress), 1.0F, 0.04F));
            if (state instanceof LivingEntityRenderState body) {
                body.bodyRot += smooth(progress) * 128;
                body.walkAnimationPos += progress * 4;
                body.walkAnimationSpeed = Math.max(0.22F, body.walkAnimationSpeed);
            }
            frame.entityRenderStates.add(state);
        }
    }

    private static void animateRelease(Entity entity, EntityRenderState state) {
        if (releases.isEmpty() || !(entity instanceof LivingEntity mob) || mob.level() != activeLevel) {
            return;
        }
        var release = releases.get(mob.getUUID());
        if (release == null) {
            return;
        }
        float progress = progress(mob.level().getGameTime(), release.start, state.partialTick, release.duration);
        if (progress >= 1.0F) {
            return;
        }
        var pos = release.jar.lerp(new Vec3(state.x, state.y, state.z), smooth(Math.min(1, progress * 1.65F)));
        state.x = pos.x;
        state.y = pos.y + Math.sin(Math.PI * progress) * 0.30;
        state.z = pos.z;
        scale(state, Mth.lerp(smooth(progress), JarCreaturePreview.scale(release.size, mob), 1));
        if (state instanceof LivingEntityRenderState body) {
            body.bodyRot -= (1 - smooth(progress)) * 40;
        }
        state.shadowRadius *= progress;
        state.nameTag = null;
        state.scoreText = null;
    }

    static void cleanPreview(EntityRenderState state) {
        state.nameTag = null;
        state.scoreText = null;
        state.displayFireAnimation = false;
        state.outlineColor = EntityRenderState.NO_OUTLINE;
        state.passengerOffset = null;
        state.leashStates = null;
        state.shadowRadius = 0;
        state.shadowPieces.clear();
    }

    private static void scale(EntityRenderState state, float factor) {
        if (state instanceof LivingEntityRenderState body) {
            body.scale *= factor;
        } else {
            state.setRenderData(MODEL_SCALE, factor);
        }
    }

    public static void applyAnimationScale(EntityRenderState state, PoseStack pose) {
        var factor = state.getRenderData(MODEL_SCALE);
        if (factor != null) {
            pose.scale(factor, factor, factor);
        }
    }

    private static Vec3 capturePosition(Capture effect, float progress) {
        return effect.origin.lerp(effect.jar, smooth(progress))
            .add(0, Math.sin(Math.PI * progress) * 0.55, 0);
    }

    private static float progress(long time, long start, float partialTick, int duration) {
        return Mth.clamp((time - start + partialTick) / duration, 0, 1);
    }

    private static float smooth(float progress) {
        return progress * progress * (3 - 2 * progress);
    }

    private static void syncLevel(@Nullable ClientLevel level) {
        if (level != activeLevel) {
            captures.clear();
            releases.clear();
            activeLevel = level;
        }
    }

    private record Capture(LivingEntity mob, Vec3 origin, Vec3 jar, long start, int duration, boolean boss) {}

    private record Release(Vec3 jar, long start, int duration, JarSize size) {}
}
