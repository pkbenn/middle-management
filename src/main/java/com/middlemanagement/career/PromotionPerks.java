package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModEnchantments;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Permanent perks that come with promotions from Level 4, on top of the usual reward pick, so the job pays off early
 * and keeps paying:
 * <ul>
 *   <li>L4: Haste I in company territory</li>
 *   <li>L5: no fall damage in company territory</li>
 *   <li>L6: Seniority on every tool (mining speed grows with your level)</li>
 *   <li>L7: night vision in company territory</li>
 *   <li>L8: four assignments on the board and a fourth task slot</li>
 *   <li>L9: company property (anything this mod makes: Goop, badges, company armor, the suit, machines) stays with you
 *   when you die (Paid Leave does the same for one item of any kind, at any level)</li>
 *   <li>L12: flight in company territory</li>
 * </ul>
 * Company territory = near a company tower, inside a partner village, or inside any community on file.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class PromotionPerks {
    public static final int FIRST_PERK_LEVEL = 4;
    public static final int HASTE = 4, SOFT_LANDING = 5, SENIORITY = 6, NIGHT_VISION = 7, BIG_BOARD = 8, COMPANY_PROPERTY = 9, FLIGHT = 12;
    /** Mining speed per career level from Seniority: +4% a level, so +48% at Level 12. */
    public static final double SENIORITY_PER_LEVEL = 0.04;
    private static final ResourceLocation FLIGHT_ID = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "executive_flight");

    private PromotionPerks() {}

    public static boolean has(CareerData data, int perkLevel) {
        return data.hired && data.level >= perkLevel;
    }

    public static int boardSize(int level) {
        return level >= BIG_BOARD ? 4 : CareerLevels.BOARD_SIZE;
    }

    public static int maxActiveTasks(int level) {
        return level >= BIG_BOARD ? 4 : CareerLevels.MAX_ACTIVE_TASKS;
    }

    /** Near a company tower, in a partner village, or in a community someone keeps on file. */
    public static boolean inTerritory(ServerPlayer player) {
        var pos = player.blockPosition();
        if (TowerService.nearestTower(player.serverLevel(), pos, OfficeConfig.guardRadius()).isPresent()) return true;
        TerritoryData territory = TerritoryData.get(player.server);
        return territory.villageAt(player.level().dimension(), pos) != null || territory.claimAt(player.level().dimension(), pos) != null;
    }

    /** Announced on promotion. */
    public static void announce(ServerPlayer player, int level) {
        String perk = perkAt(level);
        if (perk == null) return;
        player.displayClientMessage(Component.translatable("middlemanagement.perk.new",
                Component.translatable("middlemanagement.perk." + perk)).withStyle(ChatFormatting.LIGHT_PURPLE), false);
    }

    /** The lang suffix of the perk that comes with this level, or null for a level without one. */
    public static String perkAt(int level) {
        return level == HASTE ? "haste" : level == SOFT_LANDING ? "soft_landing" : level == SENIORITY ? "seniority"
                : level == NIGHT_VISION ? "night_vision" : level == BIG_BOARD ? "big_board"
                : level == COMPANY_PROPERTY ? "company_property" : level == FLIGHT ? "flight" : null;
    }

    // ---------------------------------------------------------------- effects, every two seconds

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0) return;
        CareerData data = CareerService.get(player);
        boolean inside = data.level >= FIRST_PERK_LEVEL && data.hired && inTerritory(player);
        if (inside && has(data, HASTE)) player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 80, 0, true, false, true));
        if (inside && has(data, NIGHT_VISION)) player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false, true));
        setFlight(player, inside && has(data, FLIGHT));
    }

    private static void setFlight(ServerPlayer player, boolean on) {
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight == null) return;
        boolean had = flight.hasModifier(FLIGHT_ID);
        if (on && !had) {
            flight.addTransientModifier(new AttributeModifier(FLIGHT_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
        } else if (!on && had) {
            flight.removeModifier(FLIGHT_ID);
            // Leaving company airspace mid-flight: drift down instead of dropping.
            if (!player.onGround()) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, true, false, true));
        }
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CareerData data = CareerService.get(player);
        if (has(data, SOFT_LANDING) && inTerritory(player)) event.setDamageMultiplier(0);
    }

    // ---------------------------------------------------------------- Seniority

    /** Mining speed bonus: the Seniority perk, or the Seniority enchantment on the tool. */
    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        CareerData data = player.level().isClientSide() ? com.middlemanagement.client.ClientCareer.get() : (player instanceof ServerPlayer sp ? CareerService.get(sp) : null);
        if (data == null || !data.hired) return;
        boolean enchanted = ModEnchantments.level(player.level(), ModEnchantments.SENIORITY, player.getMainHandItem()) > 0;
        if (!enchanted && !has(data, SENIORITY)) return;
        event.setNewSpeed((float) (event.getNewSpeed() * (1.0 + SENIORITY_PER_LEVEL * data.level)));
    }

    // ---------------------------------------------------------------- company property stays with you

    /** Whether this player has the company property perk (company property stays with you when you die). */
    public static boolean keepsCompanyProperty(ServerPlayer player) {
        return has(CareerService.get(player), COMPANY_PROPERTY);
    }

    /** Company property: anything registered by this mod. */
    public static boolean companyProperty(ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(MiddleManagement.MODID);
    }

    /**
     * After Life Insurance (which takes everything) has had its turn: keep company property anywhere in the inventory,
     * armor slots included (Level 11 perk), and any item with Paid Leave.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        CareerData data = CareerService.get(player);
        if (data.extras.contains("insuredItems") || data.extras.contains("keptItems")) return;
        boolean company = has(data, COMPANY_PROPERTY);
        HolderLookup.Provider registries = player.registryAccess();
        ListTag kept = new ListTag();
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            boolean keep = (company && companyProperty(stack))
                    || ModEnchantments.level(player.level(), ModEnchantments.PAID_LEAVE, stack) > 0;
            if (!keep) continue;
            CompoundTag t = (CompoundTag) stack.save(registries);
            t.putInt("Slot", i);
            kept.add(t);
            inv.setItem(i, ItemStack.EMPTY);
        }
        if (!kept.isEmpty()) data.extras.put("keptItems", kept);
    }

    /** Another mod cancelled the death after all: hand the kept items straight back. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onDeathSettled(LivingDeathEvent event) {
        // A death moved elsewhere (Overtime, JJK domains) cancels this one and dies again: the player is still dead
        // here, and items put back into a dead player are gone. Leave them for the respawn.
        if (event.isCanceled() && event.getEntity() instanceof ServerPlayer player && !player.isDeadOrDying()) restoreHotbar(player);
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player) restoreHotbar(player);
    }

    public static void restoreHotbar(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (!data.extras.contains("keptItems")) return;
        Inventory inv = player.getInventory();
        for (Tag t : data.extras.getList("keptItems", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int slot = c.getInt("Slot");
            ItemStack.parse(player.registryAccess(), c).ifPresent(s -> {
                if (slot >= 0 && slot < inv.getContainerSize() && inv.getItem(slot).isEmpty()) inv.setItem(slot, s);
                else ItemMatch.give(player, s, s.getCount());
            });
        }
        data.extras.remove("keptItems");
        CareerService.sync(player);
    }
}
