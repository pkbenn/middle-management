package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.research.ResearcherEntity;
import com.middlemanagement.tracking.SignalJammerBlockEntity;
import com.middlemanagement.union.Union;
import com.middlemanagement.union.UnionService;
import com.middlemanagement.union.UplinkService;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Round 15: the Union. Its own batch, so no other test's Signal Jammer (they reach 120 blocks) is running nearby.
 */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class UnionGameTests {
    private UnionGameTests() {}

    private static ServerPlayer employee(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.getAbilities().instabuild = false;
        CareerData data = CareerService.get(player);
        data.hired = true;
        data.level = 12;
        return player;
    }

    private interface Body {
        void run(TakeoverData data) throws Exception;
    }

    /** Runs {@code body} with the takeover switched on, and puts the server's takeover back how it was. */
    private static void duringTakeover(GameTestHelper helper, Body body) throws Exception {
        TakeoverData data = TakeoverData.get(helper.getLevel().getServer());
        boolean wasActive = data.active, wasBegun = data.begun;
        long wasTicks = data.ticks;
        try {
            data.active = true;
            data.begun = true;
            body.run(data);
        } finally {
            data.active = wasActive;
            data.begun = wasBegun;
            data.ticks = wasTicks;
            data.setDirty();
        }
    }

    @GameTest(template = "test_pad", batch = "union")
    public static void pikeEmailsEveryoneOnceTheTakeoverStarts(GameTestHelper helper) throws Exception {
        TakeoverData data = TakeoverData.get(helper.getLevel().getServer());
        boolean was = data.active;
        ServerPlayer player = employee(helper);
        CareerData career = CareerService.get(player);
        try {
            data.active = false;
            UnionService.invite(player);
            helper.assertTrue(Union.mail(career) == 0, "no email before the takeover (union.openLevel is 12)");
            data.active = true;
            UnionService.invite(player);
            helper.assertTrue(Union.mail(career) == 1, "Pike's first email arrives once it starts");
            UnionService.invite(player);
            helper.assertTrue(Union.mail(career) == 1, "and only once");
        } finally {
            data.active = was;
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "union", timeoutTicks = 200)
    public static void pikeOnlyTalksUnderAJammerAndWalksYouThroughTheSteps(GameTestHelper helper) throws Exception {
        duringTakeover(helper, takeover -> {
            ServerLevel level = helper.getLevel();
            ServerPlayer player = employee(helper);
            CareerData data = CareerService.get(player);
            Union.setMail(data, 1);
            ResearcherEntity pike = helper.spawn(ModEntities.RESEARCHER.get(), new BlockPos(2, 2, 2));
            helper.assertFalse(UnionService.talk(player, pike), "no jammer: Pike talks shop and opens his research screen");
            helper.assertTrue(Union.step(data) == Union.NONE, "and nobody joins anything");

            BlockPos jam = helper.absolutePos(new BlockPos(0, 2, 0));
            level.setBlock(jam, ModBlocks.SIGNAL_JAMMER.get().defaultBlockState(), Block.UPDATE_ALL);
            SignalJammerBlockEntity jammer = (SignalJammerBlockEntity) level.getBlockEntity(jam);
            jammer.addGoop(4);
            jammer.serverTick();
            helper.assertTrue(UnionService.talk(player, pike), "under a running jammer he talks Union");
            helper.assertTrue(Union.step(data) == Union.CAMERAS && Union.member(data), "joining starts the cameras step");
            helper.assertTrue(ItemMatch.count(player, ModItems.UNION_CARD.get()) == 1, "and hands over a Union Card");

            Union.setStep(data, Union.SAMPLE);
            UnionService.talk(player, pike);
            helper.assertTrue(Union.step(data) == Union.SAMPLE, "no sample, no progress");
            player.getInventory().add(new ItemStack(ModItems.GOOP_GRASS.get()));
            player.getInventory().add(new ItemStack(ModItems.GOOP_BLOB.get(), 9));
            UnionService.talk(player, pike);
            helper.assertTrue(Union.step(data) == Union.SABOTAGE, "the sample moves you on to the Uplink");
            helper.assertTrue(Union.mail(data) == 2, "with his second email");
            helper.assertTrue(ItemMatch.count(player, ModItems.GOOP_BLOB.get()) == 0, "he keeps the sample");

            Union.setStep(data, Union.PINK_SLIP);
            player.getInventory().add(new ItemStack(ModItems.ENRICHED_GOOP_BLOCK.get()));
            UnionService.talk(player, pike);
            helper.assertTrue(Union.step(data) == Union.PYRAMID, "an Enriched Goop Block gets the slip printed");
            helper.assertTrue(ItemMatch.count(player, ModItems.PINK_SLIP.get()) == 1, "here's the Pink Slip");
            level.setBlock(jam, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "union", timeoutTicks = 200)
    public static void breakingAVillagesTerminalFreesItAndTurnsItsGuards(GameTestHelper helper) throws Exception {
        duringTakeover(helper, takeover -> {
            ServerLevel level = helper.getLevel();
            TerritoryData territory = TerritoryData.get(level.getServer());
            BlockPos bell = helper.absolutePos(new BlockPos(1, 1, 1));
            BlockPos terminal = helper.absolutePos(new BlockPos(3, 1, 3));
            ServerPlayer owner = employee(helper);
            ServerPlayer rebel = employee(helper);
            ServerPlayer bystander = employee(helper);
            CareerData data = CareerService.get(rebel);
            Union.setStep(data, Union.VILLAGE);

            TerritoryData.Village v = new TerritoryData.Village();
            v.name = "Testville";
            v.dim = level.dimension();
            v.bell = bell;
            territory.addVillage(v);
            TerritoryData.Claim c = new TerritoryData.Claim();
            c.owner = owner.getUUID();
            c.ownerName = "owner";
            c.name = "Testville";
            c.dim = level.dimension();
            c.pos = terminal;
            territory.addClaim(c);
            level.setBlock(terminal, ModBlocks.ACCESS_TERMINAL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            try {
                // A non-member can't break someone else's terminal.
                var refused = new BlockEvent.BreakEvent(level, terminal, level.getBlockState(terminal), bystander);
                NeoForge.EVENT_BUS.post(refused);
                helper.assertTrue(refused.isCanceled(), "a non-member can't break another player's terminal");

                var broken = new BlockEvent.BreakEvent(level, terminal, level.getBlockState(terminal), rebel);
                NeoForge.EVENT_BUS.post(broken);
                helper.assertFalse(broken.isCanceled(), "a Union member can");
                helper.assertTrue(v.liberated && v.hostile.contains(rebel.getUUID()), "the village is free, and remembers who did it");
                helper.assertTrue(Union.step(data) == Union.SAMPLE, "Pike's next step");

                GuardEntity guard = helper.spawn(ModEntities.GUARD.get(), new BlockPos(1, 2, 2));
                guard.assignPost(bell, 32, null);
                helper.assertFalse(guard.protects(rebel), "the village's guards turn on the rebel");
                helper.assertTrue(guard.protects(bystander), "but nobody else");
                helper.assertTrue(UnionService.shielded(level, bell.offset(20, 0, 20)), "goop grass can't take ground near a freed village");
                helper.assertFalse(UnionService.shielded(level, bell.offset(200, 0, 0)), "only near it");
                guard.discard();
            } finally {
                territory.villages.remove(v);
                territory.removeClaim(c);
                territory.setDirty();
                level.setBlock(terminal, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        });
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "union", timeoutTicks = 200)
    public static void rebelsSeenByAGuardAreWantedThereForADay(GameTestHelper helper) throws Exception {
        duringTakeover(helper, takeover -> {
            ServerLevel level = helper.getLevel();
            TowerData towers = TowerData.get(level);
            BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-20, -1, -20);
            boolean existed = towers.at(origin) != null;
            try {
                TowerData.Tower tower = existed ? towers.at(origin) : towers.register(origin, 1);
                ServerPlayer rebel = employee(helper);
                rebel.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 4.5)));
                CareerData data = CareerService.get(rebel);
                Union.setStep(data, Union.CAMERAS);
                GuardEntity guard = helper.spawn(ModEntities.GUARD.get(), new BlockPos(2, 2, 1));
                guard.assignTower(tower, 48);
                helper.assertTrue(guard.protects(rebel), "a member nobody has caught is still an employee");
                helper.assertTrue(UnionService.witnessed(level, rebel, rebel.blockPosition()), "a guard with line of sight sees you");
                UnionService.caught(rebel, data, level, rebel.blockPosition());
                helper.assertTrue(UnionService.isWanted(rebel), "caught: wanted");
                helper.assertFalse(guard.protects(rebel), "and that tower's guards shoot on sight");
                Union.clearWanted(data);
                helper.assertTrue(guard.protects(rebel), "once it blows over, they stop");
                guard.discard();
            } finally {
                if (!existed) towers.towers().remove(origin);
                towers.setDirty();
            }
        });
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "union")
    public static void aBrokenUplinkHoldsThatTowersFrontStill(GameTestHelper helper) throws Exception {
        duringTakeover(helper, takeover -> {
            ServerLevel level = helper.getLevel();
            TowerData towers = TowerData.get(level);
            BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-4000, 0, 0);
            boolean existed = towers.at(origin) != null;
            try {
                TowerData.Tower tower = existed ? towers.at(origin) : towers.register(origin, 1);
                takeover.ticks = 1200L * 20;
                tower.frontLag = 0;
                double before = TakeoverService.towerFront(takeover, tower);
                helper.assertTrue(before == TakeoverService.frontRadius(takeover), "an untouched tower moves with everyone else");
                UplinkService.broken(level, tower, null);
                helper.assertTrue(UplinkService.down(level.getServer(), tower), "breaking the Uplink takes it down for days");
                tower.frontLag = 1200L * 5;
                double after = TakeoverService.towerFront(takeover, tower);
                helper.assertTrue(after < before, "time spent down is time the front stood still: " + after + " vs " + before);
                tower.uplinkDownUntil = 0;
                tower.frontLag = 0;
            } finally {
                if (!existed) towers.towers().remove(origin);
                towers.setDirty();
            }
        });
        helper.succeed();
    }

    // ---- Batch D: the pyramid, Brian, the stalemate -----------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "union")
    public static void thePyramidHasToBeBuiltRight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos crown = helper.absolutePos(new BlockPos(3, 4, 3));
        com.middlemanagement.union.Pyramid.build(level, crown);
        helper.assertTrue(com.middlemanagement.union.Pyramid.complete(level, crown), "Pike's recipe makes a pyramid");
        level.setBlock(crown.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertFalse(com.middlemanagement.union.Pyramid.complete(level, crown), "a missing candle spoils it");
        level.setBlock(crown.east(), Blocks.REDSTONE_TORCH.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(crown.offset(2, -2, 2), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertFalse(com.middlemanagement.union.Pyramid.complete(level, crown), "so does a wrong block in the floor");
        helper.succeed();
    }

    /** Sky access: the arrival finds the arena's ground by heightmap, and the barrier ceiling would be "the ground". */
    /** Its own batch: the stalemate it causes changes how guards and cameras treat Union members in other tests. */
    @GameTest(template = "test_pad", batch = "herobrine", timeoutTicks = 200, skyAccess = true)
    public static void thePinkSlipCallsBrianAndBeatingHimStopsTheGrass(GameTestHelper helper) throws Exception {
        duringTakeover(helper, takeover -> {
            ServerLevel level = helper.getLevel();
            boolean wasStalemate = takeover.stalemate;
            int wasDefeats = takeover.brianDefeats;
            com.middlemanagement.ending.BrianEntity brian = null, rematch = null;
            try {
                takeover.stalemate = false;
                takeover.brianDefeats = 0;
                ServerPlayer player = employee(helper);
                CareerData data = CareerService.get(player);
                Union.setStep(data, Union.PYRAMID);
                Union.setMail(data, 3);
                BlockPos crown = helper.absolutePos(new BlockPos(3, 4, 3));
                BlockPos lawn = helper.absolutePos(new BlockPos(0, 1, 0));
                level.setBlock(lawn, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(lawn.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                ItemStack slip = new ItemStack(ModItems.PINK_SLIP.get());
                helper.assertTrue(UnionService.summon(player, level, crown, slip) != null, "no pyramid, no Brian");
                com.middlemanagement.union.Pyramid.build(level, crown);
                helper.assertTrue(UnionService.summon(player, level, crown, slip) == null, "the slip on the crown calls him");
                helper.assertTrue(slip.isEmpty(), "and is used up");
                var found = level.getEntitiesOfClass(com.middlemanagement.ending.BrianEntity.class, new net.minecraft.world.phys.AABB(crown).inflate(4));
                helper.assertTrue(found.size() == 1, "Brian is here");
                brian = found.get(0);
                helper.assertTrue(brian.getMaxHealth() == com.middlemanagement.ending.BrianEntity.BASE_HEALTH, "1000 health: " + brian.getMaxHealth());
                helper.assertFalse(com.middlemanagement.goop.GoopBlock.canDigest(brian), "goop blocks don't digest him");
                helper.assertTrue(UnionService.summon(player, level, crown, new ItemStack(ModItems.PINK_SLIP.get())) != null, "one Brian at a time");

                helper.assertTrue(brian.arriving() && brian.form() == com.middlemanagement.ending.BrianEntity.BRIAN, "he arrives as Brian, in the suit");
                float before = brian.getHealth();
                brian.hurt(level.damageSources().playerAttack(player), 50F);
                helper.assertTrue(brian.getHealth() == before, "and can't be hurt while he's arriving");
                brian.finishArrival(level);
                helper.assertTrue(brian.herobrine() && !brian.arriving(), "then the suit comes off");
                helper.assertTrue(brian.bossName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                        && t.getKey().equals("entity.middlemanagement.brian.revealed"), "the boss bar says Herobrine for the whole fight");
                helper.assertTrue(brian.getName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents n
                        && n.getKey().equals("entity.middlemanagement.brian.revealed"), "and so does his name (death messages)");
                helper.assertTrue(level.getBlockState(lawn).is(ModBlocks.GOOP_GRASS.get()), "the arena's ground is all goop grass now");
                helper.assertTrue(brian.shelled() && brian.shell() == brian.shellMax() && brian.coresAlive(level) == 4,
                        "his goop shell is up, fed by four cores");

                brian.setHealth(brian.getMaxHealth() / 2 - 1);
                brian.tick();
                helper.assertTrue(brian.phaseTwo(), "at half health the goop in him shows");
                var thrall = ModEntities.GOOP_THRALL.get().create(level);
                thrall.moveTo(brian.getX() + 1.5, brian.getY(), brian.getZ(), 0, 0);
                thrall.addTag(com.middlemanagement.ending.BrianEntity.THRALL_TAG);
                level.addFreshEntity(thrall);
                float hurtHp = brian.getHealth();
                helper.assertTrue(brian.absorbThralls(level) == 1 && thrall.isRemoved(), "his thralls near him go back into him");
                helper.assertTrue(brian.getHealth() > hurtHp, "and heal him");

                brian.fighters().add(player.getUUID());
                long creditsBefore = data.credits;
                brian.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                helper.assertTrue(brian.isDeadOrDying(), "he can be beaten");
                helper.assertTrue(takeover.stalemate && !takeover.active && takeover.brianDefeats == 1, "beating him stops the takeover for good");
                helper.assertTrue(Union.step(data) == Union.DONE && Union.mail(data) == Union.MAILS, "the fighter is done, with one last email");
                helper.assertTrue(ItemMatch.count(player, ModItems.WORLD_SEED.get()) == 1, "and a World Seed");
                helper.assertTrue(ItemMatch.count(player, ModItems.GOOP_SHARD.get()) == 1, "and a Goop Shard");
                helper.assertTrue(data.credits - creditsBefore == UnionService.herobrinePay(), "and hazard pay: five top-level tasks");
                helper.assertTrue(Union.board(data), "and the board's memo");
                helper.assertTrue(brian.coresAlive(level) == 0, "his cores go with him");
                brian.discard();
                helper.assertTrue(UnionService.summon(player, level, crown, new ItemStack(ModItems.PINK_SLIP.get())) == null,
                        "a new Pink Slip calls him back for a rematch");
                var again = level.getEntitiesOfClass(com.middlemanagement.ending.BrianEntity.class, new net.minecraft.world.phys.AABB(crown).inflate(4));
                helper.assertTrue(again.size() == 1 && again.get(0).rematch(), "and he knows it's a rematch");
                rematch = again.get(0);
            } finally {
                if (rematch != null && !rematch.isRemoved()) rematch.discard();
                if (brian != null && !brian.isRemoved()) brian.discard();
                takeover.stalemate = wasStalemate;
                takeover.brianDefeats = wasDefeats;
            }
        });
        helper.succeed();
    }

    /** Sky access: the test frame's barrier ceiling would otherwise be "the surface". */
    @GameTest(template = "test_pad", batch = "union", skyAccess = true)
    public static void theWorldSeedTurnsGoopGrassBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int placed = 0;
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                level.setBlock(helper.absolutePos(new BlockPos(x, 1, z)), ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
                placed++;
            }
        }
        int n = com.middlemanagement.union.WorldSeedItem.restore(level, helper.absolutePos(new BlockPos(2, 2, 2)), 4);
        helper.assertTrue(n >= placed, "every goop grass block nearby came back: " + n + " of " + placed);
        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(2, 1, 2))).is(Blocks.GRASS_BLOCK), "as grass");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "union")
    public static void livingGoopOnlyGoesAfterRebelsAndOutsiders(GameTestHelper helper) {
        ServerPlayer player = employee(helper);
        CareerData data = CareerService.get(player);
        int was = Union.step(data);
        try {
            Union.setStep(data, Union.NONE);
            helper.assertFalse(com.middlemanagement.ending.LivingGoopEntity.hostileTo(data), "an employee in good standing is left alone");
            Union.setStep(data, Union.CAMERAS);
            helper.assertTrue(com.middlemanagement.ending.LivingGoopEntity.hostileTo(data), "a Union member is hunted");
            Union.setStep(data, Union.NONE);
            data.hired = false;
            helper.assertTrue(com.middlemanagement.ending.LivingGoopEntity.hostileTo(data), "so is anyone the company never hired");
        } finally {
            data.hired = true;
            Union.setStep(data, was);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "union", timeoutTicks = 100)
    public static void livingGoopGetsUpOutOfGoopGrassAndSplits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos grass = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos dirt = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(grass, ModBlocks.GOOP_GRASS.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(dirt, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        for (BlockPos p : new BlockPos[]{grass, dirt}) {
            level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(p.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.assertTrue(com.middlemanagement.ending.LivingGoopSpawner.spawnAt(level, dirt.above(), 2) == null, "nothing gets up out of plain dirt");
        var goop = com.middlemanagement.ending.LivingGoopSpawner.spawnAt(level, grass.above(), 2);
        helper.assertTrue(goop != null && goop.getSize() == 2, "living goop gets up out of goop grass");
        helper.assertFalse(com.middlemanagement.goop.GoopBlock.canDigest(goop), "goop blocks don't digest it");
        goop.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        helper.runAfterDelay(30, () -> {
            var kids = level.getEntitiesOfClass(com.middlemanagement.ending.LivingGoopEntity.class, new net.minecraft.world.phys.AABB(grass).inflate(4));
            long small = kids.stream().filter(k -> k.getSize() == 1).count();
            helper.assertTrue(small >= 2, "killed, it splits into smaller living goop like a slime: " + small);
            kids.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "test_pad", batch = "union", timeoutTicks = 320)
    public static void brianLeavesWhenNobodyIsLeftToFight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.middlemanagement.ending.BrianEntity brian = ModEntities.BRIAN.get().create(level);
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        brian.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        brian.setup(at, 1);
        level.addFreshEntity(brian);
        // He always finishes arriving (5 s), then gives up after 5 s with nobody to fight.
        helper.runAfterDelay(260, () -> {
            helper.assertTrue(brian.herobrine(), "he finished arriving first");
            helper.assertTrue(brian.isRemoved(), "with nobody in his arena he leaves");
            helper.succeed();
        });
    }
}
