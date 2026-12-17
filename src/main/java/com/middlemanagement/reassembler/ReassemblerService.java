package com.middlemanagement.reassembler;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.company.Benefits;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Temporal Reassembler trips. Saved spots live in the career data (so they survive death). A trip takes a 3 second
 * "cataloguing" warm-up that walking or getting hurt cancels, then charges credits and moves you.
 * <p>
 * Price = one task's pay at your level x (4% + 1% per 50 blocks), at most 3 tasks' pay. Changing dimension adds a
 * quarter of a task's pay and measures Nether distance in Overworld blocks (x8). Commuter Pass halves it.
 * <p>
 * Last Known Position: besides the saved spots, the screen always offers a trip to where you last died. The first one
 * each real day is free, later ones cost the usual price. (Index {@link #LAST_DEATH} in the trip actions.)
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class ReassemblerService {
    public static final int LEVEL = CareerLevels.CREDITS_LEVEL;
    public static final int MAX_SPOTS = 8;
    public static final int WARMUP_TICKS = 60;
    public static final int NAME_MAX = 20;
    /** Trip index meaning "where I last died". */
    public static final int LAST_DEATH = -1;
    /** Fractions of a task's pay, in 1/10000. */
    private static final long BASE = 400;
    private static final long PER_50_BLOCKS = 100;
    private static final long CROSS_DIM = 2500;
    private static final long CAP = 30000;

    private record Trip(int index, Vec3 start, long cost, int endTick) {}

    private static final Map<UUID, Trip> TRIPS = new HashMap<>();

    private ReassemblerService() {}

    // ---- price ----

    /** Horizontal distance in Overworld blocks between two spots (Nether counts x8). */
    public static double distance(ResourceKey<Level> fromDim, BlockPos from, ResourceKey<Level> toDim, BlockPos to) {
        double fs = fromDim.equals(Level.NETHER) ? 8 : 1;
        double ts = toDim.equals(Level.NETHER) ? 8 : 1;
        double dx = from.getX() * fs - to.getX() * ts;
        double dz = from.getZ() * fs - to.getZ() * ts;
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static long price(int level, int percent, ResourceKey<Level> fromDim, BlockPos from, ResourceKey<Level> toDim, BlockPos to) {
        long pay = CareerLevels.taskPay(Math.max(LEVEL, level));
        long frac = BASE + (long) (distance(fromDim, from, toDim, to) / 50.0 * PER_50_BLOCKS);
        if (!fromDim.equals(toDim)) frac += CROSS_DIM;
        frac = Math.min(CAP, frac);
        return Math.max(1, pay * frac / 10000 * percent / 100);
    }

    public static long price(ServerPlayer player, CareerData data, Spot spot) {
        return price(data.level, Benefits.travelPercent(data), player.level().dimension(), player.blockPosition(), spot.dim, spot.pos);
    }

    // ---- saved spots ----

    public record Spot(String name, ResourceKey<Level> dim, BlockPos pos, float yaw) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("name", name);
            t.putString("dim", dim.location().toString());
            t.putLong("pos", pos.asLong());
            t.putFloat("yaw", yaw);
            return t;
        }

        @Nullable
        static Spot load(CompoundTag t) {
            ResourceLocation rl = ResourceLocation.tryParse(t.getString("dim"));
            if (rl == null) return null;
            return new Spot(t.getString("name"), ResourceKey.create(Registries.DIMENSION, rl), BlockPos.of(t.getLong("pos")), t.getFloat("yaw"));
        }
    }

    public static ListTag spots(CareerData data) {
        return data.extras.getList("tpLocations", Tag.TAG_COMPOUND);
    }

    @Nullable
    public static Spot spot(CareerData data, int index) {
        ListTag list = spots(data);
        return index >= 0 && index < list.size() ? Spot.load(list.getCompound(index)) : null;
    }

    /** Where the player last died, as a spot (any dimension), or null if they haven't died. */
    @Nullable
    public static Spot lastDeath(ServerPlayer player) {
        return player.getLastDeathLocation()
                .map(g -> new Spot(Component.translatable("middlemanagement.reassembler.last_death").getString(), g.dimension(), g.pos(), player.getYRot()))
                .orElse(null);
    }

    public static boolean freeDeathTrip(CareerData data) {
        return data.extras.getLong("deathTripDay") != com.middlemanagement.util.Days.realDay() + 1;
    }

    @Nullable
    private static Spot tripSpot(ServerPlayer player, CareerData data, int index) {
        return index == LAST_DEATH ? lastDeath(player) : spot(data, index);
    }

    private static long tripPrice(ServerPlayer player, CareerData data, int index, Spot spot) {
        return index == LAST_DEATH && freeDeathTrip(data) ? 0 : price(player, data, spot);
    }

    private static boolean allowed(ServerPlayer player, CareerData data) {
        if (com.middlemanagement.places.Places.OVERTIME.equals(player.level().dimension())) {
            player.displayClientMessage(Component.translatable("middlemanagement.overtime.no_signal").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!data.hired) {
            player.displayClientMessage(Component.translatable("middlemanagement.reassembler.not_employee").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (data.level < LEVEL && !player.getAbilities().instabuild) {
            player.displayClientMessage(Component.translatable("middlemanagement.reassembler.level", LEVEL).withStyle(ChatFormatting.RED), true);
            return false;
        }
        return true;
    }

    public static void open(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (!allowed(player, data)) return;
        CareerService.sync(player);
        Net.send(player, new OpenScreenPayload(OpenScreenPayload.REASSEMBLER, BlockPos.ZERO));
    }

    /** The screen's data: each spot with what a trip there costs from where you stand now. */
    public static CompoundTag view(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        CompoundTag tag = new CompoundTag();
        ListTag out = new ListTag();
        ListTag list = spots(data);
        for (int i = 0; i < list.size(); i++) {
            Spot s = Spot.load(list.getCompound(i));
            if (s == null) continue;
            CompoundTag c = s.save();
            c.putLong("cost", price(player, data, s));
            c.putInt("dist", (int) distance(player.level().dimension(), player.blockPosition(), s.dim, s.pos));
            out.add(c);
        }
        tag.put("spots", out);
        Spot death = lastDeath(player);
        if (death != null) {
            CompoundTag c = death.save();
            c.putLong("cost", tripPrice(player, data, LAST_DEATH, death));
            c.putInt("dist", (int) distance(player.level().dimension(), player.blockPosition(), death.dim, death.pos));
            c.putBoolean("free", freeDeathTrip(data));
            tag.put("death", c);
        }
        tag.putInt("max", MAX_SPOTS);
        tag.putInt("percent", Benefits.travelPercent(data));
        tag.putBoolean("busy", TRIPS.containsKey(player.getUUID()));
        return tag;
    }

    public static void save(ServerPlayer player, String rawName) {
        CareerData data = CareerService.get(player);
        if (!allowed(player, data)) return;
        ListTag list = spots(data);
        if (list.size() >= MAX_SPOTS) {
            player.displayClientMessage(Component.translatable("middlemanagement.reassembler.full", MAX_SPOTS).withStyle(ChatFormatting.RED), true);
            return;
        }
        String name = ChatFormatting.stripFormatting(rawName == null ? "" : rawName).trim();
        if (name.isEmpty()) name = Component.translatable("middlemanagement.reassembler.default_name", list.size() + 1).getString();
        if (name.length() > NAME_MAX) name = name.substring(0, NAME_MAX);
        list.add(new Spot(name, player.level().dimension(), player.blockPosition(), player.getYRot()).save());
        data.extras.put("tpLocations", list);
        player.displayClientMessage(Component.translatable("middlemanagement.reassembler.saved", name).withStyle(ChatFormatting.AQUA), true);
        CareerService.sync(player);
    }

    public static void delete(ServerPlayer player, int index) {
        CareerData data = CareerService.get(player);
        ListTag list = spots(data);
        if (index < 0 || index >= list.size()) return;
        list.remove(index);
        data.extras.put("tpLocations", list);
        CareerService.sync(player);
    }

    // ---- trips ----

    /** GO: checks the price, then starts the warm-up. Credits are only taken when the trip happens. */
    public static void go(ServerPlayer player, int index) {
        CareerData data = CareerService.get(player);
        if (!allowed(player, data) || TRIPS.containsKey(player.getUUID())) return;
        Spot spot = tripSpot(player, data, index);
        if (spot == null) return;
        if (com.middlemanagement.places.Places.OVERTIME.equals(spot.dim)) { // e.g. a last-death spot: the way in is through a wall
            player.displayClientMessage(Component.translatable("middlemanagement.overtime.no_signal").withStyle(ChatFormatting.RED), true);
            return;
        }
        long cost = tripPrice(player, data, index, spot);
        if (data.credits < cost && !player.getAbilities().instabuild) {
            player.displayClientMessage(Component.translatable("middlemanagement.reassembler.broke", cost).withStyle(ChatFormatting.RED), true);
            return;
        }
        TRIPS.put(player.getUUID(), new Trip(index, player.position(), cost, player.tickCount + WARMUP_TICKS));
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
        player.displayClientMessage(Component.translatable("middlemanagement.reassembler.warmup", 3).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    private static void cancel(ServerPlayer player, String why) {
        if (TRIPS.remove(player.getUUID()) == null) return;
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.6F);
        player.displayClientMessage(Component.translatable("middlemanagement.reassembler.cancel_" + why).withStyle(ChatFormatting.GRAY), true);
    }

    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && TRIPS.containsKey(player.getUUID())) cancel(player, "hurt");
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TRIPS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Trip trip = TRIPS.get(player.getUUID());
        if (trip == null) return;
        if (!player.isAlive() || player.position().distanceToSqr(trip.start) > 0.36) {
            cancel(player, "moved");
            return;
        }
        int left = trip.endTick - player.tickCount;
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1, player.getZ(), 6, 0.35, 0.8, 0.35, 0.02);
        if (left > 0) {
            if (left % 20 == 0) {
                player.displayClientMessage(Component.translatable("middlemanagement.reassembler.warmup", left / 20).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
            return;
        }
        TRIPS.remove(player.getUUID());
        arrive(player, trip);
    }

    private static void arrive(ServerPlayer player, Trip trip) {
        CareerData data = CareerService.get(player);
        Spot spot = tripSpot(player, data, trip.index);
        if (spot == null) return;
        long cost = tripPrice(player, data, trip.index, spot);
        if (data.credits < cost && !player.getAbilities().instabuild) {
            player.displayClientMessage(Component.translatable("middlemanagement.reassembler.broke", cost).withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerLevel dest = player.server.getLevel(spot.dim);
        if (dest == null) return;
        dest.getChunk(spot.pos);
        BlockPos safe = safeSpot(dest, spot.pos);
        if (safe == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.reassembler.blocked").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!player.getAbilities().instabuild) data.credits -= cost;
        if (trip.index == LAST_DEATH && cost == 0) data.extras.putLong("deathTripDay", com.middlemanagement.util.Days.realDay() + 1);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.9F, 0.6F);
        player.teleportTo(dest, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, spot.yaw, player.getXRot());
        player.resetFallDistance();
        dest.playSound(null, safe, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.9F, 0.6F);
        dest.sendParticles(ParticleTypes.REVERSE_PORTAL, safe.getX() + 0.5, safe.getY() + 1, safe.getZ() + 0.5, 40, 0.4, 0.9, 0.4, 0.05);
        // Being taken apart and put back together isn't free on the body either.
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 1, false, false, true));
        int line = player.getRandom().nextInt(6);
        player.displayClientMessage(Component.translatable("middlemanagement.reassembler.arrived." + line).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        CareerService.sync(player);
    }

    /** Where a body fits: the saved spot, or the nearest open 2-block space above or below it (8 blocks each way). */
    @Nullable
    public static BlockPos safeSpot(ServerLevel level, BlockPos pos) {
        for (int i = 0; i <= 8; i++) {
            BlockPos up = pos.above(i);
            if (fits(level, up)) return up;
            BlockPos down = pos.below(i);
            if (i > 0 && fits(level, down)) return down;
        }
        return null;
    }

    private static boolean fits(ServerLevel level, BlockPos feet) {
        if (!level.isInWorldBounds(feet) || !level.isInWorldBounds(feet.above())) return false;
        BlockState floor = level.getBlockState(feet.below());
        BlockState a = level.getBlockState(feet);
        BlockState b = level.getBlockState(feet.above());
        boolean open = a.getCollisionShape(level, feet).isEmpty() && b.getCollisionShape(level, feet.above()).isEmpty();
        boolean noHarm = a.getFluidState().isEmpty() || a.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
        boolean noLava = !floor.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) && !a.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
        boolean standable = !floor.getCollisionShape(level, feet.below()).isEmpty() || a.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
        return open && noHarm && noLava && standable;
    }
}
