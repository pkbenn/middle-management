package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.gear.ArmorStationMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Container screens (the ones with item slots). */
public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MiddleManagement.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ArmorStationMenu>> ARMOR_STATION =
            MENUS.register("armor_station", () -> IMenuTypeExtension.create(ArmorStationMenu::client));

    private ModMenus() {}

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }
}
