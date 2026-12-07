package com.middlemanagement.gear;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModDataComponents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/** Every new Company Alloy Rifle (smithed, bought or from the creative tab) comes with a full cell. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class RifleDefaults {
    private RifleDefaults() {
    }

    @SubscribeEvent
    static void onDefaults(ModifyDefaultComponentsEvent event) {
        event.modify(GearItems.ALLOY_RIFLE.get(), b -> b.set(ModDataComponents.RIFLE_CELL.get(), AlloyRifleItem.CELL_SIZE));
    }
}
