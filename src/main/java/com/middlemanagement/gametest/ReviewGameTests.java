package com.middlemanagement.gametest;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.department.AnnexLayout;
import com.middlemanagement.department.BarracksLayout;
import com.middlemanagement.department.BarracksService;
import com.middlemanagement.department.Outbuildings;
import com.middlemanagement.npc.EmployeeEntity;
import com.middlemanagement.npc.EmployeeNights;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModTags;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 0.6.0 review changes: the Company Barracks, where employees go after dark, the crew's building lots, torches on goop, the Goop Portal recipe and where every item comes from. */
@GameTestHolder(MiddleManagement.MODID)
@PrefixGameTestTemplate(false)
public final class ReviewGameTests {
    private ReviewGameTests() {}

    @GameTest(template = "test_pad")
    public static void barracksSitsClearOfTheTowerAndTheAnnex(GameTestHelper helper) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        BarracksLayout.forEachBlock(blocks::put);
        Set<BlockPos> annex = new HashSet<>();
        AnnexLayout.forEachChecked(annex::add);
        AnnexLayout.forEachBlock((p, s) -> annex.add(p));
        for (BlockPos p : blocks.keySet()) {
            helper.assertTrue(p.getX() < 0, "west of the tower: " + p);
            helper.assertFalse(TowerLayout.inFootprint(p.getX(), p.getZ()), "not in the tower: " + p);
            helper.assertFalse(annex.contains(p), "not on the annex's lot: " + p);
        }
        Set<BlockPos> checked = new HashSet<>();
        BarracksLayout.forEachChecked(checked::add);
        for (BlockPos p : annex) helper.assertFalse(checked.contains(p), "the annex isn't on the barracks lot either: " + p);
        // Room to level around each lot without the two lots touching.
        helper.assertTrue(BarracksLayout.MAX_Z + Outbuildings.MARGIN < AnnexLayout.MIN_Z, "a gap between the barracks and the annex");

        List<BlockPos> beds = BarracksLayout.beds();
        helper.assertTrue(beds.size() == 8, "eight bunks");
        for (BlockPos head : beds) {
            BlockState h = blocks.get(head);
            helper.assertTrue(h != null && h.getBlock() instanceof BedBlock && h.getValue(BedBlock.PART) == BedPart.HEAD, "a bed head at " + head);
            Direction facing = h.getValue(BedBlock.FACING);
            BlockState foot = blocks.get(head.relative(facing.getOpposite()));
            helper.assertTrue(foot != null && foot.getBlock() instanceof BedBlock && foot.getValue(BedBlock.PART) == BedPart.FOOT,
                    "and its foot behind it: " + head);
            helper.assertTrue(blocks.get(head.below()).isSolid(), "on the floor: " + head);
        }
        BlockPos door = new BlockPos(BarracksLayout.MAX_X, 1, BarracksLayout.DOOR_Z);
        helper.assertTrue(blocks.get(door).getBlock() instanceof DoorBlock && blocks.get(door.above()).getBlock() instanceof DoorBlock, "a door");
        helper.assertTrue(blocks.get(door.east()).isAir() && blocks.get(door.east().above()).isAir(), "with a way in");
        BlockPos inside = BarracksLayout.INSIDE;
        helper.assertTrue(blocks.get(inside).isAir() && blocks.get(inside.above()).isAir() && blocks.get(inside.below()).isSolid(),
                "room to stand just inside");
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void employeesTakeAFreeBunkAndGiveItBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos head = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(head.south(), Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
                .setValue(BedBlock.PART, BedPart.FOOT), 2);
        level.setBlock(head, Blocks.LIGHT_GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
                .setValue(BedBlock.PART, BedPart.HEAD), 2);
        BlockPos origin = head.subtract(BarracksLayout.beds().get(0));
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        try {
            helper.assertTrue(BarracksService.freeBed(level, tower, p -> false) == null, "no bunks before the barracks is open");
            tower.barracksState = Outbuildings.DONE;
            helper.assertTrue(head.equals(BarracksService.freeBed(level, tower, p -> false)), "the bunk is free");
            helper.assertTrue(BarracksService.freeBed(level, tower, head::equals) == null, "not if someone's heading for it");
            level.setBlock(head, level.getBlockState(head).setValue(BedBlock.OCCUPIED, true), 2);
            helper.assertTrue(head.equals(BarracksService.freeBed(level, tower, p -> false)), "occupied by nobody counts as free");
            helper.assertFalse(level.getBlockState(head).getValue(BedBlock.OCCUPIED), "and is put right");

            EmployeeEntity e = ModEntities.EMPLOYEE.get().create(level);
            e.moveTo(head.getX() + 0.5, head.getY(), head.getZ() + 1.5, 0, 0);
            level.addFreshEntity(e);
            e.startSleeping(head);
            helper.assertTrue(e.isSleeping() && level.getBlockState(head).getValue(BedBlock.OCCUPIED), "asleep in it");
            helper.assertTrue(BarracksService.freeBed(level, tower, p -> false) == null, "so it isn't free");
            e.clockOut();
            helper.assertFalse(level.getBlockState(head).getValue(BedBlock.OCCUPIED), "leaving for good gives the bunk back");
        } finally {
            TowerData.get(level).towers().remove(origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void afterDarkEmployeesHeadForCompanyProperty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pad = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos origin = pad.subtract(EmployeeNights.FRONT_STEPS);
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        try {
            EmployeeNights.Rest rest = EmployeeNights.nearest(level, pad);
            helper.assertTrue(rest != null && rest.tower() == tower, "the nearest tower");
            helper.assertTrue(rest.centre().equals(pad) && !rest.barracks(), "its front steps while there's no barracks");
            tower.barracksState = Outbuildings.DONE;
            rest = EmployeeNights.nearest(level, pad);
            helper.assertTrue(rest != null && rest.barracks() && rest.centre().equals(BarracksService.inside(tower)), "the barracks once it's open");
            helper.assertTrue(EmployeeNights.nearest(level, pad.offset(EmployeeNights.RANGE * 4, 0, 0)) == null
                    || EmployeeNights.nearest(level, pad.offset(EmployeeNights.RANGE * 4, 0, 0)).tower() != tower, "not from far away");
            helper.assertTrue(EmployeeNights.DUSK > EmployeeEntity.WORK_END, "evenings still have time for trading");
        } finally {
            TowerData.get(level).towers().remove(origin);
        }
        helper.succeed();
    }

    @GameTest(template = "test_pad")
    public static void aBuildOnTheLotIsAQuestThatPaysOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A lot well above the test pad, in open air, so only what this test puts there is "built".
        BlockPos origin = helper.absolutePos(new BlockPos(30, 40, 0));
        TowerData.Tower tower = TowerData.get(level).register(origin, 1);
        BlockPos chest = origin.offset(BarracksLayout.MIN_X + 3, 1, BarracksLayout.MIN_Z + 3);
        ServerPlayer p = TestPlayers.mock(helper);
        try {
            CareerData d = CareerService.get(p);
            d.hired = true;
            d.level = 4;
            d.tower = origin;
            d.towerDim = level.dimension();
            BlockPos centre = origin.offset(BarracksLayout.centre());
            p.moveTo(centre.getX() + 0.5, centre.getY() + 2, centre.getZ() + 0.5);
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);

            helper.assertTrue(chest.equals(BarracksService.begin(level, tower, false)), "the chest holds it up");
            helper.assertTrue(tower.barracksState == Outbuildings.BLOCKED, "waiting on the lot");
            long before = d.credits;
            helper.assertTrue(BarracksService.begin(level, tower, false) != null && d.credits == before, "nothing paid while it's still there");

            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 2);
            helper.assertTrue(BarracksService.begin(level, tower, false) == null, "clear: the crew starts");
            helper.assertTrue(tower.barracksState == Outbuildings.BUILDING, "building");
            helper.assertTrue(d.credits == before + CareerLevels.taskPay(4), "one assignment's pay for clearing it: " + (d.credits - before));
            helper.assertTrue(BarracksService.begin(level, tower, false) == null && d.credits == before + CareerLevels.taskPay(4), "and only once");
            helper.assertTrue(Outbuildings.isNatural(Blocks.END_STONE.defaultBlockState()), "towers in the End can build too");
        } finally {
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 2);
            TowerData.get(level).towers().remove(origin);
            p.discard();
        }
        helper.succeed();
    }

    /** Torches, lanterns, redstone and rails attach to both goop blocks (so the boss pyramid can be built), but you still sink in and nothing spawns. */
    @GameTest(template = "test_pad")
    public static void torchesAndRedstoneStandOnGoop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Block> goops = List.of(ModBlocks.GOOP_BLOCK.get(), ModBlocks.ENRICHED_GOOP_BLOCK.get());
        for (int i = 0; i < goops.size(); i++) {
            Block goop = goops.get(i);
            String name = goop.getDescriptionId();
            BlockPos g = helper.absolutePos(new BlockPos(1 + i * 3, 2, 1));
            level.setBlock(g, goop.defaultBlockState(), 3);
            BlockPos up = g.above();
            helper.assertTrue(Blocks.TORCH.defaultBlockState().canSurvive(level, up), "a torch stands on " + name);
            helper.assertTrue(Blocks.REDSTONE_TORCH.defaultBlockState().canSurvive(level, up), "a redstone torch stands on " + name + " (the pyramid)");
            helper.assertTrue(Blocks.LANTERN.defaultBlockState().canSurvive(level, up), "a lantern stands on " + name);
            helper.assertTrue(Blocks.REDSTONE_WIRE.defaultBlockState().canSurvive(level, up), "redstone dust lies on " + name);
            helper.assertTrue(Blocks.RAIL.defaultBlockState().canSurvive(level, up), "a rail lies on " + name);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                helper.assertTrue(Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, d).canSurvive(level, g.relative(d)),
                        "a wall torch hangs on the " + d + " side of " + name);
            }
            BlockState state = level.getBlockState(g);
            helper.assertTrue(state.getCollisionShape(level, g).max(Direction.Axis.Y) < 1.0, "you still sink into " + name);
            helper.assertFalse(state.isValidSpawn(level, g, EntityType.ZOMBIE), "nothing spawns on " + name);
        }
        helper.succeed();
    }

    /** Three shards and an Elder Worm Tooth make the Executive Goop Fusion Battery: anywhere in the grid (even the 2 by 2 one), and nothing less. */
    @GameTest(template = "test_pad")
    public static void threeShardsMakeAGoopPortal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack shard = new ItemStack(ModItems.GOOP_SHARD.get());
        ItemStack tooth = new ItemStack(ModItems.ELDER_WORM_TOOTH.get());
        int[][] layouts = {{3, 4, 5, 0}, {0, 4, 8, 2}, {1, 2, 6, 7}};
        for (int[] at : layouts) {
            List<ItemStack> grid = new java.util.ArrayList<>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
            for (int i = 0; i < 3; i++) grid.set(at[i], shard.copy());
            grid.set(at[3], tooth.copy());
            CraftingInput input = CraftingInput.of(3, 3, grid);
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(recipe.isPresent(), "three shards and a tooth in slots " + java.util.Arrays.toString(at) + " make the battery");
            helper.assertTrue(recipe.get().value().assemble(input, level.registryAccess()).is(ModItems.GOOP_PORTAL.get()), "and it's the battery");
        }
        CraftingInput small = CraftingInput.of(2, 2, List.of(shard.copy(), shard.copy(), shard.copy(), tooth.copy()));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, small, level).isPresent(), "the inventory grid works too");
        CraftingInput noTooth = CraftingInput.of(2, 2, List.of(shard.copy(), shard.copy(), shard.copy(), ItemStack.EMPTY));
        helper.assertFalse(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, noTooth, level).isPresent(), "shards alone aren't enough: it needs the worm");
        helper.succeed();
    }

    /** Items the company hands out, or the world drops, instead of a recipe or the Company Store. */
    private static final Set<String> HANDED_OUT = Set.of(
            "goop_blob",                                                    // digested mobs, living goop, the Reclamation Unit
            "overtime_wallpaper", "damp_carpet", "acoustic_ceiling_tile",   // only in the Overtime (they drop themselves)
            "fluorescent_panel", "exit_door", "floor_plan", "custodians_keyring",
            "home_office_bond", "home_record", "company_card", "pale_seeds", "pale_bulb",                              // ruined branches at Home
            "mother_goop_bucket", "almond_water", "observation_log",       // the Mother Pool; the Overtime's barrels and its lab
            "goop_shard",                                                   // Herobrine, every win
            "goop_grass", "goop_husk", "goop_specimen",                     // Silk Touch on the lawn, rotted trees, Goop Nests
            "staff_directory", "company_mug", "desk_pad",                   // drop when broken where the tower put them
            "interoffice_package",                                          // the package incident
            "union_card", "uplink", "pink_slip", "world_seed",              // Dr. Pike and the Union
            "keycard", "partnership_charter", "key_to_the_village",         // hiring, a village acquisition task, a grateful mayor
            "eotm_plaque", "tenure_goop",                                   // Employee of the Month, shares and special projects
            "guard_contract", "branch_charter", "field_drone",              // benefits bought at the terminal
            "elder_worm_tooth", "sandwalker_charm",                         // the Elder Worm's loot
            "partial_lifeblood_vial", "lifeblood_serum", "alloy_solvent",   // Veinworms; Dr. Pike, for Lifeblood (solvent once his Annex is up)
            "company_parcel",                                               // a downed Courier Drone
            "queens_jelly", "chairmans_signet",                             // the Nest Queen; the Chairman
            "coffee", "decaf", "energy_bar", "goop_gummies", "mystery_meat", // the vending machine and employee trades
            "synergy_helmet", "synergy_chestplate", "synergy_leggings", "synergy_boots", // Dr. Pike's prototype program (the store sells replacements)
            "hazmat_badge", "noise_cancelling_headphones", "community_liaison_pin", "frequent_flyer_card", "dosimeter_badge"); // special projects

    /** Every suit module comes from Dr. Pike: his program's steps, special projects, or his spare-module table. */
    private static boolean fromPike(String id) {
        return id.startsWith("module_") || id.startsWith("forging_permit_");
    }

    /** Creative only, on purpose: projectiles, cosmetic gunk, things that would misbehave in a base, and company fixtures. */
    private static final Set<String> CREATIVE_ONLY = Set.of(
            "guard_bolt",                                                   // a guard's shot, not a real item
            "goop_residue",                                                 // breaks to nothing by design
            "goop_nest",                                                    // would release drifters wherever it's placed
            "hiring_terminal", "desk_computer", "goop_dispenser");          // company property, placed by the company

    /**
     * The person's rule (0.6.0): everything can be had from a recipe, the Company Store, Dr. Pike or the company in
     * survival, or at least in creative. Every item is in the creative tab by construction (ModCreativeTabs lists the
     * whole registry); this test makes a new item fail until it has a survival source or is put on the creative-only list.
     */
    @GameTest(template = "test_pad")
    public static void everyItemHasASource(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Set<Item> crafted = new HashSet<>();
        for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
            try {
                ItemStack out = recipe.value().getResultItem(level.registryAccess());
                if (!out.isEmpty()) crafted.add(out.getItem());
            } catch (RuntimeException ignored) {
                // another mod's special recipe with no fixed result
            }
        }
        List<String> missing = new java.util.ArrayList<>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            String id = entry.getId().getPath();
            boolean store = ModTags.SHOP_LEVELS.stream().anyMatch(new ItemStack(item)::is);
            if (crafted.contains(item) || store || HANDED_OUT.contains(id) || fromPike(id) || CREATIVE_ONLY.contains(id) || id.endsWith("_spawn_egg")) continue;
            missing.add(id);
        }
        helper.assertTrue(missing.isEmpty(), "no way to get these outside creative: " + missing);
        helper.succeed();
    }
}
