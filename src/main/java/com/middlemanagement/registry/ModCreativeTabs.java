package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The "Middle Management" tab in the creative inventory. New items get added to displayItems below. */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MiddleManagement.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("middle_management",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.middlemanagement"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> ModItems.COMPANY_GOOP.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.COMPANY_GOOP.get());
                        output.accept(ModItems.GOOP_BLOB.get());
                        output.accept(ModItems.GOOP_BLOCK.get());
                        output.accept(ModItems.GOOP_GRASS.get());
                        output.accept(ModItems.COMPANY_PAGER.get());
                        output.accept(ModItems.EMPLOYEE_HANDBOOK.get());
                        output.accept(ModItems.HIRING_TERMINAL.get());
                        output.accept(ModItems.DESK_COMPUTER.get());
                        output.accept(ModItems.GOOP_DISPENSER.get());
                        output.accept(ModItems.FILING_CABINET.get());
                        output.accept(ModItems.KEYCARD_READER.get());
                        output.accept(ModItems.ELEVATOR.get());
                        output.accept(ModItems.TRANSIT_PAD.get());
                        output.accept(ModItems.DESK_PAD.get());
                        output.accept(ModItems.GOOP_CANISTER.get());
                        output.accept(ModItems.ARMOR_STATION.get());
                        output.accept(ModItems.PRIVACY_MODULE.get());
                        output.accept(ModItems.TEMPORAL_REASSEMBLER.get());
                        output.accept(ModItems.INBOX_CHUTE.get());
                        output.accept(ModItems.RECLAMATION_UNIT.get());
                        output.accept(ModItems.SYNTHESIZER.get());
                        output.accept(ModItems.SPEEDER.get());
                        output.accept(ModItems.CARRIER.get());
                        output.accept(ModItems.FREIGHTER.get());
                        output.accept(ModItems.COMPANY_SCANNER.get());
                        output.accept(ModItems.POCKET_SCANNER.get());
                        output.accept(ModItems.POCKET_COMPUTER.get());
                        output.accept(ModItems.SIGNAL_JAMMER.get());
                        output.accept(ModItems.DETECTOR_MODULE.get());
                        output.accept(ModItems.COMPANY_CAMERA.get());
                        output.accept(ModItems.COMPANY_BOOKSHELF.get());
                        output.accept(ModItems.GOOP_ENRICHER.get());
                        output.accept(ModItems.ENRICHED_GOOP.get());
                        output.accept(ModItems.COMPANY_ALLOY.get());
                        output.accept(ModItems.SYNERGY_BATTERY.get());
                        output.accept(ModItems.ENRICHED_GOOP_BLOCK.get());
                        output.accept(ModItems.GOOP_BUCKET.get());
                        output.accept(ModItems.ENRICHED_GOOP_BUCKET.get());
                        output.accept(ModItems.PARTNERSHIP_CHARTER.get());
                        output.accept(ModItems.KEY_TO_THE_VILLAGE.get());
                        output.accept(ModItems.TERRITORY_TERMINAL.get());
                        output.accept(ModItems.ACCESS_TERMINAL.get());
                        output.accept(ModItems.GUARD_POST.get());
                        output.accept(ModItems.GUARD_CONTRACT.get());
                        output.accept(ModItems.BRANCH_CHARTER.get());
                        output.accept(ModItems.FIELD_DRONE.get());
                        output.accept(ModItems.EOTM_PLAQUE.get());
                        output.accept(ModItems.VENDING_MACHINE.get());
                        output.accept(ModItems.MAINTENANCE_DESK.get());
                        output.accept(ModItems.DROP_BOX.get());
                        output.accept(ModItems.TENURE_GOOP.get());
                        output.accept(ModItems.COFFEE.get());
                        output.accept(ModItems.ENERGY_BAR.get());
                        output.accept(ModItems.GOOP_GUMMIES.get());
                        output.accept(ModItems.MYSTERY_MEAT.get());
                        output.accept(ModItems.DECAF.get());
                        output.accept(ModItems.GOOP_SUSHI.get());
                        output.accept(ModItems.GOOP_SMOOTHIE.get());
                        output.accept(ModItems.GOOP_PIE.get());
                        for (var b : com.middlemanagement.gear.GearItems.BADGES.values()) output.accept(b.get());
                        for (var line : new com.middlemanagement.gear.CompanyArmor.Line[] {com.middlemanagement.gear.CompanyArmor.Line.SECURITY,
                                com.middlemanagement.gear.CompanyArmor.Line.RIOT, com.middlemanagement.gear.CompanyArmor.Line.ASSET,
                                com.middlemanagement.gear.CompanyArmor.Line.SYNERGY}) {
                            for (var slot : com.middlemanagement.gear.CompanyArmor.ARMOR_SLOTS) {
                                output.accept(com.middlemanagement.gear.CompanyArmor.piece(line, slot));
                            }
                        }
                        for (var m : com.middlemanagement.gear.GearItems.MODULES.values()) output.accept(m.get());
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
