package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The company's own sounds. The .ogg files are synthesized by tools/sounds.py. */
public final class ModSounds {
    private ModSounds() {}

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MiddleManagement.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_CLICK = sound("terminal_click");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERMINAL_BOOT = sound("terminal_boot");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELEVATOR_DING = sound("elevator_ding");
    public static final DeferredHolder<SoundEvent, SoundEvent> KEYCARD_ACCEPT = sound("keycard_accept");
    public static final DeferredHolder<SoundEvent, SoundEvent> KEYCARD_DENY = sound("keycard_deny");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRANSIT_WHOOSH = sound("transit_whoosh");
    public static final DeferredHolder<SoundEvent, SoundEvent> TASK_FILED = sound("task_filed");
    public static final DeferredHolder<SoundEvent, SoundEvent> PROMOTION_CHIME = sound("promotion_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENDING_DISPENSE = sound("vending_dispense");
    public static final DeferredHolder<SoundEvent, SoundEvent> SYNTHESIZER_RUN = sound("synthesizer_run");
    public static final DeferredHolder<SoundEvent, SoundEvent> OFFICE_HUM = sound("office_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_SHOT = sound("laser_shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHIELD_BUZZ = sound("shield_buzz");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, name)));
    }

    /** Every sound, for the resource check in the game tests. */
    public static java.util.Collection<DeferredHolder<SoundEvent, ? extends SoundEvent>> all() {
        return SOUNDS.getEntries();
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
