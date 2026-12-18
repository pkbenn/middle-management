package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.goop.GoopBlock;
import com.middlemanagement.terminal.DeskComputerBlock;
import com.middlemanagement.terminal.GoopDispenserBlock;
import com.middlemanagement.terminal.HiringTerminalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every block the mod adds. Their inventory items are registered in {@link ModItems}. */
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MiddleManagement.MODID);

    /** Sticky like honey: slows you, cancels most fall damage, sticks to pistons, digests mobs. */
    public static final DeferredBlock<GoopBlock> GOOP_BLOCK = BLOCKS.register("goop_block",
            () -> new GoopBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.5F)
                    .speedFactor(0.4F)
                    .jumpFactor(0.5F)
                    .noOcclusion()      // see-through gel (round 15): blocks behind it must still draw
                    .isValidSpawn((state, level, pos, type) -> false)   // torches attach now (GoopBlock), mobs still don't spawn
                    .sound(SoundType.HONEY_BLOCK)));

    /**
     * Company turf (the takeover): Goop over the grass. Spreads like sculk when something dies nearby. Drops dirt
     * unless mined with Silk Touch.
     */
    public static final DeferredBlock<com.middlemanagement.ending.GoopGrassBlock> GOOP_GRASS = BLOCKS.register("goop_grass",
            () -> new com.middlemanagement.ending.GoopGrassBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.6F)
                    .sound(SoundType.SLIME_BLOCK)));
    /** Round 17: what's left of a natural tree once the goop has been through it. Decorative; burns like wood. */
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> GOOP_HUSK = BLOCKS.register("goop_husk",
            () -> new net.minecraft.world.level.block.RotatedPillarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(1.5F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava()));

    /** Round 18: grows where a rotting tree's crown was; lets Goop Drifters out at night. */
    public static final DeferredBlock<com.middlemanagement.wildlife.GoopNestBlock> GOOP_NEST = BLOCKS.register("goop_nest",
            () -> new com.middlemanagement.wildlife.GoopNestBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.8F)
                    .sound(SoundType.SLIME_BLOCK)
                    .randomTicks()));

    /** Round 18: what escaped goop leaves on the floor. A thin layer; never replaces a block. Breaks by hand, drops nothing. */
    public static final DeferredBlock<net.minecraft.world.level.block.CarpetBlock> GOOP_RESIDUE = BLOCKS.register("goop_residue",
            () -> new net.minecraft.world.level.block.CarpetBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.1F)
                    .sound(SoundType.SLIME_BLOCK)
                    .noOcclusion()
                    .replaceable()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    /** Round 18: the letter board by reception that lists a tower's staff (and crosses out who's gone). */
    public static final DeferredBlock<com.middlemanagement.office.StaffDirectoryBlock> STAFF_DIRECTORY = BLOCKS.register("staff_directory",
            () -> new com.middlemanagement.office.StaffDirectoryBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F)
                    .sound(SoundType.WOOD)
                    .noCollission()
                    .noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    /** Round 18: the mug a coworker leaves behind. */
    public static final DeferredBlock<com.middlemanagement.office.CompanyMugBlock> COMPANY_MUG = BLOCKS.register("company_mug",
            () -> new com.middlemanagement.office.CompanyMugBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(0.2F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    /** Nine Company Alloy: storage, a beacon base, and the addition in every alloy smithing upgrade. */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> COMPANY_ALLOY_BLOCK = BLOCKS.register("company_alloy_block",
            () -> new net.minecraft.world.level.block.Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    // Round 26: a security block. Obsidian's mining time, and no explosion moves it.
                    .strength(com.middlemanagement.security.Security.ALLOY_HARDNESS, com.middlemanagement.security.Security.BLAST)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));

    /** Round 15: Home Office Uplink, one in every tower lobby. Only Union members can break it; it drops nothing. */
    public static final DeferredBlock<com.middlemanagement.union.UplinkBlock> UPLINK = BLOCKS.register("uplink",
            () -> new com.middlemanagement.union.UplinkBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0F, 1200.0F).sound(SoundType.METAL).noLootTable()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).lightLevel(state -> 4)));

    /** Nine Enriched Goop. Sticky and hungry like a Goop Block, and the stored form of the company's best fuel. */
    public static final DeferredBlock<GoopBlock> ENRICHED_GOOP_BLOCK = BLOCKS.register("enriched_goop_block",
            () -> new GoopBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(0.6F)
                    .speedFactor(0.4F)
                    .jumpFactor(0.5F)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .sound(SoundType.HONEY_BLOCK)));

    /** Goop and Enriched Goop poured out of a bucket. See {@link com.middlemanagement.goop.GoopFluids}. */
    public static final DeferredBlock<net.minecraft.world.level.block.LiquidBlock> LIQUID_GOOP = BLOCKS.register("liquid_goop",
            () -> new net.minecraft.world.level.block.LiquidBlock(com.middlemanagement.goop.GoopFluids.GOOP.get(), liquid(MapColor.SNOW)));
    public static final DeferredBlock<net.minecraft.world.level.block.LiquidBlock> LIQUID_ENRICHED_GOOP = BLOCKS.register("liquid_enriched_goop",
            () -> new net.minecraft.world.level.block.LiquidBlock(com.middlemanagement.goop.GoopFluids.ENRICHED.get(), liquid(MapColor.COLOR_LIGHT_BLUE)));

    private static BlockBehaviour.Properties liquid(MapColor color) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .replaceable()
                .noCollission()
                .strength(100.0F)
                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                .noLootTable()
                .liquid()
                .sound(SoundType.EMPTY);
    }

    /** Company furniture is unbreakable in survival so the tower can't be strip-mined for parts. */
    private static BlockBehaviour.Properties companyFurniture() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.METAL)
                .lightLevel(state -> 7)
                .noLootTable();
    }

    public static final DeferredBlock<HiringTerminalBlock> HIRING_TERMINAL = BLOCKS.register("hiring_terminal",
            () -> new HiringTerminalBlock(companyFurniture()));

    public static final DeferredBlock<DeskComputerBlock> DESK_COMPUTER = BLOCKS.register("desk_computer",
            () -> new DeskComputerBlock(companyFurniture()));

    public static final DeferredBlock<GoopDispenserBlock> GOOP_DISPENSER = BLOCKS.register("goop_dispenser",
            () -> new GoopDispenserBlock(companyFurniture()));

    /** Personal storage shared by every cabinet, like an ender chest. Needs your keycard. */
    public static final DeferredBlock<com.middlemanagement.keycard.FilingCabinetBlock> FILING_CABINET = BLOCKS.register("filing_cabinet",
            () -> new com.middlemanagement.keycard.FilingCabinetBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));

    /** Gives a redstone pulse to a keycard with enough clearance. */
    public static final DeferredBlock<com.middlemanagement.keycard.KeycardReaderBlock> KEYCARD_READER = BLOCKS.register("keycard_reader",
            () -> new com.middlemanagement.keycard.KeycardReaderBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 3)));

    public static final DeferredBlock<com.middlemanagement.machine.ElevatorBlock> ELEVATOR = BLOCKS.register("elevator",
            () -> new com.middlemanagement.machine.ElevatorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));

    public static final DeferredBlock<com.middlemanagement.machine.TransitPadBlock> TRANSIT_PAD = BLOCKS.register("transit_pad",
            () -> new com.middlemanagement.machine.TransitPadBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 10).noOcclusion()));

    public static final DeferredBlock<com.middlemanagement.machine.DeskPadBlock> DESK_PAD = BLOCKS.register("desk_pad",
            () -> new com.middlemanagement.machine.DeskPadBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 8).noOcclusion()));

    public static final DeferredBlock<com.middlemanagement.machine.InboxChuteBlock> INBOX_CHUTE = BLOCKS.register("inbox_chute",
            () -> new com.middlemanagement.machine.InboxChuteBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));

    public static final DeferredBlock<com.middlemanagement.machine.ReclamationBlock> RECLAMATION_UNIT = BLOCKS.register("reclamation_unit",
            () -> new com.middlemanagement.machine.ReclamationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));

    public static final DeferredBlock<com.middlemanagement.machine.SynthesizerBlock> SYNTHESIZER = BLOCKS.register("synthesizer",
            () -> new com.middlemanagement.machine.SynthesizerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 8)));

    public static final DeferredBlock<com.middlemanagement.scanner.ScannerBlock> COMPANY_SCANNER = BLOCKS.register("company_scanner",
            () -> new com.middlemanagement.scanner.ScannerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 6)));

    public static final DeferredBlock<com.middlemanagement.tracking.SignalJammerBlock> SIGNAL_JAMMER = BLOCKS.register("signal_jammer",
            () -> new com.middlemanagement.tracking.SignalJammerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.middlemanagement.tracking.SignalJammerBlock.LIT) ? 7 : 0)));

    /** Looks the way it was placed; its feed shows up on the owner's desk. */
    public static final DeferredBlock<com.middlemanagement.outreach.CompanyCameraBlock> COMPANY_CAMERA = BLOCKS.register("company_camera",
            () -> new com.middlemanagement.outreach.CompanyCameraBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    /** A bookshelf stocked with company-approved reading. Same enchanting power as a bookshelf (block tag). */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> COMPANY_BOOKSHELF = BLOCKS.register("company_bookshelf",
            () -> new net.minecraft.world.level.block.Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5F).sound(SoundType.WOOD).ignitedByLava()));

    /** Presses 4 Goop into 1 Enriched Goop (worth 6) using FE from any mod. */
    public static final DeferredBlock<com.middlemanagement.machine.GoopEnricherBlock> GOOP_ENRICHER = BLOCKS.register("goop_enricher",
            () -> new com.middlemanagement.machine.GoopEnricherBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.middlemanagement.machine.GoopEnricherBlock.LIT) ? 9 : 0)));

    /** Armor Station: infuse armor into Synergy pieces, fit modules, fill their charge. Needs no power. */
    public static final DeferredBlock<com.middlemanagement.gear.ArmorStationBlock> ARMOR_STATION = BLOCKS.register("armor_station",
            () -> new com.middlemanagement.gear.ArmorStationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));

    /** Round 16: power through a hole to Home, with a daily limit. Built from three Goop Shards. */
    public static final DeferredBlock<com.middlemanagement.machine.GoopPortalBlock> GOOP_PORTAL = BLOCKS.register("goop_portal",
            () -> new com.middlemanagement.machine.GoopPortalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW).strength(25.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 12)));

    /** Tank of Goop that fuels a Transit Pad next to it, 1 Goop a trip. */
    public static final DeferredBlock<com.middlemanagement.machine.GoopCanisterBlock> GOOP_CANISTER = BLOCKS.register("goop_canister",
            () -> new com.middlemanagement.machine.GoopCanisterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.middlemanagement.machine.GoopCanisterBlock.FILL) * 2).noOcclusion()));

    /** Lobby screen: every tower, every Transit Pad you can use, and every company village. */
    public static final DeferredBlock<com.middlemanagement.outreach.TerritoryTerminalBlock> TERRITORY_TERMINAL = BLOCKS.register("territory_terminal",
            () -> new com.middlemanagement.outreach.TerritoryTerminalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 7)));

    /** Puts the village it stands in on file for whoever placed it. Only its owner can break it. */
    public static final DeferredBlock<com.middlemanagement.outreach.AccessTerminalBlock> ACCESS_TERMINAL = BLOCKS.register("access_terminal",
            () -> new com.middlemanagement.outreach.AccessTerminalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).lightLevel(state -> 6)));

    /** Round 24: the Prescience Crystal Ball, placed. */
    public static final DeferredBlock<com.middlemanagement.goop.PrescienceCrystalBlock> PRESCIENCE_CRYSTAL = BLOCKS.register("prescience_crystal",
            () -> new com.middlemanagement.goop.PrescienceCrystalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE).strength(1.0F, 3.0F).sound(SoundType.AMETHYST).noOcclusion().lightLevel(state -> 9)));

    /** Round 24: calls the Elder Worm in the desert, and lures it during the fight. */
    public static final DeferredBlock<com.middlemanagement.desert.ThumperBlock> THUMPER = BLOCKS.register("thumper",
            () -> new com.middlemanagement.desert.ThumperBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    /** Lifeblood: turns goop grass back to grass round it. */
    public static final DeferredBlock<com.middlemanagement.desert.LifebloodPurifierBlock> LIFEBLOOD_PURIFIER = BLOCKS.register("lifeblood_purifier",
            () -> new com.middlemanagement.desert.LifebloodPurifierBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(3.0F, 6.0F).sound(SoundType.AMETHYST).lightLevel(state -> 7)));

    /** Hire contracted guards here; they're paid in Goop from its tank. */
    public static final DeferredBlock<com.middlemanagement.gear.SeverancePulseBlock> SEVERANCE_PULSE = BLOCKS.register("severance_pulse",
            () -> new com.middlemanagement.gear.SeverancePulseBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.middlemanagement.gear.SeverancePulseBlock.COUNT) > 0 ? 12 : 4)));

    public static final DeferredBlock<com.middlemanagement.company.GuardPostBlock> GUARD_POST = BLOCKS.register("guard_post",
            () -> new com.middlemanagement.company.GuardPostBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 5)));

    /** Facilities repairs the tool in your hand for Goop. */
    public static final DeferredBlock<com.middlemanagement.upkeep.MaintenanceDeskBlock> MAINTENANCE_DESK = BLOCKS.register("maintenance_desk",
            () -> new com.middlemanagement.upkeep.MaintenanceDeskBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));

    /** Mob drops fed into it by hopper sell themselves to its owner's account. */
    public static final DeferredBlock<com.middlemanagement.upkeep.DropBoxBlock> DROP_BOX = BLOCKS.register("drop_box",
            () -> new com.middlemanagement.upkeep.DropBoxBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)));

    public static final DeferredBlock<com.middlemanagement.company.VendingMachineBlock> VENDING_MACHINE = BLOCKS.register("vending_machine",
            () -> new com.middlemanagement.company.VendingMachineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> 10)));

    /** Round 20: market job sites. Villagers take the Stallkeeper, Grocer and Broker jobs from them. */
    public static final DeferredBlock<com.middlemanagement.town.WorkstationBlock> MARKET_COUNTER = BLOCKS.register("market_counter",
            () -> new com.middlemanagement.town.WorkstationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava()));
    public static final DeferredBlock<com.middlemanagement.town.WorkstationBlock> PRODUCE_STAND = BLOCKS.register("produce_stand",
            () -> new com.middlemanagement.town.WorkstationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava()));
    public static final DeferredBlock<com.middlemanagement.town.WorkstationBlock> LEDGER_DESK = BLOCKS.register("ledger_desk",
            () -> new com.middlemanagement.town.WorkstationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava()));

    /** Round 21: a village notice board, where villagers pin their requests. */
    public static final DeferredBlock<com.middlemanagement.town.NoticeBoardBlock> NOTICE_BOARD = BLOCKS.register("notice_board",
            () -> new com.middlemanagement.town.NoticeBoardBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion()));

    private ModBlocks() {}

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
