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
                    // Round 22: drawn as a company terminal (tools/textures.py creative_tab), title in company navy.
                    .backgroundTexture(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/gui/creative_tab.png"))
                    .withLabelColor(0x24456E)
                    .displayItems((parameters, output) -> {
                        // Every item in the mod, so nothing new ever goes missing, grouped by what it is (see group()).
                        java.util.List<net.minecraft.world.item.Item> items = new java.util.ArrayList<>();
                        for (var entry : ModItems.ITEMS.getEntries()) items.add(entry.get());
                        items.sort(java.util.Comparator.comparingInt(ModCreativeTabs::group));
                        for (net.minecraft.world.item.Item item : items) output.accept(item);
                        // Round 19: the company posters, as paintings that hang that poster.
                        for (String poster : com.middlemanagement.outreach.PosterService.POSTERS) {
                            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                            tag.putString("id", "minecraft:painting");
                            tag.putString("variant", MiddleManagement.MODID + ":" + poster);
                            net.minecraft.world.item.ItemStack painting = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAINTING);
                            painting.set(net.minecraft.core.component.DataComponents.ENTITY_DATA, net.minecraft.world.item.component.CustomData.of(tag));
                            output.accept(painting);
                        }
                        // Executive Override keycards: set your career level for testing (creative or op only).
                        for (int level = 2; level <= com.middlemanagement.career.CareerLevels.MAX_LEVEL; level++) {
                            output.accept(com.middlemanagement.keycard.KeycardService.overrideCard(level));
                        }
                    })
                    .build());

    private ModCreativeTabs() {}

    /** Tab order: goop first, then food, desk things, gear, vehicles, machines, goop blocks, spawn eggs. Stable within a group. */
    static int group(net.minecraft.world.item.Item item) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
        if (item == ModItems.COMPANY_GOOP.get()) return 0;
        if (item instanceof net.minecraft.world.item.SpawnEggItem) return 8;
        if (item instanceof net.minecraft.world.item.BlockItem) {
            return id.contains("goop") || id.equals("company_alloy_block") ? 7 : 6;
        }
        if (item instanceof net.minecraft.world.item.TieredItem || id.equals("energy_siphon")) return 4;
        if (id.contains("goop") || item.getDefaultInstance().has(net.minecraft.core.component.DataComponents.FOOD)) return 1;
        if (id.equals("speeder") || id.equals("carrier") || id.equals("freighter") || id.equals("field_drone")) return 5;
        if (item instanceof net.minecraft.world.item.ArmorItem || item instanceof net.minecraft.world.item.ShieldItem
                || id.startsWith("module_") || id.contains("rifle") || id.contains("alloy") || id.contains("battery")) return 4;
        return 3;
    }

    public static void register(IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}
