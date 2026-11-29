package io.github.magicrpg.client;

import com.mojang.logging.LogUtils;
import io.github.magicrpg.jar.JarContents;
import io.github.magicrpg.jar.JarSize;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

final class JarCreaturePreview {
    private static final Logger LOGGER = LogUtils.getLogger();

    private JarCreaturePreview() {}

    static @Nullable LivingEntity create(JarContents contents, Level level) {
        var input = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), contents.appearance());
        try {
            var entity = EntityType.create(contents.type(), input, level, EntitySpawnReason.LOAD).orElse(null);
            if (entity instanceof LivingEntity mob) {
                // Give the render-only entity the same ID as a spawner display.
                BaseSpawner.SET_DISPLAY_ENTITY_ID.process(mob);
                return mob;
            }
        } catch (RuntimeException failure) {
            LOGGER.warn("Could not load the appearance of {} in a containment jar", contents.type(), failure);
        }
        return null;
    }

    static EntityRenderState extract(EntityRenderDispatcher dispatcher, LivingEntity mob, Vec3 position, float facing,
                                     int age, float partialTick) {
        mob.snapTo(position, facing, 0);
        mob.setYHeadRot(facing);
        mob.setYBodyRot(facing);
        mob.tickCount = age;
        mob.setOnGround(!floatsInJar(mob));
        var state = dispatcher.extractEntity(mob, partialTick);
        JarVisuals.cleanPreview(state);
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = facing;
        }
        return state;
    }

    static float scale(JarSize size, LivingEntity mob) {
        return size.fit(mob) * (floatsInJar(mob) ? 0.86F : 1);
    }

    static boolean floatsInJar(LivingEntity mob) {
        return mob.isNoGravity() || mob instanceof WitherBoss;
    }
}
