package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.ShopRules;
import com.middlemanagement.gear.Badge;
import com.middlemanagement.gear.CompanyArmor;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.GearService;
import com.middlemanagement.gear.Module;
import com.middlemanagement.gear.ModuleItem;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.gear.SynergyArmorItem;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.research.ResearchService;
import com.middlemanagement.research.SpecialProjects;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Round 10: badges, company armor and guard tiers, Synergy modules, the R&amp;D program, Special Projects, handbook. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class GearGameTests {
    private GearGameTests() {}

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) if (s.is(item)) n += s.getCount();
        for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) if (player.getItemBySlot(slot).is(item)) n++;
        return n;
    }

    @GameTest(template = "test_pad")
    public static void badgesGrowWithLevel(GameTestHelper helper) {
        helper.assertValueEqual(Badge.ID_BADGE.tier(1), 1, "ID badge at hire");
        helper.assertValueEqual(Badge.ID_BADGE.tier(4), 2, "improves at 4");
        helper.assertValueEqual(Badge.ID_BADGE.tier(12), 4, "caps at 4");
        helper.assertValueEqual(Badge.PEDOMETER.tier(2), 0, "pedometer inactive below 3");
        helper.assertValueEqual(Badge.EXECUTIVE_CUFFLINKS.tier(12), 2, "cufflinks tier 2 at 12");
        helper.assertValueEqual(Badge.WRISTWATCH.nextTierLevel(5), 8, "wristwatch next at 8");

        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        CareerService.setLevel(player, 7);
        helper.assertValueEqual(count(player, GearItems.badge(Badge.PEDOMETER)), 1, "pedometer issued at 3");
        helper.assertValueEqual(count(player, GearItems.badge(Badge.WRISTWATCH)), 1, "wristwatch issued at 5");
        helper.assertValueEqual(count(player, GearItems.badge(Badge.POCKET_PROTECTOR)), 1, "pocket protector issued at 7");
        helper.assertValueEqual(count(player, GearItems.SECURITY_CHESTPLATE.get()), 1, "uniform issued at 3");
        player.getInventory().add(new ItemStack(GearItems.badge(Badge.ID_BADGE)));
        GearService.refresh(player);   // no Curios on the test server: badges count from the inventory
        helper.assertTrue(GearService.badges(player).contains(Badge.ID_BADGE), "ID badge worn");
        helper.assertValueEqual(player.getAttributeValue(Attributes.MAX_HEALTH), 20.0 + 3 * Badge.HEALTH_PER_TIER, "tier 3 ID badge at Level 7");
        helper.assertTrue(player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(
                ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "badge.pedometer")) != null, "pedometer speeds you up");

        // Company gear in the shop unlocks with level.
        var riot = GearItems.RIOT_CHESTPLATE.get();
        var asset = GearItems.ASSET_CHESTPLATE.get();
        helper.assertValueEqual(ShopRules.check(riot, 3, java.util.Set.of()), ShopRules.Verdict.GATED, "riot gear gated at 3");
        helper.assertValueEqual(ShopRules.check(riot, 4, java.util.Set.of()), ShopRules.Verdict.OK, "riot gear at 4");
        helper.assertValueEqual(ShopRules.check(asset, 6, java.util.Set.of()), ShopRules.Verdict.GATED, "asset protection gated at 6");
        helper.assertValueEqual(ShopRules.check(GearItems.SYNERGY_CHESTPLATE.get(), 12, java.util.Set.of()),
                ShopRules.Verdict.UNEARNED, "a Synergy piece is sold only once its field test is passed");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void armorLinesAndGuardTiers(GameTestHelper helper) {
        ArmorItem netherite = (ArmorItem) Items.NETHERITE_CHESTPLATE;
        ArmorItem synergy = GearItems.SYNERGY_CHESTPLATE.get();
        helper.assertTrue(synergy.getDefense() == 9 && synergy.getToughness() == 5F, "an uninfused Synergy frame matches Allthemodium: 9 armor, 5 toughness");
        helper.assertTrue(new ItemStack(synergy).has(net.minecraft.core.component.DataComponents.UNBREAKABLE), "and never breaks");
        helper.assertValueEqual(GearItems.ASSET_CHESTPLATE.get().getDefense(), netherite.getDefense(), "Asset Protection matches netherite");

        helper.assertValueEqual(GuardEntity.tierFor(2), 0, "rookie guards at Level 2");
        helper.assertValueEqual(GuardEntity.tierFor(5), 2, "riot gear at 5");
        GuardEntity guard = ModEntities.GUARD.get().create(helper.getLevel());
        guard.moveTo(helper.absolutePos(new BlockPos(1, 2, 1)).getCenter());
        helper.getLevel().addFreshEntity(guard);
        guard.setTier(0);
        helper.assertTrue(guard.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "tier 0 wears no armor");
        helper.assertValueEqual((double) guard.getMaxHealth(), 30.0, "tier 0 health");
        guard.setTier(2);
        helper.assertTrue(guard.getItemBySlot(EquipmentSlot.CHEST).is(GearItems.RIOT_CHESTPLATE.get()), "tier 2 wears riot gear");
        helper.assertValueEqual((double) guard.getMaxHealth(), 50.0, "tier 2 health");
        helper.assertTrue(guard.boltFactor() < 1.0, "tier 2 bolts aren't full strength");
        guard.setTier(3);
        helper.assertTrue(guard.getItemBySlot(EquipmentSlot.HEAD).is(GearItems.ASSET_HELMET.get()), "tier 3 wears asset protection");
        helper.assertValueEqual(guard.boltFactor(), 1.0, "full strength at tier 3");
        guard.discard();
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void synergyModules(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 10);
        ModuleItem.Result none = ModuleItem.install(player, Module.GOLDEN_PARACHUTE);
        helper.assertTrue(!none.ok(), "needs the boots on");
        ItemStack boots = new ItemStack(GearItems.SYNERGY_BOOTS.get());
        SuitPower.setCharge(boots, SuitPower.PIECE_CAPACITY);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        helper.assertTrue(ModuleItem.install(player, Module.GOLDEN_PARACHUTE).ok(), "fits");
        helper.assertTrue(!ModuleItem.install(player, Module.GOLDEN_PARACHUTE).ok(), "no doubles");
        helper.assertTrue(ModuleItem.install(player, Module.UPWARD_MOBILITY).ok(), "second module fits");
        helper.assertValueEqual(SynergyArmorItem.modules(player.getItemBySlot(EquipmentSlot.FEET)).size(), 2, "two modules");
        helper.assertTrue(!ModuleItem.install(player, Module.FAST_TRACK).ok(), "leggings module refuses the boots");
        GearService.refresh(player);
        helper.assertTrue(GearService.modules(player).contains(Module.UPWARD_MOBILITY), "active while worn");
        helper.assertValueEqual(player.getAttributeValue(Attributes.STEP_HEIGHT), 0.6 + 0.5, "Upward Mobility steps up full blocks");
        helper.assertValueEqual(ModuleItem.ejectAll(player), 2, "both modules come out");
        helper.assertValueEqual(count(player, GearItems.module(Module.GOLDEN_PARACHUTE)), 1, "returned to the inventory");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void researchProgram(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 5);
        CareerData d = CareerService.get(player);
        helper.assertTrue(!ResearchService.unlocked(d), "program starts at Level 6");
        CareerService.setLevel(player, 6);
        // Test 1: 200 kills in company armor, 8 Echo Shards and a Heart of the Sea. Every part has to be met.
        for (EquipmentSlot slot : CompanyArmor.ARMOR_SLOTS) player.setItemSlot(slot, CompanyArmor.piece(CompanyArmor.Line.SECURITY, slot));
        helper.assertTrue(!ResearchService.ready(d, player), "wearing the armor is no longer enough");
        d.extras.putInt(ResearchService.KILLS_KEY, ResearchService.KILLS);
        player.getInventory().add(new ItemStack(Items.ECHO_SHARD, 8));
        helper.assertTrue(!ResearchService.ready(d, player), "still needs the Heart of the Sea");
        player.getInventory().add(new ItemStack(Items.HEART_OF_THE_SEA));
        helper.assertTrue(ResearchService.ready(d, player), "all three parts met");
        helper.assertTrue(com.middlemanagement.economy.ShopRules.check(GearItems.SYNERGY_BOOTS.get(), 12, d.scanned)
                == com.middlemanagement.economy.ShopRules.Verdict.UNEARNED, "the store won't sell boots before the test");
        ResearchService.claim(player);
        helper.assertValueEqual(ResearchService.done(d), 1, "test 1 done");
        helper.assertValueEqual(count(player, Items.ECHO_SHARD), 0, "echo shards handed in");
        helper.assertValueEqual(count(player, GearItems.SYNERGY_BOOTS.get()), 1, "boots issued");
        helper.assertValueEqual(count(player, GearItems.module(Module.GOLDEN_PARACHUTE)), 1, "with Golden Parachute");
        helper.assertTrue(com.middlemanagement.economy.ShopRules.check(GearItems.SYNERGY_BOOTS.get(), 12, d.scanned)
                == com.middlemanagement.economy.ShopRules.Verdict.OK, "and the store sells replacements from then on");
        helper.assertTrue(ResearchService.forSale(d, Module.GOLDEN_PARACHUTE), "a spare of the module that came with the boots");
        helper.assertTrue(!ResearchService.forSale(d, Module.UPWARD_MOBILITY), "the Dragon's module isn't sold before the Dragon");
        helper.assertTrue(!ResearchService.unlocked(d), "test 2 waits for Level 7");
        CareerService.setLevel(player, 7);
        // Test 2: 3 Wardens in the boots, 2 Dragon Heads. A Warden killed without the boots on doesn't count.
        var level = helper.getLevel();
        var warden = net.minecraft.world.entity.EntityType.WARDEN.create(level);
        warden.setPos(player.position());
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        ResearchService.hunted(level, warden);
        helper.assertValueEqual(d.extras.getInt(ResearchService.NAMED + 0), 0, "no boots, no count");
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(GearItems.SYNERGY_BOOTS.get()));
        for (int i = 0; i < 4; i++) ResearchService.hunted(level, warden);
        helper.assertValueEqual(d.extras.getInt(ResearchService.NAMED + 0), 3, "three Wardens, and it stops there");
        player.getInventory().add(new ItemStack(Items.DRAGON_HEAD, 2));
        ResearchService.claim(player);
        helper.assertValueEqual(count(player, GearItems.SYNERGY_LEGGINGS.get()), 1, "leggings issued");
        helper.assertTrue(!ResearchService.forSale(d, Module.NIGHT_SHIFT), "helmet modules not yet");
        helper.assertTrue(!ResearchService.forSale(d, Module.EXECUTIVE_FLIGHT), "flight is never for sale");
        helper.assertValueEqual(ResearchService.infusionTier(d), 0, "diamond-grade infusion only, so far");
        // A piece whose test isn't passed goes back to R&D.
        ServerPlayer stranger = TestPlayers.survivor(helper);
        try {
            ItemStack stolen = new ItemStack(GearItems.SYNERGY_CHESTPLATE.get());
            ResearchService.recall(stranger, stolen, EquipmentSlot.CHEST);
            helper.assertTrue(stolen.isEmpty(), "an unearned chestplate is taken back");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(stranger);
        }
        helper.assertTrue(ResearchService.earned(d, EquipmentSlot.FEET) && !ResearchService.earned(d, EquipmentSlot.CHEST), "earned boots stay");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void specialProjectsAndHandbook(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.mock(helper);
        CareerService.setLevel(player, 6);
        CareerData d = CareerService.get(player);
        long before = d.credits;
        var wither = SpecialProjects.byId("wither");
        helper.assertTrue(SpecialProjects.complete(player, wither), "filed");
        helper.assertTrue(!SpecialProjects.complete(player, wither), "only once");
        helper.assertValueEqual(count(player, GearItems.badge(Badge.HAZMAT_BADGE)), 1, "Hazmat Badge awarded");
        helper.assertTrue(d.credits - before >= 4 * CareerLevels.taskPay(6), "four task pays");
        int policies = com.middlemanagement.company.Benefits.policies(d);
        SpecialProjects.complete(player, SpecialProjects.byId("totem"));
        helper.assertValueEqual(com.middlemanagement.company.Benefits.policies(d), policies + 1, "free Life Insurance policy");
        helper.assertValueEqual(SpecialProjects.doneCount(d), 2, "two filed");

        // Handbook: a book and one Goop.
        var recipe = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "employee_handbook"));
        helper.assertTrue(recipe.isPresent(), "handbook recipe");
        helper.assertTrue(recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(ModItems.EMPLOYEE_HANDBOOK.get()), "makes a handbook");
        helper.succeed();
    }

    /** Round 22: the radiation-poisoning project pays a Dosimeter Badge, which shields fully and clears any dose while worn. */
    @GameTest(template = "test_pad")
    public static void dosimeterBadgeStopsRadiation(GameTestHelper helper) {
        boolean mekanism = net.neoforged.fml.ModList.get().isLoaded("mekanism");
        helper.assertValueEqual(SpecialProjects.available().stream().anyMatch(p -> p.id().equals("exposure")), mekanism,
                "the exposure project is listed only with Mekanism");
        if (!mekanism) {
            helper.succeed();
            return;
        }
        ServerPlayer player = TestPlayers.mock(helper);
        player.setGameMode(GameType.SURVIVAL);
        CareerService.setLevel(player, 4);
        helper.assertTrue(SpecialProjects.complete(player, SpecialProjects.byId("exposure")), "filed");
        helper.assertValueEqual(count(player, GearItems.badge(Badge.DOSIMETER_BADGE)), 1, "Dosimeter Badge awarded");
        helper.assertValueEqual(com.middlemanagement.compat.mekanism.MekanismRadiation.shielding(new ItemStack(GearItems.badge(Badge.DOSIMETER_BADGE))), 1.0,
                "full radiation shielding where Mekanism looks");
        com.middlemanagement.compat.mekanism.MekanismRadiation.irradiate(player, 5.0);
        helper.assertTrue(com.middlemanagement.compat.mekanism.MekanismRadiation.dose(player) >= 5.0, "dosed");
        GearService.refresh(player);   // no Curios on the test server: badges count from the inventory
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        helper.assertTrue(com.middlemanagement.compat.mekanism.MekanismRadiation.dose(player) < 0.001, "dose cleared while worn");
        helper.succeed();
    }
}
