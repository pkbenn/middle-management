package com.middlemanagement.research;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.List;
import java.util.Map;

/**
 * Dr. Pike's tooling program: one test per Goop-Forged tool. Passing it gets you the tool and its Forging Permit, the
 * smithing template that tool needs. The permit comes back every time you forge with it, and the store sells the tool
 * from then on.
 * <ol>
 *   <li>Level 5: 25 Sandbiters; a Netherite Shovel and 2 Company Alloy Blocks. Shovel.</li>
 *   <li>Level 6: 8 Ravagers; a Netherite Axe and a Totem of Undying. Axe.</li>
 *   <li>Level 7: 2 Veinworms; a Netherite Pickaxe and 8 Ancient Debris. Pickaxe.</li>
 *   <li>Level 8: a Warden and a Wither; a Netherite Sword and a Nether Star. Sword.</li>
 * </ol>
 * Kills count for every employee on that test within {@link ResearchService#CO_OP_RANGE} blocks.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Tooling {
    public static final int[] GATE = {5, 6, 7, 8};
    public static final int STEPS = GATE.length;
    public static final String STEP = "toolStep", NAMED = "toolNamed", CLAIM = "research_tooling";

    private static final List<List<ResearchService.Hunt>> HUNTS = List.of(
            List.of(new ResearchService.Hunt(ModEntities.SANDBITER::get, 25)),
            List.of(new ResearchService.Hunt(() -> EntityType.RAVAGER, 8)),
            List.of(new ResearchService.Hunt(ModEntities.VEINWORM::get, 2)),
            List.of(new ResearchService.Hunt(() -> EntityType.WARDEN, 1), new ResearchService.Hunt(() -> EntityType.WITHER, 1)));
    private static final List<List<Map.Entry<String, Integer>>> BRING = List.of(
            List.of(Map.entry("minecraft:netherite_shovel", 1), Map.entry("middlemanagement:company_alloy_block", 2)),
            List.of(Map.entry("minecraft:netherite_axe", 1), Map.entry("minecraft:totem_of_undying", 1)),
            List.of(Map.entry("minecraft:netherite_pickaxe", 1), Map.entry("minecraft:ancient_debris", 8)),
            List.of(Map.entry("minecraft:netherite_sword", 1), Map.entry("minecraft:nether_star", 1)));

    private Tooling() {}

    /** The tool test {@code step} (0 to 3) pays out. */
    public static Item tool(int step) {
        return switch (step) {
            case 0 -> GearItems.GOOP_SHOVEL.get();
            case 1 -> GearItems.GOOP_AXE.get();
            case 2 -> GearItems.GOOP_PICKAXE.get();
            default -> GearItems.GOOP_SWORD.get();
        };
    }

    public static Item permit(int step) {
        return GearItems.FORGING_PERMITS.get(step).get();
    }

    /** Which test pays out {@code item}, or -1 if it isn't one of the four tools. */
    public static int stepOf(Item item) {
        for (int i = 0; i < STEPS; i++) if (tool(i) == item) return i;
        return -1;
    }

    public static int done(CareerData d) {
        return Math.max(0, Math.min(STEPS, d.extras.getInt(STEP)));
    }

    public static boolean unlocked(CareerData d) {
        int done = done(d);
        return done < STEPS && d.hired && d.level >= GATE[done];
    }

    /** The current test's parts in the order the screen lists them: kills, then what to hand over. */
    public static List<ResearchService.Part> parts(CareerData d, Player player) {
        int done = done(d);
        List<ResearchService.Part> out = new java.util.ArrayList<>();
        if (done >= STEPS) return out;
        List<ResearchService.Hunt> hunts = HUNTS.get(done);
        for (int i = 0; i < hunts.size(); i++) {
            out.add(ResearchService.part("kill", d.extras.getInt(NAMED + i), hunts.get(i).need(), hunts.get(i).type().get().getDescription()));
        }
        for (Map.Entry<String, Integer> e : BRING.get(done)) {
            out.add(ResearchService.part("bring", ItemMatch.count(player, e.getKey()), e.getValue(),
                    BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getKey())).getDescription()));
        }
        return out;
    }

    public static boolean ready(CareerData d, Player player) {
        return unlocked(d) && parts(d, player).stream().allMatch(ResearchService.Part::met);
    }

    public static void claim(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        if (!ready(d, player)) return;
        int done = done(d);
        for (Map.Entry<String, Integer> e : BRING.get(done)) ItemMatch.remove(player, e.getKey(), e.getValue());
        ItemMatch.give(player, new ItemStack(tool(done)), 1);
        ItemMatch.give(player, new ItemStack(permit(done)), 1);
        // The store reads its list of earned things from the scans.
        d.scanned.add(BuiltInRegistries.ITEM.getKey(tool(done)).toString());
        d.extras.putInt(STEP, done + 1);
        for (int i = 0; i < 2; i++) d.extras.remove(NAMED + i);
        player.sendSystemMessage(Component.translatable("middlemanagement.tooling.step_done", tool(done).getDescription()).withStyle(ChatFormatting.AQUA));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.8F, 0.8F);
        CareerService.sync(player);
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || Goopified.summoned(victim)) return;
        EntityType<?> type = Goopified.countsAs(victim);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, victim.getBoundingBox().inflate(ResearchService.CO_OP_RANGE))) {
            CareerData d = CareerService.get(p);
            if (!unlocked(d)) continue;
            List<ResearchService.Hunt> hunts = HUNTS.get(done(d));
            for (int i = 0; i < hunts.size(); i++) {
                ResearchService.Hunt hunt = hunts.get(i);
                int have = d.extras.getInt(NAMED + i);
                if (type != hunt.type().get() || have >= hunt.need()) continue;
                d.extras.putInt(NAMED + i, have + 1);
                p.displayClientMessage(Component.translatable("middlemanagement.research.kills", have + 1, hunt.need()).withStyle(ChatFormatting.AQUA), true);
                CareerService.sync(p);
            }
        }
    }
}
