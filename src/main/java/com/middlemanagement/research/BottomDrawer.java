package com.middlemanagement.research;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.goopified.Goopified;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Dr. Pike's other project: every filing cabinet is the same drawer, and it goes down further than it should.
 * <ol>
 *   <li>Level 4: bring 16 Books and 8 Ender Pearls. The drawer doubles to 54 slots, with one module bay.</li>
 *   <li>Level 6: defeat 10 Endermen. Three module bays.</li>
 *   <li>Level 8: bring 2 Shulker Shells and an Echo Shard. Five module bays.</li>
 * </ol>
 * The bays take a backpack mod's upgrade modules, so without one installed the project ends after the first step.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class BottomDrawer {
    public static final int[] GATE = {4, 6, 8};
    public static final int[] BAYS = {0, 1, 3, 5};
    public static final int BOOKS = 16, PEARLS = 8, KILLS = 10, SHELLS = 2;
    public static final String STEP = "drawerStep", KILLS_KEY = "drawerKills", CLAIM = "research_drawer";
    /** Things you hear when the opened-up drawer slides out. One time in this many. */
    private static final int WHISPERS = 5, WHISPER_CHANCE = 15;

    private BottomDrawer() {}

    /** Whether the drawer can take modules at all. The same answer on both sides: the backpack mod has to be on both. */
    public static boolean modular() {
        return ModList.get().isLoaded("sophisticatedbackpacks");
    }

    public static int steps() {
        return modular() ? GATE.length : 1;
    }

    public static int done(CareerData d) {
        return Math.max(0, Math.min(GATE.length, d.extras.getInt(STEP)));
    }

    public static int bays(ServerPlayer player) {
        return BAYS[done(CareerService.get(player))];
    }

    public static boolean finished(ServerPlayer player) {
        return done(CareerService.get(player)) >= GATE.length;
    }

    public static boolean unlocked(CareerData d) {
        int done = done(d);
        return done < steps() && d.hired && d.level >= GATE[done];
    }

    public static int[] progress(CareerData d, Player player) {
        return switch (done(d)) {
            case 0 -> new int[]{carried(player, Items.BOOK, BOOKS) + carried(player, Items.ENDER_PEARL, PEARLS), BOOKS + PEARLS};
            case 1 -> new int[]{Math.min(KILLS, d.extras.getInt(KILLS_KEY)), KILLS};
            case 2 -> new int[]{carried(player, Items.SHULKER_SHELL, SHELLS) + carried(player, Items.ECHO_SHARD, 1), SHELLS + 1};
            default -> new int[]{0, 0};
        };
    }

    private static int carried(Player player, Item item, int most) {
        return Math.min(most, ItemMatch.count(player, item));
    }

    public static boolean ready(CareerData d, Player player) {
        if (!unlocked(d)) return false;
        int[] p = progress(d, player);
        return p[0] >= p[1];
    }

    public static void claim(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        if (!ready(d, player)) return;
        int done = done(d);
        if (done == 0) {
            ItemMatch.remove(player, Items.BOOK, BOOKS);
            ItemMatch.remove(player, Items.ENDER_PEARL, PEARLS);
        } else if (done == 2) {
            ItemMatch.remove(player, Items.SHULKER_SHELL, SHELLS);
            ItemMatch.remove(player, Items.ECHO_SHARD, 1);
        }
        d.extras.putInt(STEP, done + 1);
        d.extras.remove(KILLS_KEY);
        player.sendSystemMessage(Component.translatable("middlemanagement.drawer.step_done").withStyle(ChatFormatting.AQUA));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDER_CHEST_OPEN, SoundSource.PLAYERS, 0.8F, 0.6F);
        CareerService.sync(player);
    }

    /** Now and then the opened-up drawer isn't quite the way you left it. Flavor only: nothing is ever moved. */
    public static void whisper(ServerPlayer player) {
        if (player.getRandom().nextInt(WHISPER_CHANCE) != 0) return;
        player.sendSystemMessage(Component.translatable("middlemanagement.drawer.whisper." + player.getRandom().nextInt(WHISPERS))
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer) || Goopified.countsAs(event.getEntity()) != EntityType.ENDERMAN
                || Goopified.summoned(event.getEntity())) return;
        CareerData d = CareerService.get(killer);
        if (!unlocked(d) || done(d) != 1 || d.extras.getInt(KILLS_KEY) >= KILLS) return;
        int kills = d.extras.getInt(KILLS_KEY) + 1;
        d.extras.putInt(KILLS_KEY, kills);
        killer.displayClientMessage(Component.translatable(kills == KILLS ? "middlemanagement.drawer.objective_met" : "middlemanagement.drawer.kills", kills, KILLS)
                .withStyle(ChatFormatting.AQUA), kills < KILLS);
        CareerService.sync(killer);
    }
}
