package com.middlemanagement.outreach;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.career.TaskTracker;
import com.middlemanagement.career.TaskType;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Company villages. A Partnership Charter used on a village bell (level 7+, with 3 Company Cameras and a Company
 * Bookshelf around it) makes the village a "partner community": a mayor moves in, two company guards patrol it, a
 * kiosk with a Goop Dispenser and a Transit Pad goes up by the bell, hostile mobs stop spawning nearby, and every
 * villager there trades in Company Goop instead of emeralds.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class VillageService {
    public static final int LEVEL = 5;
    public static final int CAMERAS_NEEDED = 3;
    public static final int GUARDS = 2;
    public static final int GUARD_RADIUS = 40;
    public static final String MAYOR_TAG = "middlemanagement_mayor";
    private static final String[] FIRST = {"Maple", "Willow", "Cedar", "Birch", "Hazel", "Aspen", "Clover", "Juniper", "Briar", "Linden", "Rowan", "Alder"};
    private static final String[] LAST = {"brook", "field", "dale", "ford", "haven", "ridge", "stead", "vale", "crest", "meadow", "hollow", "green"};
    private static final String[] MAYORS = {"Harold", "Agnes", "Bertram", "Mildred", "Cornelius", "Edith", "Rupert", "Winifred", "Ambrose", "Hilda"};

    private VillageService() {}

    // ---------------------------------------------------------------- acquiring

    /** The Partnership Charter was used on a bell. Returns true if the village joined the company. */
    public static boolean acquire(ServerPlayer player, BlockPos bell, ItemStack charter) {
        ServerLevel level = player.serverLevel();
        CareerData data = CareerService.get(player);
        if (!data.hired || data.level < LEVEL) {
            deny(player, Component.translatable("middlemanagement.village.level", LEVEL));
            return false;
        }
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Village existing = territory.villageAt(level.dimension(), bell);
        if (existing != null) {
            deny(player, Component.translatable("middlemanagement.village.already", existing.name));
            return false;
        }
        TerritoryData.Claim claim = territory.claimAt(level.dimension(), bell);
        if (claim == null || !claim.owner.equals(player.getUUID())) {
            deny(player, claim == null ? Component.translatable("middlemanagement.village.need_claim")
                    : Component.translatable("middlemanagement.access.not_yours", claim.name, claim.ownerName));
            return false;
        }
        int cams = CameraData.get(player.server).countNear(level.dimension(), bell, Villages.RADIUS);
        if (cams < CAMERAS_NEEDED) {
            deny(player, Component.translatable("middlemanagement.village.need_cameras", cams, CAMERAS_NEEDED));
            return false;
        }
        if (!hasCompanyBookshelf(level, bell)) {
            deny(player, Component.translatable("middlemanagement.village.need_books"));
            return false;
        }

        TerritoryData.Village v = new TerritoryData.Village();
        java.util.Random rng = new java.util.Random(bell.asLong() * 31 + level.dimension().location().hashCode());
        rng.nextInt();
        rng.nextInt();
        v.name = claim.name;
        v.mayorName = MAYORS[rng.nextInt(MAYORS.length)];
        v.dim = level.dimension();
        v.bell = bell.immutable();
        v.by = player.getUUID();
        v.byName = player.getGameProfile().getName();
        v.day = Days.gameDay(player.server);
        territory.addVillage(v);

        v.pad = buildKiosk(level, bell, v);
        if (v.pad != null) territory.addPad(null, v.name, level.dimension(), v.pad);
        Villager mayor = spawnMayor(level, bell, v);
        if (mayor != null) v.mayor = mayor.getUUID();
        for (int i = 0; i < GUARDS; i++) spawnGuard(level, v);
        territory.setDirty();

        if (!player.isCreative()) charter.shrink(1);
        level.playSound(null, bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0F, 1.0F);
        level.playSound(null, bell, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 0.7F);
        player.server.getPlayerList().broadcastSystemMessage(Component.translatable("middlemanagement.village.joined",
                v.name, v.byName, bell.getX(), bell.getZ()).withStyle(ChatFormatting.AQUA), false);
        TaskTracker.bumpFor(player, TaskType.ACQUIRE, 1);
        CareerService.sync(player);
        return true;
    }

    /** A homely name for a village, the same every time for the same bell. */
    public static String suggestName(BlockPos bell, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim) {
        java.util.Random rng = new java.util.Random(bell.asLong() * 31 + dim.location().hashCode());
        return FIRST[rng.nextInt(FIRST.length)] + LAST[rng.nextInt(LAST.length)];
    }

    private static boolean hasCompanyBookshelf(ServerLevel level, BlockPos bell) {
        int r = Villages.RADIUS;
        for (BlockPos p : BlockPos.betweenClosed(bell.offset(-r, -12, -r), bell.offset(r, 12, r))) {
            if (level.isLoaded(p) && level.getBlockState(p).is(ModBlocks.COMPANY_BOOKSHELF.get())) return true;
        }
        return false;
    }

    /** A 3-wide stand by the bell: Goop Dispenser, Transit Pad, and a company banner. Returns the pad, or null. */
    @Nullable
    private static BlockPos buildKiosk(ServerLevel level, BlockPos bell, TerritoryData.Village v) {
        for (int r = 3; r <= 9; r++) {
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * i / 8;
                int cx = bell.getX() + (int) Math.round(Math.cos(a) * r);
                int cz = bell.getZ() + (int) Math.round(Math.sin(a) * r);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                boolean ok = Math.abs(y - bell.getY()) <= 3;
                for (int dx = -1; dx <= 1 && ok; dx++) {
                    BlockPos ground = new BlockPos(cx + dx, y - 1, cz);
                    ok = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz) == y
                            && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                            && level.getFluidState(ground).isEmpty()
                            && level.getBlockState(ground.above()).canBeReplaced()
                            && level.getBlockState(ground.above(2)).canBeReplaced()
                            && level.getBlockState(ground.above(3)).canBeReplaced();
                }
                if (!ok) continue;
                Direction face = Math.abs(bell.getZ() - cz) >= Math.abs(bell.getX() - cx)
                        ? (bell.getZ() > cz ? Direction.SOUTH : Direction.NORTH)
                        : (bell.getX() > cx ? Direction.EAST : Direction.WEST);
                for (int dx = -1; dx <= 1; dx++) {
                    level.setBlock(new BlockPos(cx + dx, y - 1, cz), Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState(), 3);
                }
                level.setBlock(new BlockPos(cx - 1, y, cz), ModBlocks.GOOP_DISPENSER.get().defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, face), 3);
                BlockPos pad = new BlockPos(cx, y, cz);
                level.setBlock(pad, ModBlocks.TRANSIT_PAD.get().defaultBlockState(), 3);
                BlockPos pole = new BlockPos(cx + 1, y, cz);
                level.setBlock(pole, Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
                level.setBlock(pole.above(), Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState(), 3);
                level.setBlock(pole.above(2), Blocks.LIGHT_BLUE_BANNER.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BannerBlock.ROTATION, face.get2DDataValue() * 4), 3);
                return pad;
            }
        }
        return null;
    }

    @Nullable
    private static Villager spawnMayor(ServerLevel level, BlockPos bell, TerritoryData.Village v) {
        Villager mayor = EntityType.VILLAGER.create(level);
        if (mayor == null) return null;
        BlockPos at = surface(level, bell.offset(2, 0, 0));
        mayor.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
        mayor.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        mayor.setVillagerData(mayor.getVillagerData().setProfession(VillagerProfession.NITWIT));
        mayor.setCustomName(Component.translatable("middlemanagement.mayor.name", v.mayorName));
        mayor.setCustomNameVisible(true);
        mayor.setPersistenceRequired();
        mayor.setInvulnerable(true);
        mayor.addTag(MAYOR_TAG);
        level.addFreshEntity(mayor);
        return mayor;
    }

    private static void spawnGuard(ServerLevel level, TerritoryData.Village v) {
        BlockPos at = surface(level, v.bell.offset(level.random.nextInt(9) - 4, 0, level.random.nextInt(9) - 4));
        GuardService.spawnPostGuard(level, at, v.bell, GUARD_RADIUS, null);
    }

    private static BlockPos surface(ServerLevel level, BlockPos pos) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
    }

    private static void deny(ServerPlayer player, Component msg) {
        player.displayClientMessage(msg.copy().withStyle(ChatFormatting.RED), true);
    }

    public static boolean isMayor(net.minecraft.world.entity.Entity e) {
        return e instanceof Villager && e.getTags().contains(MAYOR_TAG);
    }

    // ---------------------------------------------------------------- upkeep

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 200 != 37) return;
        TerritoryData territory = TerritoryData.get(event.getServer());
        for (TerritoryData.Village v : territory.villages) {
            ServerLevel level = event.getServer().getLevel(v.dim);
            if (level == null || !level.isLoaded(v.bell)
                    || level.getNearestPlayer(v.bell.getX(), v.bell.getY(), v.bell.getZ(), 96, false) == null) continue;
            List<GuardEntity> guards = GuardService.postGuards(level, v.bell, GUARD_RADIUS);
            for (int i = guards.size(); i < GUARDS; i++) spawnGuard(level, v);
            AABB area = new AABB(v.bell).inflate(Villages.RADIUS + 16, 32, Villages.RADIUS + 16);
            if (!v.liberated && level.getEntitiesOfClass(Villager.class, area, VillageService::isMayor).isEmpty()) {
                Villager mayor = spawnMayor(level, v.bell, v);
                if (mayor != null) {
                    v.mayor = mayor.getUUID();
                    territory.setDirty();
                }
            }
        }
    }

    // ---------------------------------------------------------------- villagers

    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Villager villager) || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (isMayor(villager)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            MayorService.open(player, villager);
            return;
        }
        if (TerritoryData.get(player.server).villageAt(villager.level().dimension(), villager.blockPosition()) != null) {
            goopTrades(villager);
        }
    }

    /** Swaps every emerald in a villager's trades for Company Goop (see {@link #swap}). Villagers pay 1 Goop per emerald. */
    public static void goopTrades(Villager villager) {
        MerchantOffers offers = villager.getOffers();
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer o = offers.get(i);
            ItemStack result = o.getResult().is(Items.EMERALD)
                    ? new ItemStack(ModItems.COMPANY_GOOP.get(), o.getResult().getCount()) : o.getResult();
            ItemCost a = floor(swap(o.getItemCostA()), result);
            Optional<ItemCost> b = o.getItemCostB().map(VillageService::swap);
            boolean goop = a.item().value() == ModItems.COMPANY_GOOP.get() || a.item().value() == ModItems.GOOP_BLOCK.get();
            if (a.equals(o.getItemCostA()) && result == o.getResult() && b.equals(o.getItemCostB())
                    && (!goop || o.getPriceMultiplier() == 0F)) continue;
            // No reputation (curing) or demand discounts on Goop prices: with them, gear bought for a Goop or two
            // reclaimed for a hundred. Hero of the Village still takes its cut; floor() keeps that unprofitable too.
            offers.set(i, new MerchantOffer(a, b, result, o.getUses(), o.getMaxUses(), o.getXp(), 0F, o.getDemand()));
        }
    }

    /** Most Hero of the Village takes off a price (level V). */
    private static final double HERO_OFF = 0.55;

    /**
     * Raises a Goop price so that, even after the biggest Hero discount, it costs more Goop than the Reclamation Unit
     * gives back for what it buys.
     */
    static ItemCost floor(ItemCost cost, ItemStack result) {
        boolean blocks = cost.item().value() == ModItems.GOOP_BLOCK.get();
        if (!blocks && cost.item().value() != ModItems.COMPANY_GOOP.get()) return cost;
        double back = com.middlemanagement.economy.ItemValues.get(result.getItem()) * (double) result.getCount()
                * com.middlemanagement.machine.ReclamationBlockEntity.RATE / 64.0;
        int need = (int) Math.ceil(back / (1 - HERO_OFF)) + 1;
        int have = cost.count() * (blocks ? 9 : 1);
        if (back <= 0 || have >= need) return cost;
        return need <= 64 ? new ItemCost(ModItems.COMPANY_GOOP.get(), need) : new ItemCost(ModItems.GOOP_BLOCK.get(), Math.min(64, (need + 8) / 9));
    }

    /**
     * Prices an emerald cost in Goop at villages.goopPerEmerald each, in Goop Blocks when that's over a stack.
     * One for one would be a money printer: an emerald is worth 256 Goop, so diamond gear bought for a few Goop
     * reclaims for far more.
     */
    private static ItemCost swap(ItemCost cost) {
        if (cost.item().value() != Items.EMERALD) return cost;
        int goop = cost.count() * com.middlemanagement.OfficeConfig.goopPerEmerald();
        if (goop <= 64) return new ItemCost(ModItems.COMPANY_GOOP.get(), goop);
        return new ItemCost(ModItems.GOOP_BLOCK.get(), Math.min(64, (goop + 8) / 9));
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState placed = event.getPlacedBlock();
        if (placed.is(Blocks.LANTERN) || placed.is(Blocks.SOUL_LANTERN)) {
            TerritoryData.Village v = TerritoryData.get(player.server).villageAt(level.dimension(), event.getPos());
            if (v != null) MayorService.progress(player, v, MayorService.Step.LANTERNS, 1);
        }
    }
}
