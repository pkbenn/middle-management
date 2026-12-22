package com.middlemanagement.machine;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlockEntities;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Lets hoppers, pipes and power cables from any mod connect to the machines. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class MachineCapabilities {
    private MachineCapabilities() {}

    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.RECLAMATION.get(), (be, side) -> be.automation);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.SYNTHESIZER.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SYNTHESIZER.get(), (be, side) -> be.input);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.SYNTHESIZER.get(), (be, side) -> be.liquid);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SIGNAL_JAMMER.get(), (be, side) -> be.input);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.SIGNAL_JAMMER.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.GOOP_ENRICHER.get(), (be, side) -> be.automation);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.GOOP_ENRICHER.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.GUARD_POST.get(), (be, side) -> be.input);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.GOOP_CANISTER.get(), (be, side) -> be.input);
        // Liquid Goop: canisters take and give it, the enricher gives Liquid Enriched Goop.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.GOOP_CANISTER.get(), (be, side) -> be.liquid);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.GOOP_ENRICHER.get(), (be, side) -> be.liquid);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.DROP_BOX.get(), (be, side) -> be.input);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.ARMOR_STATION.get(), (be, side) -> be.automation);
        // Round 16: every block that holds or makes power connects on all six sides. Pipes can pour Liquid Goop or
        // Liquid Enriched Goop into the Armor Station's tank; the Goop Portal pushes FE out and lets anything pull it.
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.ARMOR_STATION.get(), (be, side) -> be.liquid);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.GOOP_PORTAL.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, com.middlemanagement.security.Security.PROJECTOR_BE.get(), (be, side) -> be.energy);
    }
}
