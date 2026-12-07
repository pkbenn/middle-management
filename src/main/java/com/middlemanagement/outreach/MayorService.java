package com.middlemanagement.outreach;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import com.middlemanagement.MiddleManagement;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The mayor of each company village has a few errands for every employee, one after another: stock the pantry, more
 * cameras, a census, street lighting, a municipal bond. Every village keeps its own list. The first village you see
 * through pays half a task's credits per errand (the last one pays a full task and hands over that village's Key);
 * later villages pay half that. Every errand done also takes {@link #DISCOUNT_PER_STEP}% off your prices with that
 * village's traders.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class MayorService {
    public enum Step {
        WELCOME(16), CAMERAS(5), CENSUS(6), LANTERNS(8), BOND(1);

        public final int need;

        Step(int need) {
            this.need = need;
        }
    }

    public static final int DISCOUNT_PER_STEP = 6;

    /** What each player's open mayor screen is showing (sent with the desk sync). */
    private static final Map<UUID, CompoundTag> VIEW = new HashMap<>();

    private MayorService() {}

    /** Your errand list with one village: {step, progress}. Saves from the old single list move to the first village opened. */
    static CompoundTag chain(CareerData data, TerritoryData.Village v) {
        CompoundTag all = data.extras.getCompound("mayorVillages");
        String key = Integer.toString(v.id);
        if (!all.contains(key) && data.extras.contains("mayorStep")) {
            CompoundTag old = new CompoundTag();
            old.putInt("step", data.extras.getInt("mayorStep"));
            old.putInt("progress", data.extras.getInt("mayorProgress"));
            all.put(key, old);
            data.extras.remove("mayorStep");
            data.extras.remove("mayorProgress");
        }
        if (!all.contains(key)) all.put(key, new CompoundTag());
        data.extras.put("mayorVillages", all);
        return all.getCompound(key);
    }

    public static int stepIndex(CareerData data, TerritoryData.Village v) {
        return chain(data, v).getInt("step");
    }

    @Nullable
    public static Step step(CareerData data, TerritoryData.Village v) {
        int i = stepIndex(data, v);
        return i < Step.values().length ? Step.values()[i] : null;
    }

    /** How much cheaper this village's traders are for you, in percent. */
    public static int discount(CareerData data, TerritoryData.Village v) {
        return Math.min(Step.values().length, stepIndex(data, v)) * DISCOUNT_PER_STEP;
    }

    /** Villages whose whole list you've finished. */
    static int chainsDone(CareerData data) {
        int n = 0;
        CompoundTag all = data.extras.getCompound("mayorVillages");
        for (String k : all.getAllKeys()) if (all.getCompound(k).getInt("step") >= Step.values().length) n++;
        return n;
    }

    /** Counts toward the census and street lighting errands in one village. */
    public static void progress(ServerPlayer player, TerritoryData.Village v, Step step, int amount) {
        CareerData data = CareerService.get(player);
        if (!data.hired || step(data, v) != step) return;
        CompoundTag c = chain(data, v);
        int before = c.getInt("progress");
        if (before >= step.need) return;
        c.putInt("progress", Math.min(step.need, before + amount));
        if (before + amount >= step.need) {
            player.displayClientMessage(Component.translatable("middlemanagement.mayor.ready", v.mayorName).withStyle(ChatFormatting.AQUA), true);
        }
        CareerService.sync(player);
    }

    @Nullable
    public static CompoundTag view(ServerPlayer player) {
        return VIEW.get(player.getUUID());
    }

    public static void open(ServerPlayer player, Villager mayor) {
        TerritoryData.Village v = TerritoryData.get(player.server).villageAt(mayor.level().dimension(), mayor.blockPosition());
        if (v == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.mayor.lost"), true);
            return;
        }
        refreshView(player, mayor, v);
        CareerService.sync(player);
        Net.send(player, new OpenScreenPayload(OpenScreenPayload.MAYOR, new BlockPos(mayor.getId(), 0, 0)));
    }

    private static void refreshView(ServerPlayer player, Villager mayor, TerritoryData.Village v) {
        CareerData data = CareerService.get(player);
        CompoundTag tag = new CompoundTag();
        tag.putInt("entity", mayor.getId());
        tag.putString("mayor", v.mayorName);
        tag.putString("village", v.name);
        tag.putInt("step", stepIndex(data, v));
        Step step = step(data, v);
        if (step != null) {
            tag.putInt("need", step.need);
            tag.putInt("progress", currentProgress(player, data, step, v));
        }
        tag.putBoolean("hired", data.hired);
        tag.putInt("discount", discount(data, v));
        tag.putBoolean("repeat", firstChainDone(data, v));
        VIEW.put(player.getUUID(), tag);
    }

    /** Whether you've already finished the list in some other village (later villages pay half). */
    static boolean firstChainDone(CareerData data, TerritoryData.Village v) {
        int done = chainsDone(data);
        boolean thisOne = chain(data, v).getInt("step") >= Step.values().length;
        return done - (thisOne ? 1 : 0) > 0;
    }

    private static int currentProgress(ServerPlayer player, CareerData data, Step step, TerritoryData.Village v) {
        return switch (step) {
            case WELCOME -> ItemMatch.count(player, "minecraft:bread");
            case CAMERAS -> CameraData.get(player.server).countNear(v.dim, v.bell, Villages.RADIUS);
            case BOND -> ItemMatch.count(player, "middlemanagement:goop_block");
            default -> chain(data, v).getInt("progress");
        };
    }

    /** The HAND IN / DONE button on the mayor's screen. */
    public static void act(ServerPlayer player, int entityId) {
        if (!(player.level().getEntity(entityId) instanceof Villager mayor) || !VillageService.isMayor(mayor)
                || mayor.distanceToSqr(player) > 100) return;
        TerritoryData.Village v = TerritoryData.get(player.server).villageAt(mayor.level().dimension(), mayor.blockPosition());
        if (v == null) return;
        CareerData data = CareerService.get(player);
        Step step = step(data, v);
        if (step == null || !data.hired) return;
        if (currentProgress(player, data, step, v) < step.need) return;
        if (step == Step.WELCOME) ItemMatch.remove(player, "minecraft:bread", step.need);
        if (step == Step.BOND) ItemMatch.remove(player, "middlemanagement:goop_block", step.need);
        long pay = CareerLevels.taskPay(data.level) / (firstChainDone(data, v) ? 4 : 2);
        if (step == Step.BOND) {
            pay *= 2;
            ItemStack key = new ItemStack(ModItems.KEY_TO_THE_VILLAGE.get());
            key.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    Component.translatable("middlemanagement.mayor.key_name", v.name).withStyle(style -> style.withItalic(false)));
            ItemMatch.give(player, key, 1);
        }
        data.credits += pay;
        CompoundTag c = chain(data, v);
        c.putInt("step", c.getInt("step") + 1);
        c.putInt("progress", 0);
        player.displayClientMessage(Component.translatable("middlemanagement.mayor.thanks", v.mayorName, String.format("%,d", pay),
                discount(data, v)).withStyle(ChatFormatting.GREEN), false);
        player.level().playSound(null, mayor.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
        refreshView(player, mayor, v);
        CareerService.sync(player);
    }

    /**
     * Opening a trade in a company village: your errands there take a percentage off every price (the cost goes back
     * to normal when the trade closes, the way vanilla's own discounts do).
     */
    @SubscribeEvent
    static void onTrade(PlayerContainerEvent.Open event) {
        if (!(event.getContainer() instanceof MerchantMenu menu) || !(event.getEntity() instanceof ServerPlayer player)) return;
        // Company employees passing through aren't the village's traders, and their prices are set so nothing prints Goop.
        if (com.middlemanagement.npc.EmployeeEntity.tradingWith(player)) return;
        TerritoryData.Village v = TerritoryData.get(player.server).villageAt(player.level().dimension(), player.blockPosition());
        if (v == null) return;
        int pct = discount(CareerService.get(player), v);
        if (pct <= 0) return;
        for (MerchantOffer offer : menu.getOffers()) {
            int cut = offer.getItemCostA().count() * pct / 100;
            if (cut > 0) offer.addToSpecialPriceDiff(-cut);
        }
    }
}
