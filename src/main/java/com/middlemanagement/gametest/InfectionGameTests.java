package com.middlemanagement.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.goopified.Exposure;
import com.middlemanagement.goopified.GoopifiedZombieEntity;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.outreach.GuardDuty;
import com.middlemanagement.outreach.Remarks;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.outreach.VillageService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.wildlife.GoopCowEntity;
import com.middlemanagement.wildlife.GoopDrifterEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Round 19b: goop infection (standing on goop grass turns the kinds the goop keeps; nothing passive or neutral is
 * harmed; drifters seed the lawn's edge; how far it may run ahead of the slow front) and the villages talking (guards
 * to villagers, and villagers, mayors and guards remarking on the world). Its own batch, since it moves the goop's stage.
 */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class InfectionGameTests {
    private InfectionGameTests() {}

    private record Saved(boolean active, boolean begun, boolean stalemate, boolean reverting, boolean halted, int peak, long ticks, long expansion) {
        static Saved of(TakeoverData d) {
            return new Saved(d.active, d.begun, d.stalemate, d.reverting, d.halted, d.peakLevel, d.ticks, d.expansionTicks);
        }

        void restore(TakeoverData d) {
            d.active = active;
            d.begun = begun;
            d.stalemate = stalemate;
            d.reverting = reverting;
            d.halted = halted;
            d.peakLevel = peak;
            d.ticks = ticks;
            d.expansionTicks = expansion;
        }
    }

    private static void fresh(TakeoverData d, int peak) {
        d.active = d.begun = d.stalemate = d.reverting = d.halted = false;
        d.peakLevel = peak;
        d.ticks = 0;
        d.expansionTicks = 0;
    }

    private static TerritoryData.Village village(GameTestHelper helper, TerritoryData territory, BlockPos relBell, String name) {
        TerritoryData.Village v = new TerritoryData.Village();
        v.name = name;
        v.dim = helper.getLevel().dimension();
        v.bell = helper.absolutePos(relBell);
        v.pad = v.bell.offset(3, 0, 0);
        return territory.addVillage(v);
    }

    /** Grass over the whole pad floor, one goop grass in the middle, and no ceiling. */
    private static void lawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 2; y <= 5; y++) level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(helper.absolutePos(new BlockPos(2, 1, 2)), ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    private static int goopCount(GameTestHelper helper) {
        int n = 0;
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, 1, z))).is(ModBlocks.GOOP_GRASS.get())) n++;
            }
        }
        return n;
    }

    private static AABB pad(GameTestHelper helper) {
        return new AABB(helper.absolutePos(new BlockPos(-1, 0, -1))).expandTowards(7, 7, 7);
    }

    private static <T extends Mob> T calm(GameTestHelper helper, EntityType<T> type, BlockPos rel) {
        T mob = helper.spawn(type, rel);
        mob.setNoAi(true);
        return mob;
    }

    private static Path resource(String... path) {
        return ModList.get().getModFileById(MiddleManagement.MODID).getFile().findResource(path);
    }

    // ---------------------------------------------------------------- infection

    /** About 16 seconds on goop grass turns a zombie goopified and a cow into a goop cow, and the lawn grows. Stepping off lets it fade. */
    @GameTest(template = "test_pad", batch = "infection")
    public static void standingOnGoopGrassTurnsThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TakeoverData d = TakeoverData.get(level.getServer());
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Village v = village(helper, territory, new BlockPos(2, 2, 2), "Testmoor");
        Saved saved = Saved.of(d);
        try {
            fresh(d, 8);
            lawn(helper);
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
            for (int i = 1; i < Exposure.TURN_STEPS; i++) {
                helper.assertTrue(Exposure.expose(level, zombie), "the goop works on a zombie");
                helper.assertTrue(zombie.isAlive() && Exposure.steps(zombie) == i, "still turning after " + i + " checks: " + Exposure.steps(zombie));
            }
            int before = goopCount(helper);
            helper.assertTrue(Exposure.expose(level, zombie), "the last check");
            helper.assertTrue(zombie.isRemoved(), "the zombie is gone");
            List<GoopifiedZombieEntity> turned = level.getEntitiesOfClass(GoopifiedZombieEntity.class, pad(helper));
            helper.assertTrue(turned.size() == 1, "a goopified zombie stands in its place: " + turned.size());
            helper.assertTrue(goopCount(helper) > before, "and the lawn grew where it turned (" + before + " -> " + goopCount(helper) + ")");
            turned.forEach(Entity::discard);

            Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
            for (int i = 0; i < Exposure.TURN_STEPS; i++) Exposure.expose(level, cow);
            List<GoopCowEntity> goopCows = level.getEntitiesOfClass(GoopCowEntity.class, pad(helper));
            helper.assertTrue(cow.isRemoved() && goopCows.size() == 1, "a cow turns into a goop cow instead of dying");
            goopCows.forEach(Entity::discard);

            Cow calf = helper.spawn(EntityType.COW, new BlockPos(3, 2, 3));
            calf.setAge(-24000);
            helper.assertFalse(Exposure.expose(level, calf), "calves don't turn");
            helper.assertFalse(TakeoverService.hostileByDefault(calf), "and the grass doesn't bite them either");
            var witch = helper.spawn(EntityType.WITCH, new BlockPos(3, 2, 1));
            helper.assertFalse(Exposure.expose(level, witch), "witches have no goop version");
            helper.assertTrue(TakeoverService.isPrey(witch) && TakeoverService.hostileByDefault(witch), "so the grass bites them");

            Zombie walker = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 3));
            walker.getPersistentData().putInt(Exposure.KEY, 5);
            walker.getPersistentData().putLong(Exposure.KEY_AT, level.getGameTime() - 10L * TakeoverService.HARM_TICKS);
            Exposure.expose(level, walker);
            helper.assertTrue(Exposure.steps(walker) == 1, "time off the lawn wears it off: " + Exposure.steps(walker));

            fresh(d, 3);
            Zombie early = helper.spawn(EntityType.ZOMBIE, new BlockPos(0, 2, 0));
            helper.assertFalse(Exposure.expose(level, early), "nothing turns before the goop spreads (Level 8)");
            for (Entity e : List.of(calf, witch, walker, early)) e.discard();
        } finally {
            saved.restore(d);
            territory.villages.remove(v);
        }
        helper.succeed();
    }

    /** The person's rule: passive and neutral mobs that aren't on the goop's lists are never harmed, by the grass or living goop. */
    @GameTest(template = "test_pad", batch = "infection")
    public static void grassLeavesPassiveAndNeutralMobsAlone(GameTestHelper helper) {
        List<Mob> spared = List.of(calm(helper, EntityType.WOLF, new BlockPos(0, 2, 0)), calm(helper, EntityType.RABBIT, new BlockPos(1, 2, 0)),
                calm(helper, EntityType.HORSE, new BlockPos(2, 2, 0)), calm(helper, EntityType.BEE, new BlockPos(3, 2, 0)),
                calm(helper, EntityType.ZOMBIFIED_PIGLIN, new BlockPos(4, 2, 0)), calm(helper, EntityType.LLAMA, new BlockPos(0, 2, 1)),
                calm(helper, EntityType.FOX, new BlockPos(1, 2, 1)), calm(helper, EntityType.POLAR_BEAR, new BlockPos(2, 2, 1)));
        for (Mob m : spared) {
            helper.assertFalse(TakeoverService.isPrey(m), m.getType().getDescriptionId() + " is left alone");
            helper.assertFalse(LivingGoopEntity.hunts(m), m.getType().getDescriptionId() + " isn't hunted by living goop");
        }
        List<Mob> eaten = List.of(calm(helper, EntityType.WITCH, new BlockPos(0, 2, 3)), calm(helper, EntityType.CAVE_SPIDER, new BlockPos(1, 2, 3)),
                calm(helper, EntityType.SLIME, new BlockPos(2, 2, 3)), calm(helper, EntityType.PILLAGER, new BlockPos(3, 2, 3)));
        for (Mob m : eaten) {
            helper.assertTrue(TakeoverService.isPrey(m) && TakeoverService.hostileByDefault(m), m.getType().getDescriptionId() + " is hostile, so fair game");
            helper.assertTrue(LivingGoopEntity.hunts(m), m.getType().getDescriptionId() + " is hunted by living goop");
        }
        Cow cow = calm(helper, EntityType.COW, new BlockPos(4, 2, 3));
        helper.assertTrue(TakeoverService.isPrey(cow) && TakeoverService.keeps(cow) && !TakeoverService.hostileByDefault(cow),
                "cows are on the list: the goop turns them, never eats them");
        helper.assertFalse(LivingGoopEntity.hunts(cow), "and living goop leaves them be");

        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(new BlockPos(0, 1, 4)), ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(helper.absolutePos(new BlockPos(4, 1, 4)), ModBlocks.GOOP_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        Zombie onGrass = calm(helper, EntityType.ZOMBIE, new BlockPos(0, 2, 4));
        Zombie onFarm = calm(helper, EntityType.ZOMBIE, new BlockPos(4, 2, 4));
        onGrass.setOnGround(true);
        onFarm.setOnGround(true);
        helper.assertTrue(TakeoverService.onGoopGrass(onGrass), "goop grass counts");
        helper.assertFalse(TakeoverService.onGoopGrass(onFarm), "a goop block never does, so farms stay farms");
        for (Mob m : spared) m.discard();
        for (Mob m : eaten) m.discard();
        for (Mob m : List.of(cow, onGrass, onFarm)) m.discard();
        helper.succeed();
    }

    /** Drifters find plain ground at the lawn's edge and sink into it; infection runs 24 blocks past the slow front, any distance in the takeover. */
    @GameTest(template = "test_pad", batch = "infection")
    public static void driftersCarryGoopToTheEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TakeoverData d = TakeoverData.get(level.getServer());
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Village v = village(helper, territory, new BlockPos(2, 2, 2), "Testwick");
        Saved saved = Saved.of(d);
        try {
            fresh(d, 8);
            lawn(helper);
            var limit = TakeoverService.infectionLimit(level, d);
            helper.assertTrue(limit != null && limit.test(v.bell.offset(20, 0, 0)), "infection reaches past a village's small early lawn");
            helper.assertFalse(limit.test(v.bell.offset(200, 0, 0)), "but not far past it");

            BlockPos from = helper.absolutePos(new BlockPos(2, 2, 2));
            BlockPos spot = null;
            for (int i = 0; i < 80 && spot == null; i++) spot = GoopDrifterEntity.seedSpot(level, from, level.getRandom());
            helper.assertTrue(spot != null, "a drifter finds plain ground near the goop");
            helper.assertTrue(TakeoverService.canTake(level, spot) && !level.getBlockState(spot).is(ModBlocks.GOOP_GRASS.get()), "bare ground, not lawn: " + spot);

            GoopDrifterEntity drifter = ModEntities.GOOP_DRIFTER.get().create(level);
            drifter.moveTo(from.getX() + 0.5, from.getY() + 2, from.getZ() + 0.5);
            level.addFreshEntity(drifter);
            BlockPos target = helper.absolutePos(new BlockPos(0, 1, 0));
            int turned = drifter.sinkInto(level, target);
            helper.assertTrue(turned >= 1 && level.getBlockState(target).is(ModBlocks.GOOP_GRASS.get()), "it sinks in and the ground turns: " + turned);
            helper.assertTrue(drifter.isRemoved(), "and the drifter is used up");

            d.active = true;
            helper.assertTrue(TakeoverService.infectionLimit(level, d) == null, "no limit during the takeover");
            fresh(d, 3);
            var none = TakeoverService.infectionLimit(level, d);
            helper.assertTrue(none != null && !none.test(v.bell), "and none at all before Level 8");
        } finally {
            saved.restore(d);
            territory.villages.remove(v);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- villages talk

    /** Every line the guards, villagers and mayors can say is written, and nothing extra hides past the counts. */
    @GameTest(template = "test_pad", batch = "infection")
    public static void everyVillageLineIsWritten(GameTestHelper helper) {
        JsonObject lang;
        try (Reader r = Files.newBufferedReader(resource("assets", MiddleManagement.MODID, "lang", "en_us.json"))) {
            lang = JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception ex) {
            helper.fail("can't read en_us.json: " + ex);
            return;
        }
        List<String> missing = new ArrayList<>();
        check(lang, "middlemanagement.guard.chatter.", GuardDuty.CHATTER, missing);
        check(lang, "middlemanagement.remark.", Remarks.LINES, missing);
        if (!lang.has("middlemanagement.guard.chatter") || !lang.has("middlemanagement.remark")) missing.add("the speaker formats");
        for (String key : lang.keySet()) {
            if (key.startsWith("middlemanagement.remark.") && !Remarks.LINES.containsKey(key.substring(24, key.lastIndexOf('.')))) missing.add("unused " + key);
        }
        helper.assertTrue(missing.isEmpty(), "village lines: " + String.join(", ", missing.subList(0, Math.min(10, missing.size()))));
        helper.succeed();
    }

    private static void check(JsonObject lang, String prefix, Map<String, Integer> counts, List<String> missing) {
        for (var e : counts.entrySet()) {
            for (int n = 0; n < e.getValue(); n++) if (!lang.has(prefix + e.getKey() + "." + n)) missing.add(prefix + e.getKey() + "." + n);
            if (lang.has(prefix + e.getKey() + "." + e.getValue())) missing.add("uncounted " + prefix + e.getKey() + "." + e.getValue());
        }
    }

    /** The guards' tone follows the company: friendly, watchful from Level 8, peacekeepers in the takeover, "after" once Herobrine is beaten. */
    @GameTest(template = "test_pad", batch = "infection")
    public static void guardsTalkInTheMoodsTone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TakeoverData d = TakeoverData.get(level.getServer());
        Saved saved = Saved.of(d);
        GuardEntity guard = ModEntities.GUARD.get().create(level);
        Villager villager = calm(helper, EntityType.VILLAGER, new BlockPos(3, 2, 2));
        try {
            fresh(d, 3);
            helper.assertTrue(GuardDuty.tone(level.getServer()).equals("friendly"), "friendly at first");
            fresh(d, 8);
            helper.assertTrue(GuardDuty.tone(level.getServer()).equals("watchful"), "watchful from Level 8");
            d.active = true;
            helper.assertTrue(GuardDuty.tone(level.getServer()).equals("peacekeepers"), "peacekeepers in the takeover");
            d.active = false;
            d.stalemate = true;
            helper.assertTrue(GuardDuty.tone(level.getServer()).equals("after"), "relieved once Herobrine is beaten");

            BlockPos at = helper.absolutePos(new BlockPos(1, 2, 2));
            guard.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            guard.setNoAi(true);
            level.addFreshEntity(guard);
            helper.assertTrue(GuardDuty.say(guard, villager, "friendly", "greet") != null, "a guard says hello");
            helper.assertTrue(GuardDuty.say(guard, villager, "friendly", "greet") == null, "and not again for a while");
            helper.assertTrue(GuardDuty.say(guard, villager, "friendly", "nothing") == null, "only things it has lines for");
        } finally {
            saved.restore(d);
            guard.discard();
            villager.discard();
        }
        helper.succeed();
    }

    /** Villagers and mayors remark on what's around them and what the player has done (the person's Skyrim ask). */
    @GameTest(template = "test_pad", batch = "infection")
    public static void villagersRemarkOnTheWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TakeoverData d = TakeoverData.get(level.getServer());
        TerritoryData territory = TerritoryData.get(level.getServer());
        Saved saved = Saved.of(d);
        ServerPlayer player = TestPlayers.survivor(helper);
        Villager villager = calm(helper, EntityType.VILLAGER, new BlockPos(1, 2, 1));
        Villager mayor = calm(helper, EntityType.VILLAGER, new BlockPos(3, 2, 1));
        mayor.addTag(VillageService.MAYOR_TAG);
        List<Entity> extra = new ArrayList<>();
        TerritoryData.Village home = null, freed = null;
        try {
            BlockPos p = helper.absolutePos(new BlockPos(2, 2, 3));
            player.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            fresh(d, 3);
            helper.assertTrue(keys(level, villager, player).contains("villager.outsider"), "outside the company: rumors about it");

            home = village(helper, territory, new BlockPos(2, 2, 2), "Testford");
            freed = village(helper, territory, new BlockPos(400, 2, 400), "Freeholm");
            freed.liberated = true;
            d.active = true;
            List<String> k = keys(level, villager, player);
            helper.assertTrue(k.contains("villager.peacekeepers"), "a partner village in the takeover regrets it: " + k);
            helper.assertTrue(k.contains("villager.rumor_liberated"), "and has heard another village threw the company out");
            helper.assertTrue(keys(level, mayor, player).contains("mayor.peacekeepers"), "the mayor has their own regrets");

            level.setBlock(helper.absolutePos(new BlockPos(0, 1, 0)), ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
            extra.add(calm(helper, ModEntities.GOOP_COW.get(), new BlockPos(4, 2, 4)));
            extra.add(calm(helper, ModEntities.GOOPIFIED_ZOMBIE.get(), new BlockPos(0, 2, 4)));
            player.getStats().setValue(player, Stats.ENTITY_KILLED.get(EntityType.ENDER_DRAGON), 1);
            k = keys(level, villager, player);
            for (String want : List.of("villager.goop_near", "villager.goop_animals", "villager.goopified", "villager.deed_dragon")) {
                helper.assertTrue(k.contains(want), "they notice: " + want + " in " + k);
            }

            d.active = false;
            d.stalemate = true;
            helper.assertTrue(keys(level, villager, player).contains("villager.after"), "happier under new leadership");
            helper.assertTrue(keys(level, mayor, player).contains("mayor.after"), "the mayor too");
            home.liberated = true;
            helper.assertTrue(keys(level, villager, player).contains("villager.liberated"), "a freed village talks about being free");

            Component said = Remarks.remark(level, villager, player, level.getRandom());
            helper.assertTrue(said != null, "and says something out loud");
        } finally {
            saved.restore(d);
            if (home != null) territory.villages.remove(home);
            if (freed != null) territory.villages.remove(freed);
            villager.discard();
            mayor.discard();
            extra.forEach(Entity::discard);
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static List<String> keys(ServerLevel level, LivingEntity speaker, ServerPlayer player) {
        List<String> out = new ArrayList<>();
        for (Remarks.Topic t : Remarks.topics(level, speaker, player)) out.add(t.key());
        return out;
    }
}
