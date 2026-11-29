package io.github.magicrpg.network;

import io.github.magicrpg.MagicRpg;
import io.github.magicrpg.compat.reforged.LandingAmulet;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public enum LandingAmuletPayload implements CustomPacketPayload {
    INSTANCE;

    private static final Type<LandingAmuletPayload> TYPE = new Type<>(MagicRpg.id("landing_amulet"));

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, StreamCodec.unit(INSTANCE), (request, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                LandingAmulet.activate(player);
            }
        });
    }

    @Override
    public Type<LandingAmuletPayload> type() {
        return TYPE;
    }
}
