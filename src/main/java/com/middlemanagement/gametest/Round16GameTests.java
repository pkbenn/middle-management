package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.ending.BrianEntity;
import com.middlemanagement.ending.GoopBoltEntity;
import com.middlemanagement.ending.GoopCoreEntity;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.gear.ArmorStationBlockEntity;
import com.middlemanagement.machine.GoopPortalBlockEntity;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.union.Union;
import com.middlemanagement.union.UnionService;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Round 16: the harder Herobrine, his shards, the Goop Portal, power and goop from every side, and the good ending. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round16GameTests {
    private Round16GameTests() {}

    /** Herobrine with the suit already off, standing still (no AI), his arena centered where he stands. */
    private static BrianEntity herobrine(GameTestHelper helper, BlockPos rel) {
        ServerLevel level = helper.getLevel();
        BrianEntity b = ModEntities.BRIAN.get().create(level);
        BlockPos at = helper.absolutePos(rel);
        b.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        b.setup(at, 1);
        b.setNoAi(true);
        level.addFreshEntity(b);
        b.finishArrival(level, false);
        return b;
    }

    private static ServerPlayer survivor(GameTestHelper helper, List<ServerPlayer> made, BlockPos rel) {
        ServerPlayer p = TestPlayers.survivor(helper);
        BlockPos at = helper.absolutePos(rel);
        p.teleportTo(helper.getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        made.add(p);
        return p;
    }

    private static void cleanUp(GameTestHelper helper, List<ServerPlayer> made, BrianEntity... bosses) {
        for (BrianEntity b : bosses) if (b != null && !b.isRemoved()) b.discard();
        for (ServerPlayer p : made) helper.getLevel().getServer().getPlayerList().remove(p);
    }

    // ---- the shell and the cores -----------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round16")
    public static void herobrinesShellNeedsHisCoresBrokenFirst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ServerPlayer> made = new ArrayList<>();
        BrianEntity b = herobrine(helper, new BlockPos(2, 1, 2));
        try {
            helper.assertTrue(b.shelled() && b.shell() == b.shellMax() && b.coresAlive(level) == BrianEntity.CORES,
                    "the shell comes up with four cores: " + b.shell() + "/" + b.shellMax() + ", cores " + b.coresAlive(level));
            ServerPlayer a = survivor(helper, made, new BlockPos(0, 1, 0));
            ServerPlayer c = survivor(helper, made, new BlockPos(4, 1, 0));
            float hp = b.getHealth();
            helper.assertTrue(b.hurt(level.damageSources().playerAttack(a), 100_000F), "a hit lands on the shell");
            helper.assertTrue(Math.abs(b.shell() - (b.shellMax() - BrianEntity.HIT_CAP)) < 0.01F && b.getHealth() == hp,
                    "a one-shot weapon only takes the cap off his shell, and none off his health: " + b.shell());
            helper.assertFalse(b.hurt(level.damageSources().playerAttack(a), 100_000F), "and the same attacker can't hit again right away");

            b.tendShell(level);
            helper.assertTrue(b.shell() == b.shellMax(), "standing cores regrow the shell: " + b.shell());

            GoopCoreEntity core = b.coreEntities(level).get(0);
            helper.assertTrue(core.health() == b.coreHealth(), "a core starts at full health: " + core.health());
            core.hurt(level.damageSources().playerAttack(a), 100_000F);
            helper.assertTrue(core.health() == b.coreHealth() - GoopCoreEntity.HIT_CAP, "cores have a hit cap too: " + core.health());
            helper.assertFalse(core.hurt(level.damageSources().mobAttack(b), 50F), "only players can hurt a core");
            for (GoopCoreEntity each : b.coreEntities(level)) each.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(b.coresAlive(level) == 0, "cores can be broken");

            b.hurt(level.damageSources().playerAttack(c), 100_000F);
            float left = b.shell();
            b.tendShell(level);
            helper.assertTrue(b.shell() == left, "with no cores the shell stops growing back");

            b.setShell(0);
            helper.assertFalse(b.shelled(), "a broken shell");
            ServerPlayer d = survivor(helper, made, new BlockPos(0, 1, 4));
            b.hurt(level.damageSources().playerAttack(d), 100_000F);
            float lost = hp - b.getHealth();
            helper.assertTrue(lost > 0 && lost <= BrianEntity.HIT_CAP, "lets hits through to his health, still capped: " + lost);
        } finally {
            cleanUp(helper, made, b);
        }
        java.util.UUID id = b.getUUID();
        helper.assertTrue(level.getEntitiesOfClass(GoopCoreEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(2, 1, 2))).inflate(40),
                c -> id.equals(c.owner())).isEmpty(), "his cores leave with him");
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round16")
    public static void halfHealthBringsNewCoresAndAFullShell(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ServerPlayer> made = new ArrayList<>();
        BrianEntity b = herobrine(helper, new BlockPos(2, 1, 2));
        try {
            for (GoopCoreEntity each : b.coreEntities(level)) each.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            b.setShell(0);
            b.enterPhaseTwo(level, false);
            helper.assertTrue(b.phaseTwo() && b.coresAlive(level) == BrianEntity.CORES && b.shell() == b.shellMax(),
                    "phase two: four new cores and a full shell");
        } finally {
            cleanUp(helper, made, b);
        }
        helper.succeed();
    }

    // ---- what he throws ---------------------------------------------------------------------------------------------

    private static ItemStack enchanted(GameTestHelper helper, net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        var protection = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
        stack.enchant(protection, 4);
        return stack;
    }

    private static void suitUp(GameTestHelper helper, ServerPlayer p) {
        p.setItemSlot(EquipmentSlot.HEAD, enchanted(helper, Items.NETHERITE_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST, enchanted(helper, Items.NETHERITE_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS, enchanted(helper, Items.NETHERITE_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET, enchanted(helper, Items.NETHERITE_BOOTS));
        // Worn armor only counts once the wearer ticks, and mock players never do: apply its points by hand.
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            p.getItemBySlot(slot).forEachModifier(slot, (attribute, modifier) -> {
                var instance = p.getAttribute(attribute);
                if (instance != null) instance.addOrUpdateTransientModifier(modifier);
            });
        }
    }

    private static float take(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source, float amount) {
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        p.hurt(source, amount);
        return p.getMaxHealth() - p.getHealth();
    }

    @GameTest(template = "test_pad", batch = "round16")
    public static void phaseTwoGoopIgnoresArmorButIsCapped(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ServerPlayer> made = new ArrayList<>();
        BrianEntity b = herobrine(helper, new BlockPos(2, 1, 2));
        try {
            ServerPlayer p = survivor(helper, made, new BlockPos(0, 1, 0));
            suitUp(helper, p);
            float armored = take(p, level.damageSources().mobAttack(b), BrianEntity.RUIN_CAP);
            float ruined = take(p, ModDamageTypes.goopRuin(level, b, b), BrianEntity.RUIN_CAP);
            helper.assertTrue(armored < 1.0F, "full netherite with Protection IV shrugs off a normal hit that size: " + armored + " (armor " + p.getArmorValue() + ")");
            helper.assertTrue(Math.abs(ruined - BrianEntity.RUIN_CAP) < 0.01F, "phase two goop goes straight through it: " + ruined);
            helper.assertTrue(BrianEntity.RUIN_CAP <= 3.0F, "and is never more than a heart and a half a hit (0.7.1: halved after a playtest)");

            // Phase one: his hardest hit (the beam) leaves an unarmored player standing.
            ServerPlayer bare = survivor(helper, made, new BlockPos(2, 1, 4));
            bare.setHealth(bare.getMaxHealth());
            bare.invulnerableTime = 0;
            int hit = b.fireBeam(level, bare.position().add(0, 1, 0));
            helper.assertTrue(hit == 1 && bare.isAlive() && bare.getHealth() < bare.getMaxHealth(),
                    "the beam hurts, but doesn't one-shot a bare player: " + bare.getHealth());
        } finally {
            cleanUp(helper, made, b);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round16")
    public static void blocksStopHisGoop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ServerPlayer> made = new ArrayList<>();
        BrianEntity b = herobrine(helper, new BlockPos(0, 2, 2));
        BlockPos wallLow = helper.absolutePos(new BlockPos(2, 2, 2)), wallHigh = wallLow.above();
        try {
            b.enterPhaseTwo(level, false);
            ServerPlayer p = survivor(helper, made, new BlockPos(4, 2, 2));
            // Test pads put their stone floor at y = 1 in test coordinates, so everyone stands at y = 2.
            // The beam, behind a wall and in the open.
            level.setBlock(wallLow, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(wallHigh, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            helper.assertTrue(b.fireBeam(level, p.position().add(0, 1, 0)) == 0 && p.getHealth() == p.getMaxHealth(),
                    "the beam stops at the wall");
            level.setBlock(wallLow, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(wallHigh, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            p.invulnerableTime = 0;
            helper.assertTrue(b.fireBeam(level, p.position().add(0, 1, 0)) == 1, "and hits in the open");

            // A glob splashing on the far side of a wall.
            Vec3 splash = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2)));
            level.setBlock(helper.absolutePos(new BlockPos(3, 2, 2)), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(helper.absolutePos(new BlockPos(3, 3, 2)), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            GoopBoltEntity glob = new GoopBoltEntity(level, b, BrianEntity.RUIN_CAP, GoopBoltEntity.GLOB, true);
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            glob.splash(level, splash);
            helper.assertTrue(p.getHealth() == p.getMaxHealth(), "a splash behind cover misses");
            level.setBlock(helper.absolutePos(new BlockPos(3, 2, 2)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(helper.absolutePos(new BlockPos(3, 3, 2)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            p.invulnerableTime = 0;
            int splashed = glob.splash(level, splash);
            Vec3 body = p.position().add(0, p.getBbHeight() * 0.5, 0);
            var clip = level.clip(new net.minecraft.world.level.ClipContext(splash.add(0, 0.1, 0), body,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, glob));
            helper.assertTrue(splashed == 1 && p.getHealth() < p.getMaxHealth(), "an open one doesn't: hit " + splashed
                    + ", health " + p.getHealth() + ", clip " + clip.getType() + " at " + helper.relativeVec(clip.getLocation()));
            glob.discard();

            // Rain from under a roof starts below the roof, not inside it.
            BlockPos roof = helper.absolutePos(new BlockPos(4, 5, 2));
            level.setBlock(roof, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            GoopBoltEntity drop = b.rain(level, p);
            helper.assertTrue(drop.getY() < roof.getY() || Math.abs(drop.getX() - p.getX()) > 0.6 || Math.abs(drop.getZ() - p.getZ()) > 0.6,
                    "a glob dropped on someone under a roof starts under the roof: y " + drop.getY());
            drop.discard();
            level.setBlock(roof, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

            // A lobbed glob is aimed to come down where its target is.
            GoopBoltEntity lob = b.lobGlob(level, p);
            helper.assertTrue(lob.getDeltaMovement().y > 0 && lob.getDeltaMovement().x > 0, "a glob is thrown up and toward the target");
            lob.discard();
        } finally {
            cleanUp(helper, made, b);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round16")
    public static void theUndertowGroundsFliersAndLetsGo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ServerPlayer> made = new ArrayList<>();
        BrianEntity b = herobrine(helper, new BlockPos(2, 1, 2));
        try {
            ServerPlayer p = survivor(helper, made, new BlockPos(0, 1, 0));
            AttributeInstance flight = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
            var wings = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "test_wings");
            flight.addTransientModifier(new AttributeModifier(wings, 1.0, AttributeModifier.Operation.ADD_VALUE));
            helper.assertTrue(p.mayFly(), "a flier");
            b.ground(level, p);
            helper.assertFalse(p.mayFly(), "the undertow takes flight away: " + flight.getValue());
            b.endUndertow(level.getServer());
            helper.assertTrue(p.mayFly(), "and gives it back after");
            flight.removeModifier(wings);
        } finally {
            cleanUp(helper, made, b);
        }
        helper.succeed();
    }

    // ---- the shard ----------------------------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round16")
    public static void goopShardsCantBeDestroyed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack stack = new ItemStack(ModItems.GOOP_SHARD.get());
        helper.assertTrue(stack.has(DataComponents.FIRE_RESISTANT), "fire and lava can't burn a shard");
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ItemEntity item = new ItemEntity(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, stack);
        level.addFreshEntity(item);
        item.tick();
        helper.assertTrue(item.isInvulnerable(), "a dropped shard can't be hurt");
        item.hurt(level.damageSources().explosion(null, null), 1000F);
        item.hurt(level.damageSources().cactus(), 1000F);
        helper.assertFalse(item.isRemoved(), "explosions and cactus don't destroy it");
        item.setPos(item.getX(), level.getMinBuildHeight() - 20, item.getZ());
        item.tick();
        helper.assertTrue(!item.isRemoved() && item.getY() >= level.getMinBuildHeight(), "and it floats instead of falling out of the world: " + item.getY());
        item.discard();
        helper.succeed();
    }

    // ---- the portal and every side --------------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round16")
    public static void theGoopPortalPowersEverySideUpToItsDailyLimit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos portal = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(portal, ModBlocks.GOOP_PORTAL.get().defaultBlockState(), Block.UPDATE_ALL);
        GoopPortalBlockEntity be = (GoopPortalBlockEntity) level.getBlockEntity(portal);
        for (Direction d : Direction.values()) {
            IEnergyStorage side = level.getCapability(Capabilities.EnergyStorage.BLOCK, portal, d);
            helper.assertTrue(side != null && side.canExtract() && !side.canReceive(), "power comes out of the " + d + " side");
        }
        IEnergyStorage up = level.getCapability(Capabilities.EnergyStorage.BLOCK, portal, Direction.UP);
        long before = be.used();
        helper.assertTrue(up.extractEnergy(1000, false) == 1000 && be.used() - before == 1000, "pulled power counts toward today");

        // It pushes on its own into a machine next to it.
        BlockPos synth = portal.east();
        level.setBlock(synth, ModBlocks.SYNTHESIZER.get().defaultBlockState(), Block.UPDATE_ALL);
        IEnergyStorage machine = level.getCapability(Capabilities.EnergyStorage.BLOCK, synth, Direction.WEST);
        int had = machine.getEnergyStored();
        be.serverTick();
        helper.assertTrue(machine.getEnergyStored() > had, "and pushes power into a machine beside it");

        be.markUsed(1_000_000_000_000L);
        helper.assertTrue(GoopPortalBlockEntity.quota() == 0 && be.left() == Long.MAX_VALUE && up.extractEnergy(1000, false) == 1000,
                "by default it's endless: a trillion FE out and it still gives");
        level.setBlock(synth, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(portal, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeed();
    }

    @GameTest(template = "test_pad", batch = "round16")
    public static void pipesFillTheArmorStationFromAnySide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(pos, ModBlocks.ARMOR_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
        ArmorStationBlockEntity station = (ArmorStationBlockEntity) level.getBlockEntity(pos);
        for (Direction d : Direction.values()) {
            helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, pos, d) != null, "a pipe connects on the " + d + " side");
        }
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.NORTH);
        int before = station.tank();
        int took = tank.fill(new FluidStack(com.middlemanagement.goop.GoopFluids.GOOP.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(took == 1000 && station.tank() > before, "Liquid Goop pours into the suit tank: took " + took + ", tank " + station.tank());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeed();
    }

    // ---- the handbook opens as you go --------------------------------------------------------------------------------

    @GameTest(template = "test_pad", batch = "round16")
    public static void handbookEntriesOpenAsYouGo(GameTestHelper helper) {
        ServerPlayer p = TestPlayers.mock(helper);
        CareerData d = CareerService.get(p);
        d.hired = true;
        d.level = 3;
        helper.assertTrue(com.middlemanagement.career.HandbookUnlocks.test(d, "level:3"), "your own level is open");
        helper.assertFalse(com.middlemanagement.career.HandbookUnlocks.test(d, "level:4"), "the next one isn't");
        helper.assertTrue(com.middlemanagement.career.HandbookUnlocks.test(d, "level:9|hired"), "any group will do");
        helper.assertFalse(com.middlemanagement.career.HandbookUnlocks.test(d, "hired,level:9"), "but every part of one group counts");
        helper.assertFalse(com.middlemanagement.career.HandbookUnlocks.test(d, "item:goop_shard"), "nothing held yet");
        p.getInventory().add(new ItemStack(ModItems.GOOP_SHARD.get()));
        helper.assertTrue(com.middlemanagement.career.Discoveries.scan(p), "holding a shard is a discovery");
        helper.assertFalse(com.middlemanagement.career.Discoveries.scan(p), "once");
        p.getInventory().clearContent();
        helper.assertTrue(com.middlemanagement.career.HandbookUnlocks.test(d, "item:goop_shard")
                && com.middlemanagement.career.HandbookUnlocks.test(d, "item:middlemanagement:goop_shard"), "and stays open after you put it away");
        helper.assertFalse(com.middlemanagement.career.HandbookUnlocks.test(d, "union:1"), "Union pages stay shut for outsiders");
        d.level = 8;
        helper.assertFalse(com.middlemanagement.union.Union.late(d, 9), "the Founder's letters are only late once he's gone");
        com.middlemanagement.union.Union.setBoard(d);
        helper.assertTrue(com.middlemanagement.union.Union.late(d, 9) && !com.middlemanagement.union.Union.late(d, 8)
                && !com.middlemanagement.union.Union.late(d, 13), "after that, the ones still to come are marked");
        d.extras.remove("union");
        d.level = 3;
        helper.assertFalse(com.middlemanagement.career.HandbookUnlocks.test(d, "mail:1"), "nothing from Pike before the takeover");
        com.middlemanagement.union.Union.setMail(d, 1);
        helper.assertTrue(com.middlemanagement.career.HandbookUnlocks.test(d, "mail:1"), "his first email opens the regional lawn page");
        Union.setStep(d, Union.CAMERAS);
        helper.assertTrue(com.middlemanagement.career.HandbookUnlocks.test(d, "union:1"), "and open for members");
        Union.setStep(d, Union.NONE);
        var hint = com.middlemanagement.career.HandbookUnlocks.hint(d, "level:7");
        helper.assertTrue(hint.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals("middlemanagement.handbook.locked.level"), "a locked entry says which level opens it");
        helper.succeed();
    }

    private static final java.util.regex.Pattern NEED = java.util.regex.Pattern.compile("always|hired|board|won|level:([1-9]|1[0-2])|mail:1|union:[1-7]|item:([a-z_]+)");

    /** Every handbook entry (but the cover) sits behind an unlock, and every unlock names something real. */
    @GameTest(template = "test_pad", batch = "round16")
    public static void everyHandbookEntryHasAWorkingUnlock(GameTestHelper helper) throws Exception {
        var file = net.neoforged.fml.ModList.get().getModFileById(MiddleManagement.MODID).getFile();
        java.nio.file.Path dir = file.findResource("assets", MiddleManagement.MODID, "guides", MiddleManagement.MODID, "handbook");
        java.util.regex.Pattern unlock = java.util.regex.Pattern.compile("<Unlock when=\"([^\"]*)\"");
        int pages = 0;
        try (var files = java.nio.file.Files.list(dir)) {
            for (java.nio.file.Path page : (Iterable<java.nio.file.Path>) files::iterator) {
                String name = page.getFileName().toString();
                if (!name.endsWith(".md")) continue;
                pages++;
                String text = java.nio.file.Files.readString(page);
                var m = unlock.matcher(text);
                boolean any = false;
                while (m.find()) {
                    any = true;
                    for (String group : m.group(1).split("\\|")) {
                        for (String need : group.split(",")) {
                            var n = NEED.matcher(need.trim());
                            helper.assertTrue(n.matches(), name + ": unknown unlock \"" + need + "\"");
                            if (n.group(2) != null) {
                                helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(
                                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, n.group(2))),
                                        name + ": no such item " + n.group(2));
                            }
                        }
                    }
                }
                helper.assertTrue(any || name.equals("index.md"), name + " isn't behind an unlock");
                helper.assertTrue(text.split("<Unlock", -1).length == text.split("</Unlock>", -1).length, name + ": an <Unlock> isn't closed");
            }
        }
        helper.assertTrue(pages > 60, "found the handbook: " + pages + " pages");
        helper.succeed();
    }

    // ---- the ending ---------------------------------------------------------------------------------------------------

    /** Its own batch: it sets the stalemate, which changes how guards and cameras treat everyone in other tests. */
    @GameTest(template = "test_pad", batch = "herobrine_end", timeoutTicks = 100)
    public static void afterHerobrinePikeRunsTheCompanyAndRematchesPayShards(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TakeoverData takeover = TakeoverData.get(level.getServer());
        boolean wasStalemate = takeover.stalemate, wasActive = takeover.active, wasBegun = takeover.begun;
        int wasDefeats = takeover.brianDefeats;
        TerritoryData territory = TerritoryData.get(level.getServer());
        TerritoryData.Village v = new TerritoryData.Village();
        List<ServerPlayer> made = new ArrayList<>();
        BrianEntity first = null, second = null;
        var pike = ModEntities.RESEARCHER.get().create(level);
        try {
            takeover.stalemate = false;
            takeover.active = true;
            takeover.begun = true;
            ServerPlayer rebel = survivor(helper, made, new BlockPos(0, 1, 0));
            // Creative-flagged, so not in the fight: an employee who stayed at their desk.
            ServerPlayer clerk = TestPlayers.mock(helper);
            clerk.getAbilities().instabuild = false;
            CareerData r = CareerService.get(rebel), k = CareerService.get(clerk);
            r.hired = k.hired = true;
            r.level = k.level = 12;
            Union.setStep(r, Union.PYRAMID);
            Union.setWanted(r, Long.MAX_VALUE, new long[] {1L});
            v.name = "Pardonville";
            v.dim = level.dimension();
            v.bell = helper.absolutePos(new BlockPos(1, 1, 1));
            v.liberated = true;
            v.hostile.add(rebel.getUUID());
            territory.addVillage(v);

            first = herobrine(helper, new BlockPos(2, 1, 2));
            first.fighters().add(rebel.getUUID());
            long credits = r.credits;
            first.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(takeover.stalemate && !takeover.active, "the takeover stops");
            helper.assertTrue(shardsDropped(level, first) == 1, "one shard drops for the fight");
            helper.assertTrue(ItemMatch.count(rebel, ModItems.WORLD_SEED.get()) == 1
                    && ItemMatch.count(rebel, ModItems.ENRICHED_GOOP_BLOCK.get()) == UnionService.SEVERANCE_ENRICHED_BLOCKS,
                    "the fighter gets a World Seed and severance");
            helper.assertTrue(r.credits - credits == UnionService.herobrinePay(), "and five top-level tasks of hazard pay");
            helper.assertTrue(Union.board(r) && Union.board(k), "everyone on staff gets the board's memo");
            helper.assertFalse(Union.wanted(r, 0), "the rebel is pardoned");
            helper.assertTrue(v.hostile.isEmpty(), "and the village forgives");
            var guard = ModEntities.GUARD.get().create(level);
            guard.assignPost(v.bell, 32, null);
            helper.assertFalse(UnionService.huntedBy(guard, rebel), "its guards stand down");
            guard.discard();

            // Pike prints rematch slips now: hand him an Enriched Goop Block.
            pike.moveTo(helper.absolutePos(new BlockPos(3, 1, 0)), 0, 0);
            level.addFreshEntity(pike);
            clerk.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ENRICHED_GOOP_BLOCK.get()));
            helper.assertTrue(UnionService.talk(clerk, pike), "Pike takes the block");
            helper.assertTrue(ItemMatch.count(clerk, ModItems.ENRICHED_GOOP_BLOCK.get()) == 0 && ItemMatch.count(clerk, ModItems.PINK_SLIP.get()) == 1,
                    "and prints a Pink Slip for it, no jammer or Union needed");
            clerk.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertFalse(UnionService.talk(clerk, pike), "with empty hands he just talks research");

            // A rematch: another shard and more pay, but severance only comes once.
            first.discard();
            second = herobrine(helper, new BlockPos(2, 1, 2));
            second.fighters().add(rebel.getUUID());
            credits = r.credits;
            second.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(shardsDropped(level, second) == 1, "a second shard, one per fight");
            helper.assertTrue(ItemMatch.count(rebel, ModItems.WORLD_SEED.get()) == 1
                    && ItemMatch.count(rebel, ModItems.ENRICHED_GOOP_BLOCK.get()) == UnionService.SEVERANCE_ENRICHED_BLOCKS, "no second severance");
            helper.assertTrue(r.credits - credits == UnionService.herobrinePay() && Union.wins(r) == 2, "but the pay again");
            helper.assertTrue(takeover.brianDefeats == wasDefeats + 2, "both defeats counted");
        } finally {
            cleanUp(helper, made, first, second);
            if (!pike.isRemoved()) pike.discard();
            territory.villages.remove(v);
            territory.setDirty();
            takeover.stalemate = wasStalemate;
            takeover.active = wasActive;
            takeover.begun = wasBegun;
            takeover.brianDefeats = wasDefeats;
            takeover.setDirty();
        }
        helper.succeed();
    }

    /** Goop Shards lying where Herobrine fell (one per fight); picks them up so the next count starts clean. */
    static int shardsDropped(ServerLevel level, net.minecraft.world.entity.Entity where) {
        int n = 0;
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, where.getBoundingBox().inflate(6),
                e -> e.getItem().is(ModItems.GOOP_SHARD.get()))) {
            n += item.getItem().getCount();
            item.discard();
        }
        return n;
    }
}
