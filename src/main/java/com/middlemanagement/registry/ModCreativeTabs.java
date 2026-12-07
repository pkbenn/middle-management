package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The "Middle Management" tab in the creative inventory, with Company Goop as its icon. It lists every item in the mod. */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MiddleManagement.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("middle_management",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.middlemanagement"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> ModItems.COMPANY_GOOP.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        // Every item in the mod, in the order it was added, so nothing new ever goes missing.
                        output.accept(ModItems.COMPANY_GOOP.get());
                        for (var entry : ModItems.ITEMS.getEntries()) {
                            if (entry.get() != ModItems.COMPANY_GOOP.get()) output.accept(entry.get());
                        }
                        // Executive Override keycards: set your career level for testing (creative or op only).
                        for (int level = 2; level <= com.middlemanagement.career.CareerLevels.MAX_LEVEL; level++) {
                            output.accept(com.middlemanagement.keycard.KeycardService.overrideCard(level));
                        }
                    })
                    .build());

    private ModCreativeTabs() {}

    public static void register(IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}
