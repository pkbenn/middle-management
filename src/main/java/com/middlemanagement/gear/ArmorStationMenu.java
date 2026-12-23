package com.middlemanagement.gear;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModMenus;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Armor Station's screen. Four station slots (suit piece, donor armor, module, fuel) over the player's inventory.
 * The buttons arrive as menu button clicks: infuse, install, remove module 1 or 2, switch credit billing.
 */
public class ArmorStationMenu extends AbstractContainerMenu {
    public static final int BUTTON_INFUSE = 0, BUTTON_INSTALL = 1, BUTTON_REMOVE_FIRST = 2, BUTTON_REMOVE_SECOND = 3, BUTTON_BILLING = 4;
    /** Slot positions inside the screen, shared with the screen class. */
    public static final int SLOT_X = 12, SUIT_Y = 20, DONOR_Y = 46, MODULE_Y = 72, FUEL_Y = 98;
    public static final int WIDTH = 300, HEIGHT = 234;
    public static final int INV_X = (WIDTH - 162) / 2, INV_Y = 158;

    @Nullable
    private final ArmorStationBlockEntity station;
    private final ItemStackHandler items;
    private final ContainerData data;
    private final ContainerLevelAccess access;

    /** Server side. */
    public ArmorStationMenu(int id, Inventory inv, ArmorStationBlockEntity station) {
        this(id, inv, station, station.items, new ContainerData() {
            @Override
            public int get(int index) {
                return index == 0 ? station.tank() / SuitPower.UNITS : 0;
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 1;
            }
        }, ContainerLevelAccess.create(station.getLevel(), station.getBlockPos()));
    }

    /** Client side: the block position rides along in the open packet. */
    public static ArmorStationMenu client(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        ArmorStationBlockEntity be = inv.player.level().getBlockEntity(pos) instanceof ArmorStationBlockEntity s ? s : null;
        return new ArmorStationMenu(id, inv, be, new ItemStackHandler(4), new SimpleContainerData(1), ContainerLevelAccess.NULL);
    }

    private ArmorStationMenu(int id, Inventory inv, @Nullable ArmorStationBlockEntity station, ItemStackHandler items,
                             ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.ARMOR_STATION.get(), id);
        this.station = station;
        this.items = items;
        this.data = data;
        this.access = access;
        addSlot(new FilteredSlot(items, ArmorStationBlockEntity.SUIT, SLOT_X, SUIT_Y));
        addSlot(new FilteredSlot(items, ArmorStationBlockEntity.DONOR, SLOT_X, DONOR_Y));
        addSlot(new FilteredSlot(items, ArmorStationBlockEntity.MODULE, SLOT_X, MODULE_Y));
        addSlot(new FilteredSlot(items, ArmorStationBlockEntity.FUEL, SLOT_X, FUEL_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, INV_X + col * 18, INV_Y + 58));
        }
        addDataSlots(data);
    }

    /** A station slot that only takes what the station accepts there (the client copy checks too). */
    private static final class FilteredSlot extends SlotItemHandler {
        private final int index;

        FilteredSlot(ItemStackHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
            this.index = index;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return switch (index) {
                case ArmorStationBlockEntity.SUIT -> stack.getItem() instanceof SynergyArmorItem;
                case ArmorStationBlockEntity.DONOR -> ArmorStationBlockEntity.isDonor(stack);
                case ArmorStationBlockEntity.MODULE -> stack.getItem() instanceof ModuleItem || stack.is(com.middlemanagement.registry.ModItems.SYNERGY_BATTERY.get());
                case ArmorStationBlockEntity.FUEL -> SuitPower.fuelUnits(stack) > 0;
                default -> false;
            };
        }
    }

    /** Tank level in whole charge (synced). */
    public int tankCharge() {
        return data.get(0);
    }

    public ItemStack suit() {
        return getSlot(ArmorStationBlockEntity.SUIT).getItem();
    }

    public ItemStack donor() {
        return getSlot(ArmorStationBlockEntity.DONOR).getItem();
    }

    public ItemStack moduleStack() {
        return getSlot(ArmorStationBlockEntity.MODULE).getItem();
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.ARMOR_STATION.get());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer sp) || station == null) return false;
        Component msg = switch (id) {
            case BUTTON_INFUSE -> infuse(sp);
            case BUTTON_INSTALL -> install(sp);
            case BUTTON_REMOVE_FIRST -> remove(sp, 0);
            case BUTTON_REMOVE_SECOND -> remove(sp, 1);
            case BUTTON_BILLING -> {
                CareerData d = CareerService.get(sp);
                SuitPower.setBilling(d, !SuitPower.billing(d));
                CareerService.sync(sp);
                yield Component.translatable(SuitPower.billing(d) ? "middlemanagement.station.billing_on" : "middlemanagement.station.billing_off")
                        .withStyle(ChatFormatting.AQUA);
            }
            default -> null;
        };
        if (msg != null) sp.displayClientMessage(msg, true);
        broadcastChanges();
        return msg != null;
    }

    /** Uses up the donor and gives the Synergy piece its protection, replacing any earlier infusion. */
    private Component infuse(ServerPlayer player) {
        ItemStack suit = items.getStackInSlot(ArmorStationBlockEntity.SUIT);
        ItemStack donor = items.getStackInSlot(ArmorStationBlockEntity.DONOR);
        if (!(suit.getItem() instanceof SynergyArmorItem suitItem)) return err("middlemanagement.station.need_suit");
        if (donor.isEmpty()) return err("middlemanagement.station.need_donor");
        EquipmentSlot slot = suitItem.getEquipmentSlot();
        if (player.getEquipmentSlotForItem(donor) != slot) {
            return err("middlemanagement.station.wrong_slot", Component.translatable("middlemanagement.synergy.slot." + slot.getName()));
        }
        Infusion infusion = Infusion.of(donor, slot);
        if (infusion.armor() <= 0 && infusion.toughness() <= 0) return err("middlemanagement.station.no_protection");
        int tier = infusion.tier(slot);
        if (tier > com.middlemanagement.research.ResearchService.infusionTier(com.middlemanagement.career.CareerService.get(player))) {
            return err("middlemanagement.station.tier" + tier);
        }
        infusion.applyTo(suit);
        items.setStackInSlot(ArmorStationBlockEntity.SUIT, suit);
        donor.shrink(1);
        items.setStackInSlot(ArmorStationBlockEntity.DONOR, donor.isEmpty() ? ItemStack.EMPTY : donor);
        player.level().playSound(null, station.getBlockPos(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.9F);
        return Component.translatable("middlemanagement.station.infused", infusion.donorName()).withStyle(ChatFormatting.GREEN);
    }

    private Component install(ServerPlayer player) {
        ItemStack suit = items.getStackInSlot(ArmorStationBlockEntity.SUIT);
        ItemStack moduleStack = items.getStackInSlot(ArmorStationBlockEntity.MODULE);
        if (!(suit.getItem() instanceof SynergyArmorItem suitItem)) return err("middlemanagement.station.need_suit");
        if (moduleStack.is(com.middlemanagement.registry.ModItems.SYNERGY_BATTERY.get())) {
            SuitPower.installBattery(suit);
            items.setStackInSlot(ArmorStationBlockEntity.SUIT, suit);
            moduleStack.shrink(1);
            items.setStackInSlot(ArmorStationBlockEntity.MODULE, moduleStack.isEmpty() ? ItemStack.EMPTY : moduleStack);
            player.level().playSound(null, station.getBlockPos(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.BLOCKS, 0.8F, 1.6F);
            return Component.translatable("middlemanagement.station.battery_installed").withStyle(ChatFormatting.GREEN);
        }
        if (!(moduleStack.getItem() instanceof ModuleItem moduleItem)) return err("middlemanagement.station.need_module");
        Module module = moduleItem.module();
        if (module.slot != suitItem.getEquipmentSlot()) {
            return err("middlemanagement.station.module_slot", Component.translatable("middlemanagement.synergy.slot." + module.slot.getName()));
        }
        List<Module> modules = new ArrayList<>(SynergyArmorItem.modules(suit));
        if (modules.contains(module)) return err("middlemanagement.synergy.already");
        if (modules.size() >= Module.PER_PIECE) return err("middlemanagement.station.full", Module.PER_PIECE);
        modules.add(module);
        SynergyArmorItem.setModules(suit, modules);
        items.setStackInSlot(ArmorStationBlockEntity.SUIT, suit);
        items.setStackInSlot(ArmorStationBlockEntity.MODULE, ItemStack.EMPTY);
        player.level().playSound(null, station.getBlockPos(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.BLOCKS, 0.8F, 1.3F);
        return Component.translatable("middlemanagement.synergy.installed", Component.translatable("item.middlemanagement.module_" + module.id()))
                .withStyle(ChatFormatting.GREEN);
    }

    /** Takes a module out: into the module slot if it's empty, otherwise into the player's inventory. */
    private Component remove(ServerPlayer player, int index) {
        ItemStack suit = items.getStackInSlot(ArmorStationBlockEntity.SUIT);
        if (!(suit.getItem() instanceof SynergyArmorItem)) return err("middlemanagement.station.need_suit");
        List<Module> modules = new ArrayList<>(SynergyArmorItem.modules(suit));
        if (index >= modules.size()) return null;
        Module out = modules.remove(index);
        SynergyArmorItem.setModules(suit, modules);
        items.setStackInSlot(ArmorStationBlockEntity.SUIT, suit);
        ItemStack chip = new ItemStack(GearItems.module(out));
        if (items.getStackInSlot(ArmorStationBlockEntity.MODULE).isEmpty()) {
            items.setStackInSlot(ArmorStationBlockEntity.MODULE, chip);
        } else {
            ItemMatch.give(player, chip, 1);
        }
        return Component.translatable("middlemanagement.station.removed", Component.translatable("item.middlemanagement.module_" + out.id()))
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component err(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.RED);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int stationSlots = 4;
        if (index < stationSlots) {
            if (!moveItemStackTo(stack, stationSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            int target;
            if (stack.getItem() instanceof SynergyArmorItem) target = ArmorStationBlockEntity.SUIT;
            else if (stack.getItem() instanceof ModuleItem || stack.is(com.middlemanagement.registry.ModItems.SYNERGY_BATTERY.get())) target = ArmorStationBlockEntity.MODULE;
            else if (SuitPower.fuelUnits(stack) > 0) target = ArmorStationBlockEntity.FUEL;
            else if (ArmorStationBlockEntity.isDonor(stack)) target = ArmorStationBlockEntity.DONOR;
            else return ItemStack.EMPTY;
            if (!moveItemStackTo(stack, target, target + 1, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }
}
