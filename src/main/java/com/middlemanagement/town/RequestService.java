package com.middlemanagement.town;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.outreach.Villages;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Round 21 (the person: "village requests at the bell"): villagers pin small, local asks on the village notice board.
 * Up to three at a time, new ones each Minecraft day: deliveries (handed in at the board), hunts (monsters killed in
 * the village), lighting (lights put down in the village) and walking a caravan to its next stop. Anyone can help,
 * no job needed. A finished request pays emeralds, split by how much each helper did; helpers who are offline get
 * theirs the next time they use a board in that village. It also counts as trade for the village's prosperity, and
 * every villager there thinks a little better of the helpers (which lowers prices, the vanilla way).
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class RequestService {
    private RequestService() {}

    public static final String DELIVER = "deliver", HUNT = "hunt", LIGHT = "light", ESCORT = "escort";
    /** Notes on a board at once; days a note stays up unfinished. */
    public static final int MAX = 3, KEEP_DAYS = 3;
    /** A finished request counts as this much trade toward prosperity (5 points). */
    public static final int TRADE_CREDIT = 10;
    /** Lines of text each kind has (keys middlemanagement.request.KIND.N). */
    public static final Map<String, Integer> VARIANTS = Map.of(DELIVER, 6, HUNT, 4, LIGHT, 3, ESCORT, 3);
    /** Who signs each kind of note (keys middlemanagement.request.from.X). */
    public static final Map<String, List<String>> SIGNERS = Map.of(
            DELIVER, List.of("farmer", "grocer", "stallkeeper", "mason", "librarian", "shepherd", "fletcher", "baker"),
            HUNT, List.of("shepherd", "farmer", "butcher", "night_watch"),
            LIGHT, List.of("librarian", "cleric", "elder"),
            ESCORT, List.of("stallkeeper", "broker", "caravan_master"));

    /** Something a village runs short of: item or #tag, how many (min..max), and the pay in emeralds. */
    public record Need(String item, int min, int max, int emeralds) {}

    public static final List<Need> NEEDS = List.of(
            new Need("minecraft:wheat", 20, 32, 3), new Need("minecraft:bread", 8, 16, 4), new Need("minecraft:carrot", 20, 32, 3),
            new Need("minecraft:potato", 20, 32, 3), new Need("#minecraft:logs", 16, 32, 4), new Need("minecraft:torch", 16, 32, 3),
            new Need("#minecraft:wool", 8, 16, 3), new Need("minecraft:coal", 12, 24, 3), new Need("minecraft:iron_ingot", 4, 8, 6),
            new Need("minecraft:glass", 12, 24, 4), new Need("minecraft:book", 3, 6, 5), new Need("minecraft:pumpkin", 6, 12, 4),
            new Need("minecraft:leather", 6, 10, 4), new Need("minecraft:cobblestone", 48, 64, 2), new Need("minecraft:sugar_cane", 16, 32, 3),
            new Need("minecraft:string", 8, 16, 3), new Need("minecraft:cooked_cod", 8, 16, 4), new Need("minecraft:flint", 8, 12, 3));

    private static final Map<UUID, CompoundTag> VIEW = new HashMap<>();

    // ------------------------------------------------------------------ titles

    /**
     * Round 21 (the person: "titles at the villages for doing quests at the board so you can become a thane of the
     * village, with or without the company"): requests you've helped finish in a village earn you a standing there.
     * Friend, Trusted, Hero, then Thane. Each takes a little off that village's prices; becoming Thane is announced,
     * pays a gift, and the village throws a festival in your honour. Nothing to do with the company: it works the same
     * in a partner village and an independent one.
     */
    public static final String[] TITLES = {"stranger", "friend", "trusted", "hero", "thane"};
    public static final int[] TITLE_AT = {0, 1, 3, 6, 10};
    public static final int[] TITLE_DISCOUNT = {0, 0, 5, 10, 15};
    public static final int THANE_GIFT = 32;

    public static int fame(TownData.Town town, UUID player) {
        return town.extra.getCompound("fame").getInt(player.toString());
    }

    public static int title(int fame) {
        int t = 0;
        for (int i = 0; i < TITLE_AT.length; i++) if (fame >= TITLE_AT[i]) t = i;
        return t;
    }

    public static int title(TownData.Town town, UUID player) {
        return title(fame(town, player));
    }

    public static int titleDiscount(@Nullable TownData.Town town, UUID player) {
        return town == null ? 0 : TITLE_DISCOUNT[title(town, player)];
    }

    /** Thanes of this village, by name (for the villagers to talk about). */
    public static List<String> thanes(TownData.Town town) {
        List<String> out = new ArrayList<>();
        CompoundTag names = town.extra.getCompound("fameNames");
        CompoundTag fame = town.extra.getCompound("fame");
        for (String k : fame.getAllKeys()) if (title(fame.getInt(k)) == TITLES.length - 1 && names.contains(k)) out.add(names.getString(k));
        return out;
    }

    /** One more finished request for {@code id} in this village; announces a new title. Public for the game tests. */
    public static void addFame(MinecraftServer server, TownData.Town town, UUID id, String name) {
        CompoundTag fame = town.extra.getCompound("fame");
        int before = fame.getInt(id.toString());
        fame.putInt(id.toString(), before + 1);
        town.extra.put("fame", fame);
        CompoundTag names = town.extra.getCompound("fameNames");
        names.putString(id.toString(), name);
        town.extra.put("fameNames", names);
        int was = title(before), now = title(before + 1);
        if (now == was) return;
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) {
            p.sendSystemMessage(Component.translatable("middlemanagement.title.earned",
                    Component.translatable("middlemanagement.title." + TITLES[now]), town.name(server)).withStyle(ChatFormatting.GOLD));
        }
        if (now == TITLES.length - 1) {
            CompoundTag owed = town.extra.getCompound("owed");
            owed.putInt(id.toString(), owed.getInt(id.toString()) + THANE_GIFT);
            town.extra.put("owed", owed);
            ServerLevel level = server.getLevel(town.dim);
            if (level != null && OfficeConfig.marketDays() && MarketDayService.festival(town) == null) {
                MarketDayService.startFestival(level, TownData.get(server), town, "thane", name, NewsService.now(server));
            }
        }
    }

    // ------------------------------------------------------------------ the notes

    public static ListTag notes(TownData.Town town) {
        if (!town.extra.contains("requests", Tag.TAG_LIST)) town.extra.put("requests", new ListTag());
        return town.extra.getList("requests", Tag.TAG_COMPOUND);
    }

    @Nullable
    static CompoundTag note(TownData.Town town, int id) {
        for (Tag t : notes(town)) if (t instanceof CompoundTag c && c.getInt("id") == id) return c;
        return null;
    }

    /**
     * Once a Minecraft day: takes down finished notes and ones up longer than {@link #KEEP_DAYS}, and pins new ones
     * until there are {@link #MAX}. Public for the game tests.
     */
    public static void refresh(MinecraftServer server, TownData data, TownData.Town town, RandomSource random) {
        if (!OfficeConfig.villageRequests()) return;
        long day = Days.gameDay(server);
        if (town.extra.contains("reqDay") && town.extra.getLong("reqDay") == day) return;
        town.extra.putLong("reqDay", day);
        ListTag list = notes(town);
        list.removeIf(t -> t instanceof CompoundTag c && (c.getBoolean("done") || day - c.getLong("posted") >= KEEP_DAYS));
        int guard = 0;
        while (list.size() < MAX && guard++ < 20) {
            CompoundTag n = make(server, town, random, day);
            if (n != null) list.add(n);
        }
        data.setDirty();
    }

    @Nullable
    static CompoundTag make(MinecraftServer server, TownData.Town town, RandomSource random, long day) {
        ListTag list = notes(town);
        int roll = random.nextInt(100);
        boolean caravans = OfficeConfig.villageCaravans() && town.prosperity >= TownService.STEADY;
        String kind = roll < 55 ? DELIVER : roll < 78 ? HUNT : roll < 92 || !caravans ? LIGHT : ESCORT;
        if (!kind.equals(DELIVER)) {
            for (Tag t : list) if (t instanceof CompoundTag c && c.getString("kind").equals(kind)) return null;   // one of each
        }
        CompoundTag n = new CompoundTag();
        int id = town.extra.getInt("nextReq") + 1;
        town.extra.putInt("nextReq", id);
        n.putInt("id", id);
        n.putString("kind", kind);
        n.putLong("posted", day);
        n.putInt("variant", random.nextInt(VARIANTS.get(kind)));
        List<String> signers = SIGNERS.get(kind);
        n.putString("from", signers.get(random.nextInt(signers.size())));
        switch (kind) {
            case DELIVER -> {
                Need need = NEEDS.get(random.nextInt(NEEDS.size()));
                for (Tag t : list) if (t instanceof CompoundTag c && c.getString("item").equals(need.item())) return null;
                if (!ItemMatch.itemExists(need.item())) return null;
                int count = need.min() + random.nextInt(need.max() - need.min() + 1);
                n.putString("item", need.item());
                n.putInt("need", count);
                n.putInt("emeralds", need.emeralds() + (count > (need.min() + need.max()) / 2 ? 1 : 0));
            }
            case HUNT -> {
                int count = 6 + random.nextInt(7);
                n.putInt("need", count);
                n.putInt("emeralds", 2 + count / 2);
            }
            case LIGHT -> {
                n.putInt("need", 8 + random.nextInt(5));
                n.putInt("emeralds", 3);
            }
            default -> {
                n.putInt("need", 1);
                n.putInt("emeralds", 10);
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ progress

    /** Counts {@code amount} toward a note for {@code player}. Finishes and pays it when it's full. Returns what counted. */
    public static int progress(MinecraftServer server, TownData data, TownData.Town town, CompoundTag n, ServerPlayer player, int amount) {
        if (n.getBoolean("done") || amount <= 0) return 0;
        int left = n.getInt("need") - n.getInt("progress");
        int add = Math.min(left, amount);
        if (add <= 0) return 0;
        n.putInt("progress", n.getInt("progress") + add);
        CompoundTag by = n.getCompound("by");
        by.putInt(player.getStringUUID(), by.getInt(player.getStringUUID()) + add);
        n.put("by", by);
        CompoundTag names = n.getCompound("names");
        names.putString(player.getStringUUID(), player.getGameProfile().getName());
        n.put("names", names);
        if (n.getInt("progress") >= n.getInt("need")) finish(server, data, town, n);
        data.setDirty();
        return add;
    }

    /** Splits the pay by how much each helper did (at least one emerald each), pays who's online and keeps the rest. */
    static void finish(MinecraftServer server, TownData data, TownData.Town town, CompoundTag n) {
        n.putBoolean("done", true);
        CompoundTag by = n.getCompound("by");
        int total = 0;
        for (String k : by.getAllKeys()) total += by.getInt(k);
        int pay = n.getInt("emeralds");
        CompoundTag owed = town.extra.getCompound("owed");
        for (String k : by.getAllKeys()) {
            int share = Math.max(1, Math.round(pay * (float) by.getInt(k) / Math.max(1, total)));
            owed.putInt(k, owed.getInt(k) + share);
        }
        town.extra.put("owed", owed);
        CompoundTag names0 = n.getCompound("names");
        for (String k : by.getAllKeys()) {
            try {
                addFame(server, town, UUID.fromString(k), names0.contains(k) ? names0.getString(k) : "?");
            } catch (IllegalArgumentException ignored) {
            }
        }
        town.addTrade(Days.gameDay(server), TRADE_CREDIT, true);
        ServerLevel level = server.getLevel(town.dim);
        Component msg = Component.translatable("middlemanagement.request.finished", town.name(server)).withStyle(ChatFormatting.GREEN);
        for (String k : by.getAllKeys()) {
            UUID id;
            try {
                id = UUID.fromString(k);
            } catch (IllegalArgumentException e) {
                continue;
            }
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
                p.sendSystemMessage(msg);
                payOwed(p, town);
            }
            if (level != null) {
                for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(town.bell).inflate(Villages.RADIUS, 24, Villages.RADIUS))) {
                    v.getGossips().add(id, GossipType.MINOR_POSITIVE, 20);
                }
            }
        }
        if (level != null) level.playSound(null, town.bell, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        data.setDirty();
    }

    /** Hands {@code player} the emeralds this village owes them. Returns how many. */
    public static int payOwed(ServerPlayer player, TownData.Town town) {
        CompoundTag owed = town.extra.getCompound("owed");
        int n = owed.getInt(player.getStringUUID());
        if (n <= 0) return 0;
        owed.remove(player.getStringUUID());
        town.extra.put("owed", owed);
        ItemMatch.give(player, new ItemStack(Items.EMERALD), n);
        player.sendSystemMessage(Component.translatable("middlemanagement.request.paid", n, town.name(player.server)).withStyle(ChatFormatting.GREEN));
        TownData.get(player.server).setDirty();
        return n;
    }

    @SubscribeEvent
    static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !(event.getEntity() instanceof Enemy)) return;
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        TownData data = TownData.get(level.getServer());
        TownData.Town town = data.townAt(level.dimension(), event.getEntity().blockPosition());
        if (town == null) return;
        for (Tag t : notes(town)) {
            if (t instanceof CompoundTag c && c.getString("kind").equals(HUNT)) progress(level.getServer(), data, town, c, player, 1);
        }
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState placed = event.getPlacedBlock();
        if (placed.getLightEmission(level, event.getPos()) < 10) return;
        TownData data = TownData.get(level.getServer());
        TownData.Town town = data.townAt(level.dimension(), event.getPos());
        if (town == null) return;
        for (Tag t : notes(town)) {
            if (t instanceof CompoundTag c && c.getString("kind").equals(LIGHT)) progress(level.getServer(), data, town, c, player, 1);
        }
    }

    /** A caravan from {@code from} reached {@code to}: players there with it walked it in. */
    static void caravanArrived(MinecraftServer server, TownData data, TownData.Town from, TownData.Town to) {
        ServerLevel level = server.getLevel(to.dim);
        if (level == null) return;
        for (Tag t : notes(from)) {
            if (!(t instanceof CompoundTag c) || !c.getString("kind").equals(ESCORT) || c.getBoolean("done")) continue;
            List<ServerPlayer> with = new ArrayList<>();
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator() && p.distanceToSqr(to.bell.getX(), to.bell.getY(), to.bell.getZ()) <= 48 * 48) with.add(p);
            }
            for (ServerPlayer p : with) {
                CompoundTag by = c.getCompound("by");
                by.putInt(p.getStringUUID(), 1);
                c.put("by", by);
                CompoundTag names = c.getCompound("names");
                names.putString(p.getStringUUID(), p.getGameProfile().getName());
                c.put("names", names);
            }
            if (!with.isEmpty()) {
                c.putInt("progress", 1);
                finish(server, data, from, c);
            }
        }
    }

    // ------------------------------------------------------------------ the board

    @Nullable
    public static CompoundTag view(ServerPlayer player) {
        return VIEW.get(player.getUUID());
    }

    /** Using a notice board: pays what's owed, then shows the village's notes. */
    public static void open(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        TownData data = TownData.get(player.server);
        TownData.Town town = data.townAt(level.dimension(), pos);
        if (town == null) {
            BlockPos bell = Villages.bell(level, pos);
            if (bell != null) town = data.addTown(level.dimension(), bell, Days.gameDay(player.server));
        }
        if (town == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.request.no_village"), true);
            return;
        }
        refresh(player.server, data, town, level.getRandom());
        payOwed(player, town);
        refreshView(player, town, pos);
        CareerService.sync(player);
        Net.send(player, new OpenScreenPayload(OpenScreenPayload.NOTICE_BOARD, pos));
    }

    static void refreshView(ServerPlayer player, TownData.Town town, BlockPos pos) {
        MinecraftServer server = player.server;
        CompoundTag v = new CompoundTag();
        v.putLong("pos", pos.asLong());
        v.putString("village", town.name(server));
        v.putInt("tier", TownService.tier(town.prosperity));
        long day = Days.gameDay(server);
        v.putInt("marketIn", MarketDayService.daysToMarket(day));
        int fame = fame(town, player.getUUID());
        int title = title(fame);
        v.putInt("title", title);
        v.putInt("fame", fame);
        v.putInt("nextAt", title + 1 < TITLE_AT.length ? TITLE_AT[title + 1] : -1);
        CompoundTag fest = MarketDayService.festival(town);
        if (fest != null) {
            v.putString("festKind", fest.getString("kind"));
            v.putString("festSubject", fest.getString("subject"));
        }
        ListTag out = new ListTag();
        for (Tag t : notes(town)) {
            if (!(t instanceof CompoundTag c)) continue;
            CompoundTag n = c.copy();
            n.remove("by");
            String kind = c.getString("kind");
            String icon = switch (kind) {
                case DELIVER -> {
                    ItemStack s = ItemMatch.displayStack(c.getString("item"));
                    yield BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
                }
                case HUNT -> "minecraft:iron_sword";
                case LIGHT -> "minecraft:lantern";
                default -> "minecraft:lead";
            };
            n.putString("icon", icon);
            if (kind.equals(DELIVER)) n.putInt("have", ItemMatch.count(player, c.getString("item")));
            n.putString("thanks", String.join(", ", c.getCompound("names").getAllKeys().stream()
                    .map(k -> c.getCompound("names").getString(k)).sorted().toList()));
            n.remove("names");
            out.add(n);
        }
        v.put("notes", out);
        VIEW.put(player.getUUID(), v);
    }

    /** The board's HAND IN button: hands in what the player carries toward a delivery note. */
    public static void handIn(ServerPlayer player, BlockPos pos, int id) {
        ServerLevel level = player.serverLevel();
        if (player.blockPosition().distSqr(pos) > 8 * 8 || !level.getBlockState(pos).is(ModBlocks.NOTICE_BOARD.get())) return;
        TownData data = TownData.get(player.server);
        TownData.Town town = data.townAt(level.dimension(), pos);
        if (town == null) return;
        handIn(player, data, town, id);
        refreshView(player, town, pos);
        CareerService.sync(player);
    }

    /** Hands in toward note {@code id}. Returns how many items went in. Public for the game tests. */
    public static int handIn(ServerPlayer player, TownData data, TownData.Town town, int id) {
        CompoundTag n = note(town, id);
        if (n == null || !n.getString("kind").equals(DELIVER) || n.getBoolean("done")) return 0;
        String item = n.getString("item");
        int want = Math.min(ItemMatch.count(player, item), n.getInt("need") - n.getInt("progress"));
        if (want <= 0) return 0;
        int took = ItemMatch.remove(player, item, want);
        progress(player.server, data, town, n, player, took);
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8F, 1.0F);
        return took;
    }
}
