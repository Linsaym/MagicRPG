package io.github.magicrpg.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class CelestialDial extends Item {
    private static final int DAY_LENGTH = 24_000;
    private static final int SUNSET = 12_000;

    public CelestialDial(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS_SERVER;
        }

        var dimension = serverLevel.dimensionType();
        var clock = dimension.defaultClock().orElse(null);
        if (dimension.hasFixedTime() || clock == null) {
            return fixedSky(player);
        }

        var clocks = serverLevel.clockManager();
        int timeOfDay = Math.floorMod(clocks.getInstance(clock).totalTicks(), DAY_LENGTH);
        var next = timeOfDay < SUNSET ? ClockTimeMarkers.NIGHT : ClockTimeMarkers.DAY;
        if (clocks.moveToTimeMarker(clock, next) != ServerClockManager.MoveResult.MOVED) {
            return fixedSky(player);
        }

        serverLevel.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS, 0.7F, 0.8F);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult fixedSky(Player player) {
        player.sendOverlayMessage(Component.translatable("item.magicrpg.celestial_dial.fixed_sky"));
        return InteractionResult.FAIL;
    }
}
