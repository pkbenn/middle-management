package com.middlemanagement.union;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.company.TeamGoals;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.outreach.CameraData;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.research.ResearcherEntity;
import com.middlemanagement.tracking.JammerService;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The Union (round 15): Dr. Pike's rebellion against the company, open to every employee once the takeover starts.
 *
 * <ul>
 *   <li><b>Invitation:</b> Pike emails everyone (desk inbox, memo 101) when the takeover begins, or at login after.</li>
 *   <li><b>Joining:</b> talk to Pike while a running Signal Jammer covers him. He hands over a Union Card.</li>
 *   <li><b>Vandalism:</b> members may break company property (cameras, other people's Access Terminals, Uplinks).
 *       A guard within {@link #GUARD_SIGHT} blocks who can see you, or a working camera within {@link #CAMERA_SIGHT},
 *       gets you caught: Wanted for a Minecraft day, shot on sight by that place's guards, and (with union.bounties)
 *       reported to every other employee with a bonus for taking you down.</li>
 *   <li><b>Liberating a village</b> ends the company's claim there: no mayor, its guards hostile to you for good,
 *       and goop grass can't grow within {@link #LIBERATED_RADIUS} blocks of its bell.</li>
 *   <li><b>Breaking an Uplink</b> stops that tower's goop grass front for union.uplinkDownDays.</li>
 * </ul>
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class UnionService {
    public static final int GUARD_SIGHT = 24;
    public static final int CAMERA_SIGHT = 16;
    public static final int LIBERATED_RADIUS = 48;
    public static final long WANTED_TICKS = 24000;
    private static final int UPDATE_TICKS = 2400;

    private UnionService() {}

    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    // ---------------------------------------------------------------- invitation

    /** Whether the Union is open to this employee yet. */
    public static boolean open(ServerPlayer player, CareerData data) {
        if (!OfficeConfig.unionEnabled() || !data.hired) return false;
        if (TakeoverService.active(player.server)) return true;
        int lvl = OfficeConfig.unionOpenLevel();
        return lvl < 12 && data.level >= lvl;
    }

    /** Sends Pike's first email if it hasn't gone out yet. */
    public static void invite(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (!open(player, data) || Union.mail(data) >= 1) return;
        deliver(player, data, 1);
    }

    public static void inviteAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) invite(p);
    }

    static void deliver(ServerPlayer player, CareerData data, int mail) {
        Union.setMail(data, mail);
        player.sendSystemMessage(Component.translatable("middlemanagement.union.mail_new").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        CareerService.sync(player);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) invite(player);
    }

    // ---------------------------------------------------------------- talking to Pike

    private static void pike(ServerPlayer player, String line) {
        player.sendSystemMessage(Component.translatable("middlemanagement.union.pike_says",
                Component.translatable("middlemanagement.union.pike." + line)).withStyle(ChatFormatting.WHITE));
    }

    /**
     * Pike, off the record. Returns true when the conversation was a Union one (so his research screen stays shut).
     * Without a running jammer covering him he only talks shop (and the research screen opens as usual).
     */
    public static boolean talk(ServerPlayer player, ResearcherEntity researcher) {
        CareerData data = CareerService.get(player);
        // After the ending Pike runs the company, and prints a Pink Slip for anyone who hands him an Enriched Goop Block
        // (a rematch: no jammer, no Union needed). Anything else and his research screen opens as usual.
        if (com.middlemanagement.ending.TakeoverData.get(player.server).stalemate && data.hired
                && player.getMainHandItem().is(ModItems.ENRICHED_GOOP_BLOCK.get())) {
            if (!player.getAbilities().instabuild) player.getMainHandItem().shrink(1);
            ItemMatch.give(player, new ItemStack(ModItems.PINK_SLIP.get()), 1);
            pike(player, "rematch_slip");
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
            return true;
        }
        if (!open(player, data) || Union.mail(data) < 1) return false;
        if (!JammerService.isJammed(player.serverLevel(), researcher.blockPosition())) {
            if (Union.step(data) < Union.DONE) pike(player, "not_here");
            return false;
        }
        int step = Union.step(data);
        // A member who somehow lost the card (it's kept on death, but servers restart) gets a new one.
        if (Union.member(data) && ItemMatch.count(player, ModItems.UNION_CARD.get()) == 0) {
            ItemMatch.give(player, new ItemStack(ModItems.UNION_CARD.get()), 1);
        }
        switch (step) {
            case Union.NONE -> {
                Union.setStep(data, Union.CAMERAS);
                pike(player, "join1");
                pike(player, "join2");
                pike(player, "join3");
                ItemMatch.give(player, new ItemStack(ModItems.UNION_CARD.get()), 1);
                player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
            }
            case Union.CAMERAS -> pike(player, "cameras");
            case Union.VILLAGE -> pike(player, "village");
            case Union.SAMPLE -> {
                if (ItemMatch.count(player, ModItems.GOOP_GRASS.get()) >= 1 && ItemMatch.count(player, ModItems.GOOP_BLOB.get()) >= 9) {
                    ItemMatch.remove(player, ModItems.GOOP_GRASS.get(), 1);
                    ItemMatch.remove(player, ModItems.GOOP_BLOB.get(), 9);
                    advance(player, data, Union.SABOTAGE);
                    pike(player, "sample_done");
                    deliver(player, data, 2);
                } else {
                    pike(player, "sample");
                }
            }
            case Union.SABOTAGE -> pike(player, "sabotage");
            case Union.PINK_SLIP -> {
                if (ItemMatch.count(player, ModItems.ENRICHED_GOOP_BLOCK.get()) >= 1) {
                    ItemMatch.remove(player, ModItems.ENRICHED_GOOP_BLOCK.get(), 1);
                    ItemMatch.give(player, new ItemStack(ModItems.PINK_SLIP.get()), 1);
                    advance(player, data, Union.PYRAMID);
                    pike(player, "slip_done");
                } else {
                    pike(player, "slip");
                }
            }
            case Union.PYRAMID -> {
                // Lost the slip? He'll print another, on another Enriched Goop Block.
                if (ItemMatch.count(player, ModItems.PINK_SLIP.get()) == 0 && ItemMatch.count(player, ModItems.ENRICHED_GOOP_BLOCK.get()) >= 1) {
                    ItemMatch.remove(player, ModItems.ENRICHED_GOOP_BLOCK.get(), 1);
                    ItemMatch.give(player, new ItemStack(ModItems.PINK_SLIP.get()), 1);
                    pike(player, "slip_again");
                } else {
                    pike(player, "pyramid");
                }
            }
            default -> pike(player, "done");
        }
        CareerService.sync(player);
        return true;
    }

    /** Moves a member on to {@code step} and tells them what's next. */
    public static void advance(ServerPlayer player, CareerData data, int step) {
        if (Union.step(data) >= step) return;
        Union.setStep(data, step);
        player.sendSystemMessage(Component.translatable("middlemanagement.union.step_done",
                Component.translatable("middlemanagement.union.step." + step, Union.cameras(data), Union.CAMERAS_NEEDED))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (step == Union.PINK_SLIP) deliver(player, data, 3);
        CareerService.sync(player);
    }

    // ---------------------------------------------------------------- vandalism

    /** Whether this player may break company property that isn't theirs. */
    public static boolean mayVandalize(Player player) {
        return player instanceof ServerPlayer sp && Union.member(CareerService.get(sp));
    }

    static boolean isCompanyProperty(BlockState state) {
        return state.is(ModBlocks.COMPANY_CAMERA.get()) || state.is(ModBlocks.ACCESS_TERMINAL.get()) || state.is(ModBlocks.UPLINK.get());
    }

    /** Runs after every other mod's checks: the block is really going. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)) return;
        BlockState state = event.getState();
        if (!isCompanyProperty(state)) return;
        CareerData data = CareerService.get(player);
        if (!Union.member(data)) return;
        BlockPos pos = event.getPos();
        int step = Union.step(data);
        if (state.is(ModBlocks.COMPANY_CAMERA.get())) {
            boolean installed = CameraData.get(level.getServer()).cams.stream()
                    .anyMatch(c -> c.dim().equals(level.dimension()) && c.pos().equals(pos));
            if (!installed) return; // a camera nobody hooked up is just a box
            if (step == Union.CAMERAS) {
                int n = Union.cameras(data) + 1;
                Union.setCameras(data, n);
                if (n >= Union.CAMERAS_NEEDED) advance(player, data, Union.VILLAGE);
                else player.displayClientMessage(Component.translatable("middlemanagement.union.step." + Union.CAMERAS, n, Union.CAMERAS_NEEDED)
                        .withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
        } else if (state.is(ModBlocks.ACCESS_TERMINAL.get())) {
            TerritoryData territory = TerritoryData.get(level.getServer());
            TerritoryData.Claim claim = territory.claimByTerminal(level.dimension(), pos);
            if (claim == null) return; // not hooked up to a village
            TerritoryData.Village v = territory.villageAt(level.dimension(), pos);
            if (v != null && !v.liberated) liberate(level, v, player);
            else if (v != null) v.hostile.add(player.getUUID());
            boolean seen = witnessed(level, player, pos);
            if (!claim.owner.equals(player.getUUID())) notifyOwner(level.getServer(), claim, seen ? player : null);
            if (step == Union.VILLAGE) advance(player, data, Union.SAMPLE);
            if (seen) caught(player, data, level, pos);
            CareerService.sync(player);
            return;
        } else if (state.is(ModBlocks.UPLINK.get())) {
            TowerData.Tower tower = towerAt(level, pos);
            if (tower != null) UplinkService.broken(level, tower, player);
            if (step == Union.SABOTAGE) advance(player, data, Union.PINK_SLIP);
        }
        if (witnessed(level, player, pos)) caught(player, data, level, pos);
        CareerService.sync(player);
    }

    /** Where something happened, as guards know it: a company village (its bell) or a tower (its origin), else null. */
    @Nullable
    static BlockPos placeOf(ServerLevel level, BlockPos pos) {
        TerritoryData.Village v = TerritoryData.get(level.getServer()).villageAt(level.dimension(), pos);
        if (v != null) return v.bell;
        return TowerService.nearestTower(level, pos, OfficeConfig.guardRadius()).map(t -> t.origin).orElse(null);
    }

    static Component placeName(ServerLevel level, @Nullable BlockPos place) {
        if (place != null) {
            TerritoryData.Village v = TerritoryData.get(level.getServer()).villageAt(level.dimension(), place);
            if (v != null && v.bell.equals(place)) return Component.literal(v.name);
            return Component.translatable("middlemanagement.union.place_tower", place.getX(), place.getZ());
        }
        return Component.translatable("middlemanagement.union.place_unknown");
    }

    @Nullable
    static TowerData.Tower towerAt(ServerLevel level, BlockPos pos) {
        for (TowerData.Tower t : TowerService.towers(level)) if (t.contains(pos)) return t;
        return null;
    }

    /** The company's claim on this village is over. */
    public static void liberate(ServerLevel level, TerritoryData.Village v, ServerPlayer rebel) {
        TerritoryData territory = TerritoryData.get(level.getServer());
        v.liberated = true;
        v.hostile.add(rebel.getUUID());
        territory.setDirty();
        // The mayor packs up: an ordinary villager again.
        AABB area = new AABB(v.bell).inflate(80, 32, 80);
        for (Villager villager : level.getEntitiesOfClass(Villager.class, area, com.middlemanagement.outreach.VillageService::isMayor)) {
            villager.removeTag(com.middlemanagement.outreach.VillageService.MAYOR_TAG);
            villager.setCustomName(null);
        }
        v.mayor = null;
        // The propaganda comes down with the charter.
        com.middlemanagement.outreach.PosterService.tearDown(level, v.bell);
        rebel.sendSystemMessage(Component.translatable("middlemanagement.union.liberated", v.name).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void notifyOwner(MinecraftServer server, TerritoryData.Claim claim, @Nullable ServerPlayer seen) {
        ServerPlayer owner = server.getPlayerList().getPlayer(claim.owner);
        if (owner == null) return;
        owner.sendSystemMessage((seen != null
                ? Component.translatable("middlemanagement.union.vandalized_by", claim.name, seen.getGameProfile().getName())
                : Component.translatable("middlemanagement.union.vandalized", claim.name)).withStyle(ChatFormatting.RED));
    }

    /** Whether a company guard or a working (unjammed) camera can see {@code player} doing something at {@code at}. */
    public static boolean witnessed(ServerLevel level, ServerPlayer player, BlockPos at) {
        for (GuardEntity guard : level.getEntitiesOfClass(GuardEntity.class, player.getBoundingBox().inflate(GUARD_SIGHT))) {
            if (guard.isAlive() && !player.getUUID().equals(guard.client()) && guard.hasLineOfSight(player)) return true;
        }
        for (CameraData.Cam cam : CameraData.get(level.getServer()).cams) {
            if (!cam.dim().equals(level.dimension()) || cam.pos().equals(at)) continue;
            if (cam.pos().distSqr(player.blockPosition()) > CAMERA_SIGHT * CAMERA_SIGHT) continue;
            if (!JammerService.isJammed(level, cam.pos())) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- wanted

    /** Caught in the act: wanted for a day where it happened, and (with bounties) reported to everyone else. */
    public static void caught(ServerPlayer player, CareerData data, ServerLevel level, BlockPos at) {
        MinecraftServer server = player.server;
        if (com.middlemanagement.ending.TakeoverData.get(server).stalemate) return;   // Pike's company doesn't chase anyone
        long until = now(server) + WANTED_TICKS;
        BlockPos place = placeOf(level, at);
        Set<Long> all = new HashSet<>();
        if (Union.wanted(data, now(server))) for (long p : Union.wantedAt(data)) all.add(p);
        if (place != null) all.add(place.asLong());
        Union.setWanted(data, until, all.stream().mapToLong(Long::longValue).toArray());
        Component where = placeName(level, place);
        player.sendSystemMessage(Component.translatable("middlemanagement.union.caught", where).withStyle(ChatFormatting.RED));
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.0F, 0.6F);
        if (OfficeConfig.unionBounties()) {
            Component msg = Component.translatable("middlemanagement.union.incident", player.getGameProfile().getName(), where, pos(player))
                    .withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p != player && CareerService.get(p).hired) p.sendSystemMessage(msg);
            }
        }
    }

    /** Whether this player is wanted anywhere right now. */
    public static boolean isWanted(Player player) {
        return player instanceof ServerPlayer sp && Union.wanted(CareerService.get(sp), now(sp.server));
    }

    private static String pos(ServerPlayer p) {
        BlockPos b = p.blockPosition();
        return b.getX() + ", " + b.getY() + ", " + b.getZ();
    }

    /** Whether {@code guard} shoots {@code player} on sight: a rebel wanted where the guard works, or one its village hates. */
    public static boolean huntedBy(GuardEntity guard, Player player) {
        if (!(player instanceof ServerPlayer sp) || !(guard.level() instanceof ServerLevel level)) return false;
        if (guard.client() != null && guard.client().equals(player.getUUID())) return false;
        CareerData data = CareerService.get(sp);
        if (!Union.member(data) || com.middlemanagement.ending.TakeoverData.get(level.getServer()).stalemate) return false;
        BlockPos post = guard.post();
        if (post != null) {
            TerritoryData.Village v = TerritoryData.get(level.getServer()).villageAt(level.dimension(), post);
            if (v != null && v.bell.equals(post) && v.hostile.contains(player.getUUID())) return true;
        }
        if (!Union.wanted(data, now(level.getServer()))) return false;
        BlockPos home = guard.towerOrigin() != null ? guard.towerOrigin() : post;
        if (home == null) return false;
        long key = home.asLong();
        for (long p : Union.wantedAt(data)) if (p == key) return true;
        return false;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % UPDATE_TICKS != 0) return;
        long now = now(server);
        for (ServerPlayer rebel : server.getPlayerList().getPlayers()) {
            CareerData data = CareerService.get(rebel);
            if (Union.wantedUntil(data) == 0) continue;
            if (!Union.wanted(data, now)) {
                Union.clearWanted(data);
                rebel.sendSystemMessage(Component.translatable("middlemanagement.union.wanted_over").withStyle(ChatFormatting.GRAY));
                CareerService.sync(rebel);
                continue;
            }
            if (!OfficeConfig.unionBounties()) continue;
            Component msg = Component.translatable("middlemanagement.union.incident_update", rebel.getGameProfile().getName(), pos(rebel),
                    rebel.level().dimension().location().getPath()).withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p != rebel && CareerService.get(p).hired) p.sendSystemMessage(msg);
            }
        }
    }

    /** A wanted rebel taken down by another employee: the bounty pays like a team directive, and the incident closes. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer rebel)) return;
        CareerData data = CareerService.get(rebel);
        if (!Union.wanted(data, now(rebel.server))) return;
        Union.clearWanted(data);
        CareerService.sync(rebel);
        // One bounty per rebel per real day, so two friends can't take turns being "caught" and cashing each other in.
        long today = com.middlemanagement.util.Days.realDay();
        boolean fresh = data.extras.getLong("bountyPaidDay") != today;
        if (OfficeConfig.unionBounties() && fresh && event.getSource().getEntity() instanceof ServerPlayer hunter
                && hunter != rebel && CareerService.get(hunter).hired) {
            data.extras.putLong("bountyPaidDay", today);
            payBounty(hunter);
            Component msg = Component.translatable("middlemanagement.union.incident_closed", rebel.getGameProfile().getName(),
                    hunter.getGameProfile().getName()).withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : rebel.server.getPlayerList().getPlayers()) {
                if (CareerService.get(p).hired) p.sendSystemMessage(msg);
            }
        }
    }

    /** The bounty: what a team directive pays (credits, or goop before credits unlock). No points, no shares. */
    static void payBounty(ServerPlayer hunter) {
        CareerData data = CareerService.get(hunter);
        long credits = com.middlemanagement.career.CareerLevels.directivePay(data.level);
        if (credits > 0) {
            data.credits += credits;
            hunter.sendSystemMessage(Component.translatable("middlemanagement.union.bounty_paid", String.format("%,d CR", credits)).withStyle(ChatFormatting.GOLD));
        } else {
            ItemMatch.give(hunter, new ItemStack(ModItems.COMPANY_GOOP.get()), TeamGoals.GOOP_PAY);
            hunter.sendSystemMessage(Component.translatable("middlemanagement.union.bounty_paid", TeamGoals.GOOP_PAY + " goop").withStyle(ChatFormatting.GOLD));
        }
        CareerService.sync(hunter);
    }

    // ---------------------------------------------------------------- the card stays with you

    private static final Set<UUID> KEEP_CARD = new HashSet<>();

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onPlayerDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean removed = event.getDrops().removeIf((ItemEntity drop) -> drop.getItem().is(ModItems.UNION_CARD.get()));
        if (removed || Union.member(CareerService.get(player))) KEEP_CARD.add(player.getUUID());
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (KEEP_CARD.remove(player.getUUID()) && Union.member(CareerService.get(player))
                && ItemMatch.count(player, ModItems.UNION_CARD.get()) == 0) {
            ItemMatch.give(player, new ItemStack(ModItems.UNION_CARD.get()), 1);
        }
    }

    // ---------------------------------------------------------------- the pyramid and Brian

    /** What each player who fought him gets the first time, besides a World Seed: severance. */
    public static final int SEVERANCE_ENRICHED_BLOCKS = 16;
    /** What sending him home pays each fighter who works for the company, every time: this many top-level task payouts. */
    public static final int HEROBRINE_PAY_TASKS = 5;

    public static long herobrinePay() {
        return HEROBRINE_PAY_TASKS * com.middlemanagement.career.CareerLevels.taskPay(12);
    }

    /**
     * The Pink Slip on the pyramid's crown. Returns why nothing happened, or null if Brian came.
     */
    @Nullable
    public static Component summon(ServerPlayer player, ServerLevel level, BlockPos crown, ItemStack slip) {
        com.middlemanagement.ending.TakeoverData data = com.middlemanagement.ending.TakeoverData.get(level.getServer());
        if (!data.begun) return Component.translatable("middlemanagement.brian.not_yet");
        if (data.brianDefeats > 0 && !OfficeConfig.brianRematch()) return Component.translatable("middlemanagement.brian.gone_home");
        if (!level.getEntitiesOfClass(com.middlemanagement.ending.BrianEntity.class,
                new AABB(crown).inflate(com.middlemanagement.ending.BrianEntity.ARENA * 4, 128, com.middlemanagement.ending.BrianEntity.ARENA * 4)).isEmpty()) {
            return Component.translatable("middlemanagement.brian.already_here");
        }
        if (!Pyramid.complete(level, crown)) return Component.translatable("middlemanagement.brian.wrong_pyramid");
        com.middlemanagement.ending.BrianEntity brian = com.middlemanagement.registry.ModEntities.BRIAN.get().create(level);
        if (brian == null) return Component.translatable("middlemanagement.brian.not_yet");
        brian.moveTo(crown.getX() + 0.5, crown.getY() + 1, crown.getZ() + 0.5, player.getYRot() + 180F, 0);
        brian.setup(crown, 1);
        brian.setup(crown, brian.fightersHere().size());
        brian.setRematch(data.brianDefeats > 0);
        level.addFreshEntity(brian);
        if (!player.getAbilities().instabuild) slip.shrink(1);
        for (int i = 0; i < 3; i++) {
            net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
            if (bolt == null) break;
            bolt.moveTo(crown.getX() + 0.5 + (i - 1) * 3, crown.getY(), crown.getZ() + 0.5 + (i == 1 ? 3 : 0));
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.playSound(null, crown, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0F, 0.5F);
        Component msg = Component.translatable("middlemanagement.brian.joined").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for (ServerPlayer p : level.players()) if (brian.inArena(p)) p.sendSystemMessage(msg);
        return null;
    }

    /**
     * Herobrine is sent home. One Goop Shard falls where he stood (one per fight, however many fought), and every
     * fighter gets {@link #herobrinePay()} credits each time; a fighter's
     * first win also brings a World Seed and severance. The first time it happens at all: the takeover stops for good,
     * every rebel is pardoned, liberated villages forgive, and the board's memo reaches every employee. Nothing anyone
     * built is touched.
     */
    public static void brianDefeated(ServerLevel level, com.middlemanagement.ending.BrianEntity brian) {
        MinecraftServer server = level.getServer();
        com.middlemanagement.ending.TakeoverData data = com.middlemanagement.ending.TakeoverData.get(server);
        boolean first = !data.stalemate;
        data.stalemate = true;
        data.active = false;
        data.brianDefeats++;
        data.setDirty();
        Component stopped = Component.translatable(first ? "middlemanagement.brian.stalemate" : "middlemanagement.brian.sent_home_again")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        long pay = herobrinePay();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            CareerData career = CareerService.get(p);
            boolean fought = brian.fighters().contains(p.getUUID());
            if (first || fought) p.sendSystemMessage(stopped);
            if (fought) {
                if (career.hired && pay > 0) {
                    career.credits += pay;
                    p.sendSystemMessage(Component.translatable("middlemanagement.brian.paid", String.format("%,d CR", pay))
                            .withStyle(ChatFormatting.GOLD));
                }
                if (Union.wins(career) == 0) {
                    ItemMatch.give(p, new ItemStack(ModItems.WORLD_SEED.get()), 1);
                    ItemMatch.giveOrFile(p, new ItemStack(ModItems.ENRICHED_GOOP_BLOCK.get()), SEVERANCE_ENRICHED_BLOCKS);
                }
                Union.addWin(career);
            }
            if (fought || Union.member(career)) finish(p, career);
            if (first) pardon(p, career);
            CareerService.sync(p);
        }
        // One shard per fight: it drops where he stood and never despawns, so the team decides who keeps it.
        net.minecraft.world.entity.item.ItemEntity shard = new net.minecraft.world.entity.item.ItemEntity(level,
                brian.getX(), brian.getY() + 1, brian.getZ(), new ItemStack(ModItems.GOOP_SHARD.get()));
        shard.setUnlimitedLifetime();
        level.addFreshEntity(shard);
        if (first) {
            TerritoryData territory = TerritoryData.get(server);
            for (TerritoryData.Village v : territory.villages) v.hostile.clear();
            territory.setDirty();
        }
    }

    /** After the ending: no longer wanted, and the board's memo in the inbox. */
    static void pardon(ServerPlayer player, CareerData data) {
        if (Union.wantedUntil(data) != 0) Union.clearWanted(data);
        if (data.hired && !Union.board(data)) {
            Union.setBoard(data);
            player.sendSystemMessage(Component.translatable("middlemanagement.union.board_new").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
            player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
        }
        CareerService.sync(player);
    }

    /** The end of the Union's part: step done, and the last email. */
    static void finish(ServerPlayer player, CareerData data) {
        if (Union.member(data)) Union.setStep(data, Union.DONE);
        if (Union.mail(data) < Union.MAILS) deliver(player, data, Union.MAILS);
        CareerService.sync(player);
    }

    @SubscribeEvent
    static void onLoginAfterTheEnd(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CareerData data = CareerService.get(player);
        if (!com.middlemanagement.ending.TakeoverData.get(player.server).stalemate) return;
        if (Union.member(data) && Union.step(data) < Union.DONE) finish(player, data);
        pardon(player, data);
    }

    // ---------------------------------------------------------------- liberated ground

    /** Goop grass never takes ground within {@link #LIBERATED_RADIUS} blocks of a liberated village's bell. */
    public static boolean shielded(ServerLevel level, BlockPos pos) {
        TerritoryData territory = TerritoryData.get(level.getServer());
        for (TerritoryData.Village v : territory.villages) {
            if (!v.liberated || !v.dim.equals(level.dimension())) continue;
            double dx = v.bell.getX() - pos.getX(), dz = v.bell.getZ() - pos.getZ();
            if (dx * dx + dz * dz <= (double) LIBERATED_RADIUS * LIBERATED_RADIUS) return true;
        }
        return false;
    }
}
