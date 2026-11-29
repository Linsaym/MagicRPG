package io.github.magicrpg.jar;

import io.github.magicrpg.MagicRpg;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record JarAnimationPayload(boolean capture, boolean boss, int entityId, UUID entityUuid, Vec3 jar)
    implements CustomPacketPayload {
    public static final Type<JarAnimationPayload> TYPE = new Type<>(MagicRpg.id("jar_animation"));
    private static final StreamCodec<RegistryFriendlyByteBuf, JarAnimationPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, JarAnimationPayload::capture,
        ByteBufCodecs.BOOL, JarAnimationPayload::boss,
        ByteBufCodecs.VAR_INT, JarAnimationPayload::entityId,
        UUIDUtil.STREAM_CODEC, JarAnimationPayload::entityUuid,
        Vec3.STREAM_CODEC, JarAnimationPayload::jar,
        JarAnimationPayload::new
    );

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC);
    }

    @Override
    public Type<JarAnimationPayload> type() {
        return TYPE;
    }
}
