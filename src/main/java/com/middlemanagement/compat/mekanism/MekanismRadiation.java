package com.middlemanagement.compat.mekanism;

import com.middlemanagement.gear.Badge;
import com.middlemanagement.gear.GearItems;
import mekanism.api.radiation.capability.IRadiationEntity;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * The Dosimeter Badge against Mekanism radiation, two ways: it counts as full radiation shielding wherever Mekanism looks
 * (armor and curio slots), and while worn it clears any dose already taken, so it works from the inventory fallback too.
 * Only called when Mekanism is loaded, so its classes are never touched otherwise.
 */
public final class MekanismRadiation {
    private MekanismRadiation() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerItem(Capabilities.RADIATION_SHIELDING,
                (stack, ctx) -> () -> 1.0, GearItems.badge(Badge.DOSIMETER_BADGE)));
    }

    /** Drops the entity's radiation dose to nothing. */
    public static void clear(LivingEntity entity) {
        IRadiationEntity rad = entity.getCapability(Capabilities.RADIATION_ENTITY);
        if (rad != null && rad.getRadiation() > mekanism.api.radiation.IRadiationManager.INSTANCE.baselineRadiation()) rad.set(0);
    }

    /** For the game test: the entity's current dose, or -1 without the capability. */
    public static double dose(LivingEntity entity) {
        IRadiationEntity rad = entity.getCapability(Capabilities.RADIATION_ENTITY);
        return rad == null ? -1 : rad.getRadiation();
    }

    /** For the game test: the radiation shielding Mekanism sees on the stack (1 = complete), or 0. */
    public static double shielding(net.minecraft.world.item.ItemStack stack) {
        var cap = stack.getCapability(Capabilities.RADIATION_SHIELDING);
        return cap == null ? 0 : cap.getRadiationShielding();
    }

    /** For the game test: gives the entity a dose. */
    public static void irradiate(LivingEntity entity, double sieverts) {
        IRadiationEntity rad = entity.getCapability(Capabilities.RADIATION_ENTITY);
        if (rad != null) rad.set(sieverts);
    }
}
