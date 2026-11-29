package io.github.magicrpg;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class BossSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(Registries.SOUND_EVENT, MagicRpg.ID);

    public static final SoundEvent ARCHER_AMBIENT = register("amber_archer.ambient");
    public static final SoundEvent ARCHER_HURT = register("amber_archer.hurt");
    public static final SoundEvent ARCHER_DEATH = register("amber_archer.death");
    public static final SoundEvent ARCHER_BIND = register("amber_archer.bind");
    public static final SoundEvent ARCHER_BOUND_SHOT = register("amber_archer.bound_shot");
    public static final SoundEvent ARCHER_BIND_BREAK = register("amber_archer.bind_break");
    public static final SoundEvent ARCHER_FAN_DRAW = register("amber_archer.fan_draw");
    public static final SoundEvent ARCHER_FAN_SHOT = register("amber_archer.fan_shot");
    public static final SoundEvent ARCHER_RAIN_CHARGE = register("amber_archer.rain_charge");
    public static final SoundEvent ARCHER_RAIN_LAUNCH = register("amber_archer.rain_launch");
    public static final SoundEvent ARCHER_RAIN_FALL = register("amber_archer.rain_fall");

    public static final SoundEvent PALADIN_AMBIENT = register("meadow_paladin.ambient");
    public static final SoundEvent PALADIN_HURT = register("meadow_paladin.hurt");
    public static final SoundEvent PALADIN_DEATH = register("meadow_paladin.death");
    public static final SoundEvent PALADIN_STEP = register("meadow_paladin.step");
    public static final SoundEvent PALADIN_ARMOR = register("meadow_paladin.armor");
    public static final SoundEvent PALADIN_SWEEP = register("meadow_paladin.sweep");
    public static final SoundEvent PALADIN_HEW = register("meadow_paladin.hew");
    public static final SoundEvent PALADIN_RESONANCE_CALL = register("meadow_paladin.resonance_call");
    public static final SoundEvent PALADIN_RESONANCE_CHARGE = register("meadow_paladin.resonance_charge");
    public static final SoundEvent PALADIN_RESONANCE_PULSE = register("meadow_paladin.resonance_pulse");
    public static final SoundEvent PALADIN_RESONANCE_FADE = register("meadow_paladin.resonance_fade");

    public static final SoundEvent PILOT_AMBIENT = register("storm_pilot.ambient");
    public static final SoundEvent PILOT_HURT = register("storm_pilot.hurt");
    public static final SoundEvent PILOT_DEATH = register("storm_pilot.death");
    public static final SoundEvent PILOT_LIGHTNING_CHARGE = register("storm_pilot.lightning_charge");
    public static final SoundEvent PILOT_LIGHTNING_STRIKE = register("storm_pilot.lightning_strike");
    public static final SoundEvent PILOT_SURF_RISE = register("storm_pilot.surf_rise");
    public static final SoundEvent PILOT_SURF_BREAK = register("storm_pilot.surf_break");
    public static final SoundEvent PILOT_EYE_CHARGE = register("storm_pilot.eye_charge");
    public static final SoundEvent PILOT_EYE_BURST = register("storm_pilot.eye_burst");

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
