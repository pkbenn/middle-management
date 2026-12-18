package com.middlemanagement.gear;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModDataComponents;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What it costs to run Synergy modules.
 *
 * Every installed module draws 1 charge a minute while the piece is worn (Executive Flight draws 4 a minute, and only
 * while you're actually flying). Armor protection never needs charge; only the modules do. Each piece carries its own
 * charge, filled at an Armor Station. Station fuel, cheapest to dearest per charge:
 * <ul>
 *   <li>Enriched Goop: 40 charge (10 per Goop that went into it)</li>
 *   <li>Company Goop: 5 charge (a Goop Block 45)</li>
 *   <li>Bio fuel: half a charge (crushing a Goop gives 6, so 3 charge: worse than burning the Goop)</li>
 *   <li>Credits, billed automatically when a piece runs dry: 1/40 of a Level 4 task's pay per charge (300 CR)</li>
 * </ul>
 * Credits are the convenience option for the field; Enriched Goop at home is the cheap one. With billing switched off
 * (at any Armor Station) a dry piece's modules simply stop until it's refuelled.
 */
public final class SuitPower {
    /** Charge is stored in sixtieths: one unit runs one module for one second. */
    public static final int UNITS = 60;
    public static final int PIECE_CAPACITY_CHARGE = 240;
    public static final int PIECE_CAPACITY = PIECE_CAPACITY_CHARGE * UNITS;
    public static final int MODULE_DRAW = 1;
    public static final int FLIGHT_DRAW = 4;
    public static final int ENRICHED_CHARGE = 40, GOOP_CHARGE = 5, GOOP_BLOCK_CHARGE = 45;
    /** Bio fuel: half a charge, in units. */
    public static final int BIO_UNITS = UNITS / 2;
    /** How often the suit is billed, in ticks. Each bill covers that many seconds of draw. */
    public static final int BILL_TICKS = 100;
    public static final String BILLING_KEY = "suitBilling";

    private static final Map<UUID, Boolean> LAST_ON_CREDITS = new HashMap<>();
    private static final Map<UUID, EnumSet<EquipmentSlot>> LAST_OFFLINE = new HashMap<>();

    private SuitPower() {}

    /** Charge units one fuel item adds to an Armor Station's tank, or 0 if it isn't fuel. */
    public static int fuelUnits(ItemStack stack) {
        if (stack.is(ModItems.ENRICHED_GOOP.get())) return ENRICHED_CHARGE * UNITS;
        if (stack.is(ModItems.GOOP_BLOCK.get())) return GOOP_BLOCK_CHARGE * UNITS;
        if (stack.is(ModItems.COMPANY_GOOP.get())) return GOOP_CHARGE * UNITS;
        if (stack.is(ModTags.SPEEDER_FUEL)) return BIO_UNITS;
        return 0;
    }

    /** Credits for one charge: 1/40 of the first paid task (Level 4), so 300 at default settings. */
    public static long creditsPerCharge() {
        return Math.max(1, CareerLevels.taskPay(CareerLevels.CREDITS_LEVEL) / 40);
    }

    public static int charge(ItemStack piece) {
        return piece.getOrDefault(ModDataComponents.SUIT_CHARGE.get(), 0);
    }

    /** A piece's full charge in units: each Synergy Battery Pack adds the base capacity again, with no cap. */
    public static int capacity(ItemStack piece) {
        return (int) Math.min(Integer.MAX_VALUE, (long) PIECE_CAPACITY * (1 + batteries(piece)));
    }

    public static boolean hasBattery(ItemStack piece) {
        return batteries(piece) > 0;
    }

    /** Battery Packs installed: the old one-pack flag counts as one. */
    public static int batteries(ItemStack piece) {
        return (piece.getOrDefault(ModDataComponents.SUIT_BATTERY.get(), false) ? 1 : 0)
                + piece.getOrDefault(ModDataComponents.SUIT_BATTERIES.get(), 0);
    }

    public static void installBattery(ItemStack piece) {
        if (!piece.getOrDefault(ModDataComponents.SUIT_BATTERY.get(), false)) piece.set(ModDataComponents.SUIT_BATTERY.get(), true);
        else piece.set(ModDataComponents.SUIT_BATTERIES.get(), Math.min(Integer.MAX_VALUE - 1, piece.getOrDefault(ModDataComponents.SUIT_BATTERIES.get(), 0) + 1));
    }

    public static void setCharge(ItemStack piece, int units) {
        int clamped = Math.max(0, Math.min(capacity(piece), units));
        if (clamped == 0) piece.remove(ModDataComponents.SUIT_CHARGE.get());
        else piece.set(ModDataComponents.SUIT_CHARGE.get(), clamped);
    }

    /** Charge a minute this piece draws right now. Flight only draws while flying. */
    public static int draw(ItemStack piece, boolean flying) {
        int d = 0;
        for (Module m : SynergyArmorItem.modules(piece)) {
            if (m == Module.EXECUTIVE_FLIGHT) d += flying ? FLIGHT_DRAW : 0;
            else d += MODULE_DRAW;
        }
        return d;
    }

    /** Draw a minute with every module running and the wearer flying: the most a piece can cost. */
    public static int maxDraw(ItemStack piece) {
        return draw(piece, true);
    }

    public static boolean billing(CareerData data) {
        return !data.extras.contains(BILLING_KEY) || data.extras.getBoolean(BILLING_KEY);
    }

    public static void setBilling(CareerData data, boolean on) {
        data.extras.putBoolean(BILLING_KEY, on);
    }

    /** Whether a worn piece's modules can run: it has charge, or the account can pay for some. */
    public static boolean canRun(Player player, ItemStack piece) {
        if (player.getAbilities().instabuild) return true;
        if (SeverancePulseBlock.severed(player)) return false;
        if (charge(piece) > 0) return true;
        if (!(player instanceof ServerPlayer sp)) return false;
        CareerData data = CareerService.get(sp);
        return billing(data) && data.credits >= creditsPerCharge();
    }

    /**
     * Bills every worn Synergy piece for the last {@link #BILL_TICKS} of draw: from its own charge first, then from the
     * account (whole charges at a time) when billing is on. Pieces that can't pay go offline until refuelled.
     */
    public static void bill(ServerPlayer player) {
        if (player.getAbilities().instabuild || player.isSpectator()) return;
        boolean flying = player.getAbilities().flying;
        CareerData data = null;
        boolean onCredits = false;
        boolean synced = false;
        EnumSet<EquipmentSlot> offline = EnumSet.noneOf(EquipmentSlot.class);
        int seconds = BILL_TICKS / 20;
        for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!(piece.getItem() instanceof SynergyArmorItem)) continue;
            int need = draw(piece, flying) * seconds; // units: 1 charge a minute = 1 unit a second
            if (need <= 0) continue;
            int have = charge(piece);
            if (have >= need) {
                setCharge(piece, have - need);
                continue;
            }
            if (data == null) data = CareerService.get(player);
            int shortBy = need - have;
            long charges = (shortBy + UNITS - 1) / UNITS;
            long cost = charges * creditsPerCharge();
            if (billing(data) && data.credits >= cost) {
                data.credits -= cost;
                setCharge(piece, (int) (have + charges * UNITS - need));
                onCredits = true;
                synced = true;
            } else {
                setCharge(piece, 0);
                offline.add(slot);
            }
        }
        if (synced) CareerService.sync(player);
        UUID id = player.getUUID();
        boolean wasOnCredits = LAST_ON_CREDITS.getOrDefault(id, false);
        if (onCredits && !wasOnCredits) {
            player.displayClientMessage(Component.translatable("middlemanagement.suit.billing_started",
                    String.format("%,d", creditsPerCharge())).withStyle(ChatFormatting.AQUA), false);
        }
        LAST_ON_CREDITS.put(id, onCredits);
        EnumSet<EquipmentSlot> before = LAST_OFFLINE.getOrDefault(id, EnumSet.noneOf(EquipmentSlot.class));
        if (!offline.isEmpty() && !before.containsAll(offline)) {
            player.displayClientMessage(Component.translatable("middlemanagement.suit.offline").withStyle(ChatFormatting.RED), false);
        }
        LAST_OFFLINE.put(id, offline);
    }

    /** Minutes the piece's charge lasts at its full draw, or -1 if it draws nothing. */
    public static int minutesLeft(ItemStack piece) {
        int d = maxDraw(piece);
        if (d <= 0) return -1;
        return charge(piece) / UNITS / d;
    }
}
