package com.middlemanagement;

import com.mojang.logging.LogUtils;
import com.middlemanagement.registry.ModAttachments;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModCreativeTabs;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModStructures;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

/**
 * Entry point. NeoForge finds this class through the @Mod annotation and calls the constructor when the game loads.
 * It only wires up registries and the config; each system registers its own event listeners with
 * {@code @EventBusSubscriber} in its own package.
 */
@Mod(MiddleManagement.MODID)
public class MiddleManagement {
    public static final String MODID = "middlemanagement";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MiddleManagement(IEventBus modEventBus, ModContainer modContainer) {
        com.middlemanagement.registry.ModSounds.register(modEventBus);
        com.middlemanagement.goop.GoopFluids.register(modEventBus);
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            com.middlemanagement.compat.mekanism.MekanismGoop.register(modEventBus);
            com.middlemanagement.compat.mekanism.MekanismRadiation.register(modEventBus);
        }
        if (com.middlemanagement.research.BottomDrawer.modular()) {
            modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                    event.enqueueWork(com.middlemanagement.compat.backpacks.BackpackCabinet::register));
        }
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        com.middlemanagement.registry.ModEffects.register(modEventBus);
        modEventBus.addListener(com.middlemanagement.gear.DeflectorBelt::registerCapabilities);
        com.middlemanagement.registry.ModDataComponents.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        com.middlemanagement.registry.ModMenus.register(modEventBus);
        ModEntities.register(modEventBus);
        ModAttachments.register(modEventBus);
        ModStructures.register(modEventBus);
        com.middlemanagement.places.Places.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        com.middlemanagement.town.MarketProfessions.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SERVER, OfficeConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        com.middlemanagement.gear.Wearables.hookCurioDeathRules();
        // The handbook is defined in code (for its unlocking entries), on the client, before resources first load.
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT
                && com.middlemanagement.compat.GuideMeCompat.available()) {
            com.middlemanagement.compat.guideme.HandbookGuide.register();
        }
        LOGGER.info("Middle Management is open for business.");
    }
}
