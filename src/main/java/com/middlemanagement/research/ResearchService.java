package com.middlemanagement.research;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.gear.CompanyArmor;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.Module;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * The prototype program: field tests, each unlocking at a level and each paying out a Synergy piece or module. A test
 * has several parts (see {@link #parts}); kills only count in the gear the test names.
 * <ol>
 *   <li>Level 6, in four pieces of company armor: 200 hostile creatures; bring 8 Echo Shards and a Heart of the Sea.
 *       Synergy Boots + Golden Parachute + Armor Station.</li>
 *   <li>Level 7, in the boots: 3 Wardens; bring 2 Dragon Heads. Synergy Leggings + Fast Track.</li>
 *   <li>Level 8, in two pieces: 3 Elder Guardians and 3 Withers; bring a Nether Star. Synergy Helmet + Night Shift.</li>
 *   <li>Level 10, in three pieces: the Ender Dragon and the Elder Worm; bring 4 Elder Worm Teeth. Synergy Chestplate +
 *       Hazard Pay.</li>
 *   <li>Level 12, in the full suit: send the Founder home. Executive Flight.</li>
 *   <li>Level 12: bring a Hostile Takeover and a Mother Goop. Pike works the goop into the blade: +15 damage, and
 *       from then on you can do it yourself in an anvil for any other one.</li>
 * </ol>
 * Named kills count for every employee on that test within 48 blocks, so a team can go together. A piece comes only
 * from its own test: one you haven't earned is taken back. Earned pieces are sold in the company store, and R&amp;D
 * sells a spare of any module you've earned once.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class ResearchService {
    public static final int STEPS = 6;
    public static final int[] GATE = {6, 7, 8, 10, 12, 12};
    public static final int KILLS = 200;
    public static final int CO_OP_RANGE = 48;
    /** Spare modules cost this many task pays at your level. */
    public static final int MODULE_TASK_PAYS = 3;
    /** Where Dr. Pike stands, relative to the tower origin: the cafeteria, by the east tables. */
    public static final BlockPos POST = new BlockPos(14, 1, 23);
    public static final float POST_YAW = 90.0F;   // facing west, toward the tables
    private static final double REACH_SQR = 10 * 10;

    public static final String STEP = "rdStep", KILLS_KEY = "rdKills", NAMED = "rdNamed", REWORKED = "rdRework", MOTHERED = "rdMothered";
    public static final String CLAIM = "research_claim", BUY = "research_buy";

    /** A named creature a test wants dead, how many, and how many pieces of the test's gear must be on. */
    record Hunt(java.util.function.Supplier<EntityType<?>> type, int need) {}

    private static final List<List<Hunt>> HUNTS = List.of(
            List.of(),
            List.of(new Hunt(() -> EntityType.WARDEN, 3)),
            List.of(new Hunt(() -> EntityType.ELDER_GUARDIAN, 3), new Hunt(() -> EntityType.WITHER, 3)),
            List.of(new Hunt(() -> EntityType.ENDER_DRAGON, 1), new Hunt(ModEntities.ELDER_WORM::get, 1)),
            List.of(new Hunt(ModEntities.BRIAN::get, 1)),
            List.of());
    /**
     * Items a test wants handed over, by item id. Each piece is built over the best armor the pack has: where that
     * armor exists, its matching piece is handed in too. An id no installed mod has is left off the list.
     */
    private static final List<java.util.Map<String, Integer>> BRING = List.of(
            java.util.Map.of("minecraft:echo_shard", 8, "minecraft:heart_of_the_sea", 1, "allthemodium:allthemodium_boots", 1),
            java.util.Map.of("minecraft:dragon_head", 2, "allthemodium:allthemodium_leggings", 1),
            java.util.Map.of("minecraft:nether_star", 1, "allthemodium:allthemodium_helmet", 1),
            java.util.Map.of("middlemanagement:elder_worm_tooth", 4, "allthemodium:allthemodium_chestplate", 1),
            java.util.Map.of(),
            java.util.Map.of());

    /** One line of a test: how far along, how much it wants, and what the screen calls it. */
    public record Part(int have, int need, Component label) {
        public boolean met() {
            return have >= need;
        }
    }

    /** What the current test wants handed over, sorted so the client and the server list it in the same order. */
    static java.util.SortedMap<String, Integer> bring(int done) {
        java.util.SortedMap<String, Integer> out = new java.util.TreeMap<>();
        BRING.get(done).forEach((id, need) -> {
            if (net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(id))) out.put(id, need);
        });
        return out;
    }

    static Part part(String key, int have, int need, Component what) {
        return new Part(Math.min(have, need), need, Component.translatable("middlemanagement.research.part." + key, Math.min(have, need), need, what));
    }

    private ResearchService() {}

    // ---------------------------------------------------------------- state (shared with the client screen)

    /** Steps finished, 0 to 5. */
    public static int done(CareerData d) {
        return Math.max(0, Math.min(STEPS, d.extras.getInt(STEP)));
    }

    /** The current test's parts in the order the screen lists them: kills first, then what to hand over. */
    public static List<Part> parts(CareerData d, Player player) {
        int done = done(d);
        List<Part> out = new java.util.ArrayList<>();
        if (done >= STEPS) return out;
        if (done == 0) out.add(part("hostiles", d.extras.getInt(KILLS_KEY), KILLS, Component.empty()));
        List<Hunt> hunts = HUNTS.get(done);
        for (int i = 0; i < hunts.size(); i++) out.add(part("kill", d.extras.getInt(NAMED + i), hunts.get(i).need(), hunts.get(i).type().get().getDescription()));
        bring(done).forEach((id, need) -> out.add(part("bring", ItemMatch.count(player, id), need,
                net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id)).getDescription())));
        if (done == 5) {
            boolean shown = d.extras.getBoolean(MOTHERED);   // Pike already did this once, before the program was redrawn
            out.add(part("bring", shown || unmotheredBlade(player) != null ? 1 : 0, 1, com.middlemanagement.gear.GearItems.HOSTILE_TAKEOVER.get().getDescription()));
            out.add(part("bring", shown || has(player, com.middlemanagement.places.AfterHours.MOTHER_GOOP.get()) ? 1 : 0, 1, com.middlemanagement.places.AfterHours.MOTHER_GOOP.get().getDescription()));
        }
        return out;
    }

    /** Progress toward the current test over all its parts, and how much it needs. */
    public static int[] progress(CareerData d, Player player) {
        int[] sum = new int[2];
        for (Part part : parts(d, player)) {
            sum[0] += part.have();
            sum[1] += part.need();
        }
        return sum;
    }

    /** Pieces of the right gear worn for the current test's kills: company armor for the first, Synergy after. */
    private static boolean dressed(CareerData d, Player player) {
        int done = done(d);
        return done == 0 ? CompanyArmor.companyPiecesWorn(player) >= 4 : CompanyArmor.synergyPiecesWorn(player) >= Math.min(4, done);
    }

    public static boolean unlocked(CareerData d) {
        int done = done(d);
        return done < STEPS && d.hired && d.level >= GATE[done];
    }

    public static boolean ready(CareerData d, Player player) {
        if (!unlocked(d)) return false;
        int[] p = progress(d, player);
        return p[0] >= p[1];
    }

    /** The piece that goes in {@code slot} has been earned. */
    public static boolean earned(CareerData d, EquipmentSlot slot) {
        int done = done(d);
        return switch (slot) {
            case FEET -> done >= 1;
            case LEGS -> done >= 2;
            case HEAD -> done >= 3;
            case CHEST -> done >= 4;
            default -> false;
        };
    }

    /** Spare modules R&amp;D will sell: one you've earned once, for a piece you've earned. Never Executive Flight. */
    public static boolean forSale(CareerData d, Module m) {
        if (!earned(d, m.slot)) return false;
        return switch (m) {
            case EXECUTIVE_FLIGHT -> false;
            case GOLDEN_PARACHUTE, FAST_TRACK, NIGHT_SHIFT, HAZARD_PAY -> true;   // came with the piece
            case UPWARD_MOBILITY -> SpecialProjects.done(d, "dragon");
            case RISK_ASSESSMENT -> SpecialProjects.done(d, "warden");
            case REBREATHER -> SpecialProjects.done(d, "elder_guardian");
            case CAREER_LADDER -> SpecialProjects.done(d, "vault");
            case LIABILITY_SHIELD -> SpecialProjects.done(d, "monsters");
        };
    }

    /** The strongest donor armor the Armor Station will infuse for this employee: 0 diamond, 1 netherite, 2 anything. */
    public static int infusionTier(CareerData d) {
        return done(d) >= 4 ? 2 : done(d) >= 3 ? 1 : 0;
    }

    /** Earned pieces are on the store's list (kept with the scans, which is what the store reads); the rest are not. */
    public static void fileStore(CareerData d) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.HEAD, EquipmentSlot.CHEST}) {
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(CompanyArmor.piece(CompanyArmor.Line.SYNERGY, slot).getItem()).toString();
            if (earned(d, slot)) d.scanned.add(id);
            else d.scanned.remove(id);
        }
    }

    /** 0.10.0 redrew the program: everyone starts it again, and pieces from the old tests go back to R&amp;D. */
    @SubscribeEvent
    static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CareerData d = CareerService.get(player);
        if (!d.extras.getBoolean(REWORKED)) {
            d.extras.putBoolean(REWORKED, true);
            if (done(d) >= STEPS) d.extras.putBoolean(MOTHERED, true);
            d.extras.remove(STEP);
            d.extras.remove(KILLS_KEY);
            d.extras.remove("rdReady");
        }
        fileStore(d);
    }

    /** A Synergy piece in the hands of someone who hasn't passed its test goes back to R&amp;D. Called as it ticks in an inventory. */
    public static void recall(ServerPlayer player, ItemStack stack, EquipmentSlot slot) {
        if (player.isCreative() || stack.isEmpty() || earned(CareerService.get(player), slot)) return;
        stack.setCount(0);
        player.sendSystemMessage(Component.translatable("middlemanagement.research.recalled").withStyle(ChatFormatting.AQUA));
    }

    public static long modulePrice(int level) {
        return MODULE_TASK_PAYS * CareerLevels.taskPay(Math.max(level, CareerLevels.CREDITS_LEVEL));
    }

    /** A Hostile Takeover in the inventory that hasn't had Mother Goop yet (held first), or null. */
    @org.jetbrains.annotations.Nullable
    static ItemStack unmotheredBlade(Player player) {
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof com.middlemanagement.gear.HostileTakeover && !com.middlemanagement.gear.HostileTakeover.mothered(held)) return held;
        for (ItemStack s : player.getInventory().items) {
            if (s.getItem() instanceof com.middlemanagement.gear.HostileTakeover && !com.middlemanagement.gear.HostileTakeover.mothered(s)) return s;
        }
        return null;
    }

    private static boolean has(Player player, net.minecraft.world.item.Item item) {
        return ItemMatch.count(player, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString()) > 0;
    }

    // ---------------------------------------------------------------- talking to Dr. Pike

    public static void open(ServerPlayer player, ResearcherEntity researcher) {
        CareerService.sync(player);
        Net.send(player, new OpenScreenPayload(OpenScreenPayload.RESEARCH, new BlockPos(researcher.getId(), 0, 0)));
    }

    private static boolean nearResearcher(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(ResearcherEntity.class, player.getBoundingBox().inflate(10),
                e -> e.distanceToSqr(player) <= REACH_SQR).isEmpty();
    }

    public static boolean isResearchAction(String action) {
        return action.startsWith("research_");
    }

    public static void act(ServerPlayer player, String action, String arg) {
        if (!nearResearcher(player)) return;
        switch (action) {
            case CLAIM -> claim(player);
            case BottomDrawer.CLAIM -> BottomDrawer.claim(player);
            case Tooling.CLAIM -> Tooling.claim(player);
            case BUY -> buy(player, Module.byId(arg));
            default -> { }
        }
    }

    public static void claim(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        if (!ready(d, player)) return;
        int done = done(d);
        bring(done).forEach((id, need) -> ItemMatch.remove(player, id, need));
        if (done == 5 && !d.extras.getBoolean(MOTHERED)) {
            ItemStack blade = unmotheredBlade(player);
            if (blade == null) return;
            ItemMatch.remove(player, "middlemanagement:mother_goop", 1);
            com.middlemanagement.gear.HostileTakeover.mother(blade);
        }
        switch (done) {
            case 0 -> {
                // The first piece comes with the station that infuses, fits and fuels the suit.
                reward(player, GearItems.SYNERGY_BOOTS.get(), Module.GOLDEN_PARACHUTE);
                ItemMatch.give(player, new ItemStack(com.middlemanagement.registry.ModItems.ARMOR_STATION.get()), 1);
            }
            case 1 -> reward(player, GearItems.SYNERGY_LEGGINGS.get(), Module.FAST_TRACK);
            case 2 -> reward(player, GearItems.SYNERGY_HELMET.get(), Module.NIGHT_SHIFT);
            case 3 -> reward(player, GearItems.SYNERGY_CHESTPLATE.get(), Module.HAZARD_PAY);
            case 4 -> reward(player, null, Module.EXECUTIVE_FLIGHT);
            case 5 -> { }   // the reward is the blade itself
            default -> { }
        }
        d.extras.putInt(STEP, done + 1);
        d.extras.remove(KILLS_KEY);
        for (int i = 0; i < 2; i++) d.extras.remove(NAMED + i);
        fileStore(d);
        player.sendSystemMessage(Component.translatable("middlemanagement.research.step_done", done + 1, STEPS).withStyle(ChatFormatting.AQUA));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.0F);
        CareerService.sync(player);
    }

    private static void reward(ServerPlayer player, net.minecraft.world.item.Item piece, Module module) {
        if (piece != null) {
            // Delivered fully charged, so the first module works straight away.
            ItemStack stack = new ItemStack(piece);
            com.middlemanagement.gear.SuitPower.setCharge(stack, com.middlemanagement.gear.SuitPower.PIECE_CAPACITY);
            ItemMatch.give(player, stack, 1);
        }
        ItemMatch.give(player, new ItemStack(GearItems.module(module)), 1);
    }

    private static void buy(ServerPlayer player, Module m) {
        CareerData d = CareerService.get(player);
        if (m == null || !forSale(d, m) || d.level < CareerLevels.CREDITS_LEVEL) return;
        long price = com.middlemanagement.department.DepartmentService.modulePrice(d, modulePrice(d.level));
        if (d.credits < price) {
            player.displayClientMessage(Component.translatable("middlemanagement.research.too_poor").withStyle(ChatFormatting.RED), true);
            return;
        }
        d.credits -= price;
        ItemMatch.give(player, new ItemStack(GearItems.module(m)), 1);
        CareerService.sync(player);
    }

    // ---------------------------------------------------------------- field tests

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        if (event.getSource().getEntity() instanceof ServerPlayer killer && victim instanceof Enemy
                && !(victim instanceof com.middlemanagement.ending.LivingGoopEntity) && !com.middlemanagement.goopified.Goopified.summoned(victim)) {
            CareerData d = CareerService.get(killer);
            if (unlocked(d) && done(d) == 0 && dressed(d, killer) && d.extras.getInt(KILLS_KEY) < KILLS) {
                int kills = d.extras.getInt(KILLS_KEY) + 1;
                d.extras.putInt(KILLS_KEY, kills);
                if (ready(d, killer)) objectiveMet(killer);
                else if (kills % 25 == 0) killer.displayClientMessage(Component.translatable("middlemanagement.research.kills", kills, KILLS)
                        .withStyle(ChatFormatting.AQUA), true);
                CareerService.sync(killer);
            }
        }
        hunted(level, victim);
    }

    /** The Ender Dragon never dies the usual way: it is removed when its death animation ends. */
    @SubscribeEvent
    static void onLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon
                && dragon.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.KILLED
                && event.getLevel() instanceof ServerLevel level) {
            hunted(level, dragon);
        }
    }

    /** Counts a named kill for every employee nearby whose current test wants it and who is dressed for it. */
    public static void hunted(ServerLevel level, LivingEntity victim) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, victim.getBoundingBox().inflate(CO_OP_RANGE))) {
            CareerData d = CareerService.get(p);
            if (!unlocked(d) || !dressed(d, p)) continue;
            List<Hunt> hunts = HUNTS.get(done(d));
            for (int i = 0; i < hunts.size(); i++) {
                Hunt hunt = hunts.get(i);
                int have = d.extras.getInt(NAMED + i);
                if (victim.getType() != hunt.type().get() || have >= hunt.need()) continue;
                d.extras.putInt(NAMED + i, have + 1);
                if (ready(d, p)) objectiveMet(p);
                else p.displayClientMessage(Component.translatable("middlemanagement.research.kills", have + 1, hunt.need()).withStyle(ChatFormatting.AQUA), true);
                CareerService.sync(p);
            }
        }
    }

    private static void objectiveMet(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("middlemanagement.research.objective_met").withStyle(ChatFormatting.AQUA));
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
    }

    // ---------------------------------------------------------------- staffing

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 200 != 100) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (TowerData.Tower tower : TowerService.towers(level)) staff(level, tower);
        }
    }

    /** Makes sure the tower has its researcher. */
    public static void staff(ServerLevel level, TowerData.Tower tower) {
        BlockPos at = tower.origin.offset(com.middlemanagement.department.AnnexService.pikePost(tower));
        if (!level.isLoaded(at) || tower.builtFloors < 1) return;
        if (level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 96, false) == null) return;
        List<ResearcherEntity> staff = level.getEntitiesOfClass(ResearcherEntity.class, new AABB(tower.center()).inflate(64),
                r -> tower.origin.equals(r.towerOrigin()));
        if (!staff.isEmpty()) {
            // Round 18: once the R&D Annex opens, he moves into his new lab.
            float yaw = com.middlemanagement.department.AnnexService.pikeYaw(tower);
            for (ResearcherEntity r : staff) {
                if (!at.equals(r.home())) r.assign(tower.origin, at, yaw);
            }
            return;
        }
        spawn(level, tower);
    }

    /** Puts a researcher at the tower's cafeteria post. */
    public static ResearcherEntity spawn(ServerLevel level, TowerData.Tower tower) {
        BlockPos at = tower.origin.offset(com.middlemanagement.department.AnnexService.pikePost(tower));
        float POST_YAW = com.middlemanagement.department.AnnexService.pikeYaw(tower);
        ResearcherEntity r = ModEntities.RESEARCHER.get().create(level);
        if (r == null) return null;
        r.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, POST_YAW, 0);
        r.setYHeadRot(POST_YAW);
        r.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        r.assign(tower.origin, at, POST_YAW);
        level.addFreshEntity(r);
        return r;
    }
}
