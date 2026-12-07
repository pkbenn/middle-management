package com.middlemanagement.compat.mekanism;

import com.middlemanagement.MiddleManagement;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Company Goop as one of Mekanism's infusion types (the Metallurgic Infuser's second input), so iron and Goop make
 * Company Alloy there. The item-to-Goop conversions and the alloy recipe are data files under
 * data/middlemanagement/recipe/compat/mekanism, which only load with Mekanism. Only called when Mekanism is loaded,
 * so its classes are never touched otherwise.
 */
public final class MekanismGoop {
    public static final int TINT = 0xF2EBDD;

    private MekanismGoop() {}

    public static void register(IEventBus modBus) {
        DeferredRegister<Chemical> chemicals = DeferredRegister.create(MekanismAPI.CHEMICAL_REGISTRY_NAME, MiddleManagement.MODID);
        chemicals.register("goop", () -> new Chemical(ChemicalBuilder.infuseType().tint(TINT)));
        chemicals.register(modBus);
    }
}
