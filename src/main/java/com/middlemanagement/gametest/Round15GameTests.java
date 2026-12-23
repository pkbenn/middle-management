package com.middlemanagement.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.gear.AlloyGearEvents;
import com.middlemanagement.gear.AlloyRifleItem;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.LaserBolt;
import com.middlemanagement.goop.GoopAppetite;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Round 15: goop appetite, lowercase goop, alloy gear, the Union, Brian. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class Round15GameTests {
    private Round15GameTests() {}

    // ---- Goop appetite -------------------------------------------------------------------------------------------

    @GameTest(template = "test_pad")
    public static void enrichedGoopBlocksRunOnPowerPastTheirHour(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, ModBlocks.ENRICHED_GOOP_BLOCK.get());
        BlockPos pos = helper.absolutePos(at);
        double free = GoopAppetite.capacity();
        helper.assertTrue(GoopAppetite.digest(helper.getLevel(), pos, free) == free, "the first hour's worth is free");
        double slow = GoopAppetite.digest(helper.getLevel(), pos, 900);
        helper.assertTrue(Math.abs(slow - 900 * GoopAppetite.UNPOWERED) < 1, "past it, no cable pays half: " + slow);
        // The cable goes to the block next door.
        BlockPos beside = pos.east();
        helper.getLevel().setBlockAndUpdate(beside, ModBlocks.ENRICHED_GOOP_BLOCK.get().defaultBlockState());
        var port = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, beside, net.minecraft.core.Direction.UP);
        helper.assertTrue(port != null && port.receiveEnergy(300_000, false) == 300_000, "takes power");
        helper.assertTrue(GoopAppetite.digest(helper.getLevel(), pos, 900) == 900, "with power it pays in full");
        int used = 300_000 - port.getEnergyStored();
        helper.assertTrue(used > 190_000 && used <= 200_000, "100 goop at 2000 FE each: " + used);
        helper.getLevel().setBlockAndUpdate(beside, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        GoopAppetite.forget(helper.getLevel(), pos);
        helper.assertTrue(GoopAppetite.appetite(helper.getLevel(), pos) == 1, "still hungry");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void goopBlocksGetFull(GameTestHelper helper) {
        double cap = GoopAppetite.capacity();
        helper.assertTrue(Math.abs(cap - 256 * 9) < 1e-6, "a block pays four stacks of goop an hour: " + cap + " blobs");
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        GoopAppetite.forget(helper.getLevel(), pos);
        helper.assertTrue(GoopAppetite.digest(helper.getLevel(), pos, 6) == 6, "a zombie on a hungry block pays in full");
        // Stuff it: a firehose of 1,000 goop pays only what fits.
        double paid = GoopAppetite.digest(helper.getLevel(), pos, 9000);
        helper.assertTrue(Math.abs(paid - (cap - 6)) < 1e-6, "it pays up to an hour's worth, then keeps the rest: " + paid);
        helper.assertTrue(GoopAppetite.digest(helper.getLevel(), pos, 6) < 0.1, "a full block pays nothing more right now");
        helper.assertTrue(GoopAppetite.appetite(helper.getLevel(), pos) < 0.001, "the overlay shows it full");
        // Breaking it empties it.
        GoopAppetite.forget(helper.getLevel(), pos);
        helper.assertTrue(GoopAppetite.appetite(helper.getLevel(), pos) == 1, "a replaced block starts hungry");
        helper.assertTrue(GoopAppetite.digest(helper.getLevel(), pos, 6) == 6, "and pays in full again");
        GoopAppetite.forget(helper.getLevel(), pos);
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 60)
    public static void breakingAGoopBlockEmptiesIt(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.GOOP_BLOCK.get());
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        GoopAppetite.digest(helper.getLevel(), pos, 100_000);
        helper.assertTrue(GoopAppetite.appetite(helper.getLevel(), pos) < 0.001, "stuffed");
        helper.getLevel().destroyBlock(pos, false);
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.GOOP_BLOCK.get());
        helper.assertTrue(GoopAppetite.appetite(helper.getLevel(), pos) == 1, "broken and replaced, it's empty again");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 60)
    public static void aStuffedGoopBlockPaysLess(GameTestHelper helper) {
        // One goop block in a stone pen; stuff it, then drop a zombie in.
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 2; z++) {
                boolean edge = x != 1 || z != 1;
                helper.setBlock(new BlockPos(x, 1, z), edge ? Blocks.STONE : ModBlocks.GOOP_BLOCK.get());
                if (edge) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
        BlockPos goop = helper.absolutePos(new BlockPos(1, 1, 1));
        GoopAppetite.digest(helper.getLevel(), goop, 100_000);
        helper.assertTrue(GoopAppetite.appetite(helper.getLevel(), goop) < 0.001, "the block is stuffed");
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        helper.succeedWhen(() -> {
            helper.assertTrue(!zombie.isAlive(), "zombie not digested yet");
            int blobs = 0;
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(goop).inflate(3))) {
                if (item.getItem().is(ModItems.GOOP_BLOB.get())) blobs += item.getItem().getCount();
            }
            helper.assertTrue(blobs <= 1, "a stuffed block keeps the zombie for itself, paid " + blobs);
        });
    }

    // ---- Company Alloy gear --------------------------------------------------------------------------------------

    @GameTest(template = "test_pad")
    public static void alloyArmorSitsBetweenDiamondAndNetherite(GameTestHelper helper) {
        ArmorItem diamond = (ArmorItem) Items.DIAMOND_CHESTPLATE, netherite = (ArmorItem) Items.NETHERITE_CHESTPLATE;
        ArmorItem alloy = GearItems.ALLOY_CHESTPLATE.get();
        helper.assertTrue(alloy.getDefense() == diamond.getDefense(), "alloy has diamond's defense");
        helper.assertTrue(alloy.getToughness() > diamond.getToughness() && alloy.getToughness() < netherite.getToughness(),
                "toughness between diamond and netherite: " + alloy.getToughness());
        int d = new ItemStack(diamond).getMaxDamage(), a = new ItemStack(alloy).getMaxDamage(), n = new ItemStack(netherite).getMaxDamage();
        helper.assertTrue(d < a && a < n, "durability between: " + d + " < " + a + " < " + n);
        helper.assertTrue(alloy.getEnchantmentValue() > netherite.getEnchantmentValue(), "alloy enchants better than netherite");
        helper.assertTrue(new ItemStack(alloy).is(net.minecraft.tags.ItemTags.CHEST_ARMOR_ENCHANTABLE), "alloy chestplate takes chest enchantments");
        ItemStack rifle = new ItemStack(GearItems.ALLOY_RIFLE.get());
        helper.assertTrue(rifle.is(net.minecraft.tags.ItemTags.BOW_ENCHANTABLE) && rifle.is(net.minecraft.tags.ItemTags.CROSSBOW_ENCHANTABLE)
                && rifle.is(net.minecraft.tags.ItemTags.DURABILITY_ENCHANTABLE), "the rifle takes bow, crossbow and durability enchantments");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void alloyGearIsSmithedFromDiamond(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        java.util.Map<Item, Item> expected = java.util.Map.of(
                Items.DIAMOND_HELMET, GearItems.ALLOY_HELMET.get(), Items.DIAMOND_CHESTPLATE, GearItems.ALLOY_CHESTPLATE.get(),
                Items.DIAMOND_LEGGINGS, GearItems.ALLOY_LEGGINGS.get(), Items.DIAMOND_BOOTS, GearItems.ALLOY_BOOTS.get(),
                Items.SHIELD, GearItems.ALLOY_SHIELD.get(), Items.CROSSBOW, GearItems.ALLOY_RIFLE.get());
        for (var e : expected.entrySet()) {
            SmithingRecipeInput input = new SmithingRecipeInput(new ItemStack(ModItems.GOOP_BLOCK.get()), new ItemStack(e.getKey()),
                    new ItemStack(ModItems.COMPANY_ALLOY_BLOCK.get()));
            var match = recipes.getRecipeFor(RecipeType.SMITHING, input, helper.getLevel());
            helper.assertTrue(match.isPresent(), "a smithing upgrade exists for " + e.getKey());
            ItemStack out = match.get().value().assemble(input, helper.getLevel().registryAccess());
            helper.assertTrue(out.is(e.getValue()), e.getKey() + " becomes " + e.getValue() + ", got " + out);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void rifleRunsOnGoop(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        player.getAbilities().instabuild = false;   // the mock is creative-flagged; creative fires for free
        player.getInventory().clearContent();
        ItemStack rifle = new ItemStack(GearItems.ALLOY_RIFLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, rifle);
        helper.assertTrue(Math.abs(AlloyRifleItem.shotsPerSecond(helper.getLevel(), rifle) - 3.0) < 1e-6, "three lasers a second");
        helper.assertValueEqual(AlloyRifleItem.cell(rifle), AlloyRifleItem.CELL_SIZE, "a new rifle comes with a full cell");
        helper.assertValueEqual(rifle.getMaxDamage(), AlloyRifleItem.DURABILITY, "durability");
        int before = helper.getLevel().getEntitiesOfClass(LaserBolt.class, player.getBoundingBox().inflate(64)).size();
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(AlloyRifleItem.fire(helper.getLevel(), player, rifle), "shot " + (i + 1) + " fires");
        }
        int after = helper.getLevel().getEntitiesOfClass(LaserBolt.class, player.getBoundingBox().inflate(64)).size();
        helper.assertValueEqual(after - before, 3, "one laser per shot");
        helper.assertValueEqual(AlloyRifleItem.cell(rifle), AlloyRifleItem.CELL_SIZE - 3, "one shot out of the cell each");
        helper.assertValueEqual(rifle.getDamageValue(), 3, "one durability per shot");

        // Empty: no laser, and goop in the inventory isn't eaten by firing.
        rifle.set(com.middlemanagement.registry.ModDataComponents.RIFLE_CELL.get(), 0);
        player.getInventory().setItem(20, new ItemStack(ModItems.ENRICHED_GOOP.get(), 1));
        player.getInventory().setItem(21, new ItemStack(ModItems.COMPANY_GOOP.get(), 7));
        player.getInventory().setItem(22, new ItemStack(ModItems.GOOP_BLOB.get(), 10));
        helper.assertTrue(!AlloyRifleItem.fire(helper.getLevel(), player, rifle), "an empty cell doesn't fire");
        helper.assertValueEqual(player.getInventory().getItem(20).getCount(), 1, "firing never eats goop");

        // Recharge: biggest goop first, nothing wasted: 1 Enriched (400) + 5 Company Goop (400) = full.
        helper.assertValueEqual(AlloyRifleItem.recharge(player, rifle), AlloyRifleItem.CELL_SIZE, "a full recharge");
        helper.assertTrue(player.getInventory().getItem(20).isEmpty(), "the Enriched Goop went in");
        helper.assertValueEqual(player.getInventory().getItem(21).getCount(), 2, "five Company Goop went in");
        helper.assertValueEqual(player.getInventory().getItem(22).getCount(), 10, "no blobs needed");

        // Nearly full: one blob tops it off.
        rifle.set(com.middlemanagement.registry.ModDataComponents.RIFLE_CELL.get(), AlloyRifleItem.CELL_SIZE - 5);
        helper.assertValueEqual(AlloyRifleItem.recharge(player, rifle), 5, "topped off");
        helper.assertValueEqual(player.getInventory().getItem(22).getCount(), 9, "with one blob");
        helper.assertValueEqual(AlloyRifleItem.recharge(player, rifle), 0, "a full cell takes nothing");
        helper.succeed();
    }

    @GameTest(template = "test_pad", timeoutTicks = 60)
    public static void laserHitsForThree(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 4));
        pig.setNoAi(true);
        ServerPlayer player = TestPlayers.mock(helper);
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 0));
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 15.0F);   // facing south, down at the pig
        ItemStack rifle = new ItemStack(GearItems.ALLOY_RIFLE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, rifle);
        rifle.set(com.middlemanagement.registry.ModDataComponents.RIFLE_CELL.get(), 5);
        float start = pig.getHealth();
        AlloyRifleItem.fire(helper.getLevel(), player, rifle);
        helper.succeedWhen(() -> {
            float lost = start - pig.getHealth();
            helper.assertTrue(lost > 0, "laser hasn't landed yet");
            helper.assertTrue(Math.abs(lost - AlloyRifleItem.DAMAGE) < 0.01F, "a laser does 3 damage, did " + lost);
        });
    }

    @GameTest(template = "test_pad")
    public static void guardsGetRiflesWhenTheTowerHasAlloy(GameTestHelper helper) {
        TowerData towers = TowerData.get(helper.getLevel());
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-30, -1, -30);
        boolean existed = towers.at(origin) != null;
        if (!existed) towers.register(origin, 1);
        try {
            TowerData.Tower tower = towers.at(origin);
            tower.alloyUnlocked = false;
            GuardEntity guard = helper.spawn(ModEntities.GUARD.get(), new BlockPos(2, 2, 2));
            guard.assignTower(tower, 48);
            helper.assertTrue(Boolean.FALSE.equals(AlloyGearEvents.rifleFor(guard)), "no alloy yet: crossbows");
            ServerPlayer player = TestPlayers.mock(helper);
            CareerData data = CareerService.get(player);
            data.hired = true;
            data.level = 3;
            data.tower = origin;
            data.towerDim = helper.getLevel().dimension();
            tower.employeeLevels.put(player.getUUID(), 3);
            player.getInventory().setItem(20, new ItemStack(ModItems.COMPANY_ALLOY.get()));
            AlloyGearEvents.checkAlloy(player);
            helper.assertTrue(tower.alloyUnlocked, "holding alloy unlocks rifles for the tower");
            helper.assertTrue(Boolean.TRUE.equals(AlloyGearEvents.rifleFor(guard)), "the tower's guards carry rifles now");
            // Same damage per second as the crossbow.
            double boltDps = com.middlemanagement.OfficeConfig.guardBoltDamage() * guard.boltFactor() * 20.0 / com.middlemanagement.OfficeConfig.guardFireTicks();
            double laserDps = guard.laserDamage() * 20.0 / GuardEntity.RIFLE_TICKS;
            helper.assertTrue(Math.abs(boltDps - laserDps) < 0.01, "rifles keep the guards' damage per second: " + boltDps + " vs " + laserDps);
            guard.discard();
            tower.employeeLevels.remove(player.getUUID());
        } finally {
            if (!existed) towers.towers().remove(origin);
        }
        helper.succeed();
    }

    // ---- Lowercase goop ------------------------------------------------------------------------------------------

    private static final String[] NAMES = {
            "Liquid Enriched Goop", "Bucket of Enriched Goop", "Enriched Goop Blocks", "Enriched Goop Block",
            "Enriched Goop", "Company Goop", "Liquid Goop", "Bucket of Goop", "Tenure Goop",
            "Goop Blobs", "Goop Blob", "Goop Blocks", "Goop Block", "Goop Dispensers", "Goop Dispenser",
            "Goop Enrichers", "Goop Enricher", "Goop Canisters", "Goop Canister", "Goop Gummies", "Goop Sushi",
            "Goop Smoothies", "Goop Smoothie", "Goop Pies", "Goop Pie",
            "Goop Portals", "Goop Portal", "Goop Shards", "Goop Shard", "Goop Cores", "Goop Core", "Goop Shell",
            "Goop Nests", "Goop Nest", "Goop Drifters", "Goop Drifter", "Goop Specimens", "Goop Specimen", "Goop Cows", "Goop Cow",
            "Goop Pigs", "Goop Pig", "Goop Sheep", "Prescience Goop", "Goop-Forged", "Executive Goop Fusion Battery", "Goop Chickens", "Goop Chicken", "Goop Husks", "Goop Husk", "Goop Residue", "Bucket of Mother Goop", "Mother Goop"};
    private static final Pattern NAME_KEY = Pattern.compile("^(item|block|chemical|fluid|entity|fluid_type)\\.middlemanagement\\.[a-z_]+$");
    private static final Pattern SENTENCE_START = Pattern.compile("(?:^|[.!?][\"')\\]]*\\s+|\\n[ \\t]*(?:[-*#>|]+[ \\t]*|\\d+\\.[ \\t]*)?|^(?:§.)+)$");

    /**
     * The person's retexture: Goop Blocks are see-through gel like slime blocks, so they must not hide the faces of the
     * blocks behind them, and the enriched block's shell is animated (its glimmer).
     */
    @GameTest(template = "test_pad")
    public static void goopBlocksAreSeeThroughGel(GameTestHelper helper) throws Exception {
        for (var block : new net.minecraft.world.level.block.Block[] {ModBlocks.GOOP_BLOCK.get(), ModBlocks.ENRICHED_GOOP_BLOCK.get()}) {
            helper.assertFalse(block.defaultBlockState().canOcclude(), block + " still hides the blocks behind it");
        }
        for (String name : new String[] {"goop_block", "enriched_goop_block"}) {
            String path = "/assets/middlemanagement/models/block/" + name + ".json";
            try (var in = Round15GameTests.class.getResourceAsStream(path)) {
                helper.assertTrue(in != null, "missing " + path);
                JsonObject model = JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                helper.assertTrue("minecraft:translucent".equals(model.get("render_type").getAsString()), name + " isn't translucent");
                helper.assertTrue(model.getAsJsonArray("elements").size() == 2, name + " should be a shell around a core");
            }
            String core = "/assets/middlemanagement/textures/block/" + name + "_core.png";
            try (var in = Round15GameTests.class.getResourceAsStream(core)) {
                helper.assertTrue(in != null, "missing " + core);
            }
        }
        try (var in = Round15GameTests.class.getResourceAsStream("/assets/middlemanagement/textures/block/enriched_goop_block.png.mcmeta")) {
            helper.assertTrue(in != null, "the enriched block lost its glimmer animation");
        }
        helper.succeed();
    }

    /** Every "Goop" in the language file is an item's name or starts a sentence (tools/lowercase_goop.py). */
    @GameTest(template = "test_pad")
    public static void goopIsLowercaseInProse(GameTestHelper helper) throws Exception {
        var file = ModList.get().getModFileById(MiddleManagement.MODID).getFile();
        Path lang = file.findResource("assets", MiddleManagement.MODID, "lang", "en_us.json");
        JsonObject json;
        try (Reader r = Files.newBufferedReader(lang)) {
            json = JsonParser.parseReader(r).getAsJsonObject();
        }
        StringBuilder names = new StringBuilder();
        for (String n : NAMES) {
            if (names.length() > 0) names.append('|');
            names.append(Pattern.quote(n).replace(" ", "\\E\\s+\\Q"));
        }
        Pattern name = Pattern.compile(names.toString());
        Pattern word = Pattern.compile("\\bGoop\\b");
        int checked = 0;
        for (Map.Entry<String, JsonElement> e : json.entrySet()) {
            if (NAME_KEY.matcher(e.getKey()).matches() || !e.getValue().isJsonPrimitive()) continue;
            String text = e.getValue().getAsString();
            Matcher w = word.matcher(text);
            while (w.find()) {
                checked++;
                int i = w.start();
                boolean inName = false;
                Matcher n = name.matcher(text);
                while (n.find()) {
                    if (n.start() <= i && i < n.end()) { inName = true; break; }
                }
                String before = text.substring(Math.max(0, i - 40), i);
                boolean start = i == 0 || SENTENCE_START.matcher(before).find();
                helper.assertTrue(inName || start, e.getKey() + " capitalizes goop mid-sentence: " + text);
            }
        }
        helper.assertTrue(checked > 10, "the check saw the item names: " + checked);
        helper.succeed();
    }
}
