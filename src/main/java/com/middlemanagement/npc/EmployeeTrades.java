package com.middlemanagement.npc;

import com.middlemanagement.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What a company employee trades after hours, by department. Goop is the money, as in company villages.
 *
 * <p>Two rules keep these from printing Goop (checked by a game test against live item values):
 * <ul>
 *   <li>Buying from you, they pay at most half what the Reclamation Unit would give for the same items.</li>
 *   <li>Selling to you, they never charge less than the Reclamation Unit would give back.</li>
 * </ul>
 * Directions to the branch aren't a trade: the trade screen has a "Where's your office?" button
 * ({@link EmployeeEntity#tellOffice}).
 */
public final class EmployeeTrades {
    private EmployeeTrades() {}

    public enum Department {
        SURVEYING, BIODIVERSITY, FACILITIES, CATERING, RECORDS, LOGISTICS, RESEARCH;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public Component title() {
            return Component.translatable("middlemanagement.employee.dept." + id());
        }

        public static Department byId(String id) {
            for (Department d : values()) if (d.id().equals(id)) return d;
            return SURVEYING;
        }
    }

    /** One trade: what you hand over (one or two stacks) and what you get. */
    public record Trade(Supplier<? extends ItemLike> costA, int countA, @Nullable Supplier<? extends ItemLike> costB, int countB,
                        Supplier<? extends ItemLike> result, int resultCount, int maxUses) {
        public MerchantOffer offer() {
            Optional<ItemCost> b = costB == null ? Optional.empty() : Optional.of(new ItemCost(costB.get(), countB));
            return new MerchantOffer(new ItemCost(costA.get(), countA), b, new ItemStack(result.get(), resultCount), maxUses, 0, 0.05F);
        }
    }

    private static final Supplier<Item> GOOP = ModItems.COMPANY_GOOP::get;

    /** You hand over {@code count} of {@code item} and get {@code goop} Goop. */
    private static Trade buys(Item item, int count, int goop, int uses) {
        return new Trade(() -> item, count, null, 0, GOOP, goop, uses);
    }

    /** You pay {@code goop} Goop for {@code count} of {@code item}. */
    private static Trade sells(Supplier<? extends ItemLike> item, int count, int goop, int uses) {
        return new Trade(GOOP, goop, null, 0, item, count, uses);
    }

    private static Trade sells(Item item, int count, int goop, int uses) {
        return sells(() -> item, count, goop, uses);
    }

    public static List<Trade> of(Department dept) {
        return switch (dept) {
            case SURVEYING -> List.of(
                    sells(Items.SPYGLASS, 1, 4, 3),
                    sells(Items.COMPASS, 1, 18, 2),
                    buys(Items.PAPER, 24, 6, 6),
                    buys(Items.AMETHYST_SHARD, 16, 4, 6),
                    buys(Items.COMPASS, 1, 8, 2));
            case BIODIVERSITY -> List.of(
                    buys(Items.ROTTEN_FLESH, 32, 8, 6),
                    buys(Items.BONE, 16, 18, 4),
                    buys(Items.SPIDER_EYE, 8, 8, 4),
                    buys(Items.GUNPOWDER, 8, 12, 4),
                    buys(Items.ENDER_PEARL, 4, 32, 2),
                    buys(Items.SLIME_BALL, 16, 4, 4),
                    sells(Items.LEAD, 2, 2, 4),
                    sells(Items.NAME_TAG, 1, 4, 3),
                    sells(Items.SADDLE, 1, 4, 2));
            case FACILITIES -> List.of(
                    sells(Items.TORCH, 32, 5, 8),
                    sells(Items.LANTERN, 4, 16, 4),
                    sells(ModItems.COMPANY_BOOKSHELF::get, 1, 12, 4),
                    buys(Items.COAL, 16, 16, 4),
                    buys(Items.IRON_INGOT, 6, 12, 4));
            case CATERING -> List.of(
                    sells(ModItems.COFFEE::get, 2, 3, 6),
                    sells(ModItems.GOOP_GUMMIES::get, 3, 3, 6),
                    sells(ModItems.MYSTERY_MEAT::get, 4, 2, 6),
                    sells(Items.BREAD, 6, 7, 6),
                    buys(Items.WHEAT, 20, 3, 8),
                    buys(Items.CARROT, 16, 8, 6),
                    buys(Items.POTATO, 16, 8, 6),
                    buys(Items.COCOA_BEANS, 12, 6, 4));
            case RECORDS -> List.of(
                    sells(ModItems.EMPLOYEE_HANDBOOK::get, 1, 4, 3),
                    sells(Items.BOOK, 3, 8, 4),
                    sells(Items.WRITABLE_BOOK, 1, 4, 4),
                    sells(Items.NAME_TAG, 1, 4, 3),
                    buys(Items.PAPER, 24, 6, 8),
                    buys(Items.LEATHER, 8, 4, 4));
            case LOGISTICS -> List.of(
                    sells(ModItems.ENRICHED_GOOP::get, 1, 7, 6),
                    sells(Items.SADDLE, 1, 4, 2),
                    sells(Items.LEAD, 2, 2, 4),
                    buys(Items.IRON_INGOT, 6, 12, 4),
                    buys(Items.GOLD_INGOT, 2, 32, 2),
                    buys(Items.LEATHER, 16, 8, 4));
            case RESEARCH -> List.of(
                    sells(Items.EXPERIENCE_BOTTLE, 4, 20, 4),
                    sells(Items.SPYGLASS, 1, 4, 2),
                    buys(Items.REDSTONE, 16, 8, 6),
                    buys(Items.AMETHYST_SHARD, 16, 4, 6),
                    buys(Items.GLOW_INK_SAC, 4, 2, 4),
                    buys(Items.COPPER_INGOT, 12, 7, 4));
        };
    }

    /** The full list an employee offers: their department's trades. */
    public static MerchantOffers build(Department dept) {
        MerchantOffers offers = new MerchantOffers();
        for (Trade t : of(dept)) offers.add(t.offer());
        return offers;
    }
}
