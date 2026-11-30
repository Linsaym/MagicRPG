package io.github.magicrpg;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class BossSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(Registries.SOUND_EVENT, MagicRpg.ID);

    public static final SoundEvent PALADIN_HEW = register("meadow_paladin.hew");
    public static final SoundEvent PILOT_SURF_BREAK = register("storm_pilot.surf_break");

    private BossSounds() {}

    private static SoundEvent register(String name) {
        SoundEvent sound = SoundEvent.createVariableRangeEvent(MagicRpg.id(name));
        SOUNDS.register(name, () -> sound);
        return sound;
    }

    static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
