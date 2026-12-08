package com.middlemanagement.outreach;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.npc.GuardService;
import com.middlemanagement.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Round 17: how the two company guards in a partner village treat its villagers, and how that drifts as the company
 * grows. Friendly at first (hellos, goop at noon). Watchful once anyone reaches the expansion level (following people
 * about, spot checks, everyone indoors after dark). Once the Level 12 takeover starts, a daily assembly at the bell: the
 * village is called in and held still, one villager is picked to stand at the company kiosk until nightfall, and anyone
 * who wanders off is pushed back. Friendly again once Herobrine is beaten. Guards never damage a villager. Round 19b:
 * the guards talk while they do it, in a tone that follows the mood (see {@link #chatter}); players within 16 blocks
 * hear them.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class GuardDuty {
    public static final int FRIENDLY = 0, WATCHFUL = 1, PEACEKEEPERS = 2;
    public static final ResourceLocation ASSEMBLY_HOLD = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "assembly_hold");
    public static final ResourceLocation CHECK_HOLD = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "spot_check");
    /** Times of day: the noon handout or assembly, the pick, the crowd sent home, nightfall, and dawn. */
    public static final int NOON = 6000, HANDOUT_END = 7200, DRAW = 6600, DISMISS = 8400, NIGHTFALL = 12000, DAWN = 23500;
    /** How close to the bell the assembled village stands, and how far before a guard goes to fetch someone. */
    public static final double CROWD = 10, STRAY = 16;
    /** A shove's strength: about a block and a half on flat ground. Falls within 4 s of one do no damage. */
    static final double SHOVE = 0.45;
    static final long FALL_GRACE = 80;

    /** What each village has done today. Not saved: a restart just means the day's routine picks up at the next step. */
    public static final class State {
        long goopDay = -1, assemblyDay = -1;
        final Set<UUID> fed = new HashSet<>();
        @Nullable
        public UUID volunteer;
        boolean drawn;
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    private static final Map<UUID, Long> SHOVED = new HashMap<>();

    private GuardDuty() {}

    /** The guards' manner right now. Follows the highest level anyone has reached, like the goop's early stages. */
    public static int mood(MinecraftServer server) {
        if (!OfficeConfig.guardMoods()) return FRIENDLY;
        TakeoverData data = TakeoverData.get(server);
        if (data.stalemate) return FRIENDLY;
        if (data.active) return PEACEKEEPERS;
        if (data.peakLevel >= OfficeConfig.takeoverExpansionLevel()) return WATCHFUL;
        return FRIENDLY;
    }

    public static State state(TerritoryData.Village v) {
        return STATES.computeIfAbsent(v.id, k -> new State());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 11) return;
        int mood = mood(server);
        for (TerritoryData.Village v : TerritoryData.get(server).villages) {
            if (v.liberated) continue;
            ServerLevel level = server.getLevel(v.dim);
            if (level == null || !level.isLoaded(v.bell)
                    || level.getNearestPlayer(v.bell.getX(), v.bell.getY(), v.bell.getZ(), 96, false) == null) continue;
            long time = level.getDayTime();
            run(level, v, state(v), mood, time % 24000, time / 24000);
        }
        if (server.getTickCount() % 1200 == 11) {
            long now = server.overworld().getGameTime();
            SHOVED.values().removeIf(t -> now - t > FALL_GRACE);
        }
    }

    /** One second of a village's routine at time of day {@code t} on day {@code day}. Public for the game tests. */
    public static void run(ServerLevel level, TerritoryData.Village v, State s, int mood, long t, long day) {
        int r = Villages.RADIUS;
        List<Villager> villagers = level.getEntitiesOfClass(Villager.class, new AABB(v.bell).inflate(r, 24, r), Villager::isAlive);
        List<GuardEntity> guards = new ArrayList<>();
        for (GuardEntity g : GuardService.postGuards(level, v.bell, VillageService.GUARD_RADIUS)) {
            if (g.isAlive() && g.getTarget() == null) guards.add(g);
        }
        RandomSource random = level.getRandom();
        Set<UUID> hold = new HashSet<>();
        boolean night = t >= NIGHTFALL && t < DAWN;

        if (mood == PEACEKEEPERS) {
            assembly(level, v, s, villagers, guards, hold, t, day, random);
        } else {
            s.volunteer = null;
        }
        if (mood == FRIENDLY) {
            friendly(s, villagers, guards, t, day, random);
        } else if (night) {
            curfew(villagers, guards);
        } else if (mood == WATCHFUL || t >= DISMISS) {
            watch(villagers, guards, random);
        }

        // Let go of anyone the routine no longer holds, and anyone whose spot check ended without the guard (it unloaded).
        Set<UUID> checked = new HashSet<>();
        for (GuardEntity g : GuardService.postGuards(level, v.bell, VillageService.GUARD_RADIUS)) {
            if (g.dutyKind() == GuardEntity.DUTY_CHECK && g.dutyVillager() != null) checked.add(g.dutyVillager().getUUID());
        }
        for (Villager villager : villagers) {
            if (!hold.contains(villager.getUUID())) hold(villager, ASSEMBLY_HOLD, false);
            if (!checked.contains(villager.getUUID())) hold(villager, CHECK_HOLD, false);
        }
    }

    // ---------------------------------------------------------------- the three manners

    private static void friendly(State s, List<Villager> villagers, List<GuardEntity> guards, long t, long day, RandomSource random) {
        boolean handout = t >= NOON && t < HANDOUT_END;
        if (handout && s.goopDay != day) {
            s.goopDay = day;
            s.fed.clear();
        }
        for (GuardEntity g : guards) {
            if (g.onDuty()) continue;
            if (handout) {
                Villager next = nearest(g, villagers, x -> !s.fed.contains(x.getUUID()) && !x.isSleeping() && !targeted(guards, x));
                if (next != null) {
                    s.fed.add(next.getUUID());
                    g.giveDuty(next, GuardEntity.DUTY_GOOP, 400, null);
                    continue;
                }
            }
            if (random.nextInt(20) == 0) {
                Villager who = randomNear(g, villagers, 20, x -> !x.isSleeping() && !targeted(guards, x), random);
                if (who != null) g.giveDuty(who, GuardEntity.DUTY_GREET, 300, null);
            }
        }
    }

    private static void watch(List<Villager> villagers, List<GuardEntity> guards, RandomSource random) {
        for (GuardEntity g : guards) {
            if (g.onDuty() || random.nextInt(15) != 0) continue;
            Villager who = randomNear(g, villagers, 32, x -> !x.isSleeping() && !x.isBaby() && !targeted(guards, x), random);
            if (who == null) continue;
            if (random.nextFloat() < 0.6F) g.giveDuty(who, GuardEntity.DUTY_SHADOW, 600, null);
            else g.giveDuty(who, GuardEntity.DUTY_CHECK, 300, null);
        }
    }

    private static void curfew(List<Villager> villagers, List<GuardEntity> guards) {
        for (GuardEntity g : guards) {
            if (g.onDuty()) continue;
            Villager out = nearest(g, villagers, x -> !x.isSleeping() && outdoors(x) && !targeted(guards, x));
            if (out != null) g.giveDuty(out, GuardEntity.DUTY_CURFEW, 400, null);
        }
    }

    /** The noon assembly. Fills {@code hold} with the villagers who should stand still this second. */
    private static void assembly(ServerLevel level, TerritoryData.Village v, State s, List<Villager> villagers, List<GuardEntity> guards,
                                 Set<UUID> hold, long t, long day, RandomSource random) {
        if (t >= NOON && t < DRAW && s.assemblyDay != day) {
            s.assemblyDay = day;
            s.drawn = false;
            s.volunteer = null;
            level.playSound(null, v.bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3.0F, 0.8F);
            tell(level, v, Component.translatable("middlemanagement.village.assembly", v.name));
        }
        boolean today = s.assemblyDay == day;
        Villager volunteer = s.volunteer == null ? null : find(villagers, s.volunteer);

        if (today && t >= NOON && t < DISMISS) {
            if (t >= DRAW && !s.drawn) {
                s.drawn = true;
                volunteer = draw(v, villagers, random);
                if (volunteer != null) {
                    s.volunteer = volunteer.getUUID();
                    level.playSound(null, v.bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3.0F, 0.6F);
                    volunteer.setUnhappyCounter(40);
                    level.playSound(null, volunteer.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 0.9F);
                    tell(level, v, Component.translatable("middlemanagement.village.volunteer", v.name, volunteer.getName()));
                }
            }
            for (Villager x : villagers) {
                if (x == volunteer || x.isBaby() || x.isSleeping()) continue;
                double d = Math.sqrt(x.distanceToSqr(v.bell.getX() + 0.5, x.getY(), v.bell.getZ() + 0.5));
                if (d <= CROWD && t >= DRAW) {
                    hold.add(x.getUUID());
                    hold(x, ASSEMBLY_HOLD, true);
                    look(x, volunteer != null ? volunteer.blockPosition() : v.bell);
                } else if (d > CROWD * 0.6) {
                    walk(x, v.bell, 0.6F, 3);
                }
            }
            for (GuardEntity g : guards) {
                if (g.onDuty()) continue;
                Villager stray = farthest(v.bell, villagers, x -> x != null && !x.isBaby() && !x.isSleeping()
                        && x.distanceToSqr(v.bell.getX() + 0.5, x.getY(), v.bell.getZ() + 0.5) > STRAY * STRAY && !targeted(guards, x));
                if (stray != null) g.giveDuty(stray, GuardEntity.DUTY_SHOVE, 400, v.bell);
            }
        }

        // The volunteer stands at the kiosk, a guard beside them, until nightfall.
        if (volunteer != null && today && t >= DRAW && t < NIGHTFALL) {
            BlockPos spot = kioskSpot(v);
            if (volunteer.distanceToSqr(spot.getX() + 0.5, volunteer.getY(), spot.getZ() + 0.5) <= 1.5) {
                hold.add(volunteer.getUUID());
                hold(volunteer, ASSEMBLY_HOLD, true);
                look(volunteer, v.bell);
            } else {
                hold(volunteer, ASSEMBLY_HOLD, false);
                walk(volunteer, spot, 0.5F, 0);
            }
            boolean escorted = false;
            for (GuardEntity g : GuardService.postGuards(level, v.bell, VillageService.GUARD_RADIUS)) {
                if (g.dutyVillager() == volunteer && g.dutyKind() == GuardEntity.DUTY_ESCORT) escorted = true;
            }
            if (!escorted) {
                for (GuardEntity g : guards) {
                    if (!g.onDuty()) {
                        g.giveDuty(volunteer, GuardEntity.DUTY_ESCORT, (int) (NIGHTFALL - t) + 40, null);
                        break;
                    }
                }
            }
        } else if (s.volunteer != null && (!today || t >= NIGHTFALL || t < NOON)) {
            if (volunteer != null) {
                hold(volunteer, ASSEMBLY_HOLD, false);
                level.broadcastEntityEvent(volunteer, (byte) 14);
            }
            for (GuardEntity g : GuardService.postGuards(level, v.bell, VillageService.GUARD_RADIUS)) {
                if (g.dutyKind() == GuardEntity.DUTY_ESCORT) g.clearDuty();
            }
            s.volunteer = null;
        }
    }

    /** Picks today's volunteer: a grown villager near the bell, never the mayor. */
    @Nullable
    static Villager draw(TerritoryData.Village v, List<Villager> villagers, RandomSource random) {
        List<Villager> near = new ArrayList<>(), any = new ArrayList<>();
        for (Villager x : villagers) {
            if (x.isBaby() || VillageService.isMayor(x)) continue;
            any.add(x);
            if (x.distanceToSqr(v.bell.getX() + 0.5, x.getY(), v.bell.getZ() + 0.5) <= STRAY * STRAY) near.add(x);
        }
        List<Villager> pool = near.isEmpty() ? any : near;
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    /** Where the volunteer stands: in front of the kiosk's Transit Pad, on the bell side. */
    public static BlockPos kioskSpot(TerritoryData.Village v) {
        BlockPos pad = v.pad;
        if (pad == null) return v.bell.offset(2, 0, 0);
        int dx = v.bell.getX() - pad.getX(), dz = v.bell.getZ() - pad.getZ();
        return Math.abs(dz) >= Math.abs(dx) ? pad.offset(0, 0, Integer.signum(dz)) : pad.offset(Integer.signum(dx), 0, 0);
    }

    // ---------------------------------------------------------------- round 19b: what a guard says

    /** How many lines each tone has for each moment (keys middlemanagement.guard.chatter.TONE.EVENT.N). */
    public static final Map<String, Integer> CHATTER = Map.ofEntries(
            Map.entry("friendly.greet", 8), Map.entry("friendly.goop", 6), Map.entry("after.greet", 6),
            Map.entry("watchful.shadow", 6), Map.entry("watchful.check", 8), Map.entry("watchful.curfew", 6),
            Map.entry("peacekeepers.shadow", 5), Map.entry("peacekeepers.check", 6), Map.entry("peacekeepers.curfew", 6),
            Map.entry("peacekeepers.shove", 8), Map.entry("peacekeepers.escort", 6));
    /** A guard says something at most this often, and players this close hear it. */
    public static final int CHATTER_COOLDOWN = 600;
    public static final double CHATTER_RANGE = 16;
    private static final Map<UUID, Long> SPOKE = new HashMap<>();

    /** The guards' tone of voice: friendly, watchful, peacekeepers, or "after" once Herobrine is beaten. */
    public static String tone(MinecraftServer server) {
        int mood = mood(server);
        if (mood == FRIENDLY) return OfficeConfig.guardMoods() && TakeoverData.get(server).stalemate ? "after" : "friendly";
        return mood == WATCHFUL ? "watchful" : "peacekeepers";
    }

    /**
     * Maybe ({@code chance}) has {@code guard} say something to {@code v} for {@code event} (greet, goop, shadow, check,
     * curfew, shove, escort) in today's tone, if it has a line for it and hasn't spoken in the last 30 seconds.
     */
    public static void chatter(GuardEntity guard, Villager v, String event, float chance) {
        if (!(guard.level() instanceof ServerLevel level) || !OfficeConfig.villageChatter() || guard.getRandom().nextFloat() >= chance) return;
        String tone = tone(level.getServer());
        // Back to friendly after the stalemate: the greetings are sheepish, the goop is the same as ever.
        if (tone.equals("after") && !CHATTER.containsKey("after." + event)) tone = "friendly";
        say(guard, v, tone, event);
    }

    /** Says a random {@code tone}.{@code event} line to everyone within 16 blocks. Returns it, or null (no line, or too soon). */
    @Nullable
    public static Component say(GuardEntity guard, Villager v, String tone, String event) {
        if (!(guard.level() instanceof ServerLevel level)) return null;
        Integer count = CHATTER.get(tone + "." + event);
        if (count == null) return null;
        long now = level.getGameTime();
        Long last = SPOKE.get(guard.getUUID());
        if (last != null && now - last < CHATTER_COOLDOWN && now >= last) return null;
        SPOKE.put(guard.getUUID(), now);
        if (SPOKE.size() > 512) SPOKE.values().removeIf(t -> now - t > CHATTER_COOLDOWN);
        Component line = Component.translatable("middlemanagement.guard.chatter", guard.getDisplayName(),
                Component.translatable("middlemanagement.guard.chatter." + tone + "." + event + "." + guard.getRandom().nextInt(count), v.getDisplayName()));
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(guard) <= CHATTER_RANGE * CHATTER_RANGE) p.sendSystemMessage(line);
        }
        return line;
    }

    // ---------------------------------------------------------------- what a guard does at the villager

    public static void greet(GuardEntity guard, Villager v) {
        chatter(guard, v, "greet", 0.6F);
        look(v, guard);
        v.level().broadcastEntityEvent(v, (byte) 14);
        v.playSound(SoundEvents.VILLAGER_YES, 0.6F, 1.0F);
    }

    /** A Company Goop into the villager's pockets. Villagers keep it: they never drop what they carry. */
    public static void handGoop(GuardEntity guard, Villager v) {
        v.getInventory().addItem(new ItemStack(ModItems.COMPANY_GOOP.get()));
        chatter(guard, v, "goop", 0.7F);
        look(v, guard);
        v.level().broadcastEntityEvent(v, (byte) 14);
        v.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.2F);
        v.playSound(SoundEvents.VILLAGER_YES, 0.6F, 1.0F);
    }

    /** Stopped for a look: the villager stands still and shakes their head. The guard's goal lets go when it ends. */
    public static void spotCheck(GuardEntity guard, Villager v) {
        hold(v, CHECK_HOLD, true);
        chatter(guard, v, "check", 0.7F);
        look(v, guard);
        v.setUnhappyCounter(40);
        v.playSound(SoundEvents.VILLAGER_NO, 0.7F, 1.0F);
    }

    /** The villager glances back at the guard following them. */
    public static void glance(Villager v, GuardEntity guard) {
        chatter(guard, v, "shadow", 0.25F);
        look(v, guard);
    }

    /** After dark: a nudge toward the villager's bed, or just away from the guard if they have none. */
    public static void steerHome(GuardEntity guard, Villager v) {
        BlockPos home = v.getBrain().getMemory(MemoryModuleType.HOME)
                .filter(g -> g.dimension().equals(v.level().dimension())).map(GlobalPos::pos).orElse(null);
        if (home != null) {
            walk(v, home, 0.6F, 1);
            shove(guard, v, home);
        } else {
            shove(guard, v, v.blockPosition().offset((int) Math.signum(v.getX() - guard.getX()) * 4, 0, (int) Math.signum(v.getZ() - guard.getZ()) * 4));
        }
    }

    /** A push toward {@code to}. No damage, and no fall damage for a few seconds after. */
    public static void shove(GuardEntity guard, Villager v, BlockPos to) {
        double dx = to.getX() + 0.5 - v.getX(), dz = to.getZ() + 0.5 - v.getZ();
        if (dx * dx + dz * dz < 0.01) return;
        v.knockback(SHOVE, -dx, -dz);
        SHOVED.put(v.getUUID(), v.level().getGameTime());
        walk(v, to, 0.6F, 3);
        v.setUnhappyCounter(20);
        v.playSound(SoundEvents.VILLAGER_NO, 0.6F, 1.0F);
        guard.playSound(SoundEvents.PLAYER_ATTACK_WEAK, 0.4F, 0.8F);
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Villager v) || v.level().isClientSide()) return;
        Long at = SHOVED.get(v.getUUID());
        if (at != null && v.level().getGameTime() - at <= FALL_GRACE) event.setDamageMultiplier(0);
    }

    public static boolean wasShoved(Villager v) {
        Long at = SHOVED.get(v.getUUID());
        return at != null && v.level().getGameTime() - at <= FALL_GRACE;
    }

    // ---------------------------------------------------------------- helpers

    /** Freezes or frees a villager. Transient: nobody stays frozen through a restart or an unload. */
    public static void hold(Villager v, ResourceLocation id, boolean on) {
        AttributeInstance speed = v.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (on && !speed.hasModifier(id)) {
            speed.addTransientModifier(new AttributeModifier(id, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            v.getNavigation().stop();
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        } else if (!on && speed.hasModifier(id)) {
            speed.removeModifier(id);
        }
    }

    public static boolean held(Villager v) {
        AttributeInstance speed = v.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && (speed.hasModifier(ASSEMBLY_HOLD) || speed.hasModifier(CHECK_HOLD));
    }

    public static boolean outdoors(Villager v) {
        return v.level().canSeeSky(v.blockPosition().above());
    }

    private static void walk(Villager v, BlockPos to, float speed, int close) {
        if (v.isSleeping()) return;
        v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, speed, close));
    }

    private static void look(Villager v, Entity at) {
        v.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(at, true));
    }

    private static void look(Villager v, BlockPos at) {
        v.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(at.above()));
    }

    private static void tell(ServerLevel level, TerritoryData.Village v, Component msg) {
        Component line = msg.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(v.bell.getX() + 0.5, v.bell.getY(), v.bell.getZ() + 0.5) <= 64 * 64) p.sendSystemMessage(line);
        }
    }

    private static boolean targeted(List<GuardEntity> guards, Villager v) {
        for (GuardEntity g : guards) {
            if (g.dutyVillager() == v) return true;
        }
        return false;
    }

    @Nullable
    private static Villager find(List<Villager> villagers, UUID id) {
        for (Villager x : villagers) {
            if (x.getUUID().equals(id)) return x;
        }
        return null;
    }

    @Nullable
    private static Villager nearest(GuardEntity g, List<Villager> villagers, java.util.function.Predicate<Villager> ok) {
        Villager best = null;
        double bestD = Double.MAX_VALUE;
        for (Villager x : villagers) {
            if (!ok.test(x)) continue;
            double d = g.distanceToSqr(x);
            if (d < bestD) {
                bestD = d;
                best = x;
            }
        }
        return best;
    }

    @Nullable
    private static Villager farthest(BlockPos from, List<Villager> villagers, java.util.function.Predicate<Villager> ok) {
        Villager best = null;
        double bestD = -1;
        for (Villager x : villagers) {
            if (!ok.test(x)) continue;
            double d = x.distanceToSqr(from.getX() + 0.5, x.getY(), from.getZ() + 0.5);
            if (d > bestD) {
                bestD = d;
                best = x;
            }
        }
        return best;
    }

    @Nullable
    private static Villager randomNear(GuardEntity g, List<Villager> villagers, double range, java.util.function.Predicate<Villager> ok, RandomSource random) {
        List<Villager> pool = new ArrayList<>();
        for (Villager x : villagers) {
            if (ok.test(x) && g.distanceToSqr(x) <= range * range) pool.add(x);
        }
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }
}
