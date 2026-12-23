package com.middlemanagement.career;

import com.middlemanagement.economy.EconomyService;
import com.middlemanagement.network.TerminalActionPayload;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.terminal.DeskComputerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Handles button presses from terminal screens. Every action is re-validated here: the client only asks.
 */
public final class TerminalActions {
    public static final String HIRE = "hire";
    public static final String ACCEPT = "accept";
    public static final String ACCEPT_DIRECTIVE = "accept_directive";
    public static final String ABANDON = "abandon";
    public static final String FILE = "file";
    public static final String PAPERWORK = "paperwork";
    /** A memo was read to the end. number = memo id. */
    public static final String READ_MEMO = "read_memo";
    /** The form screen opened: starts the paperwork clock. arg = task id. */
    public static final String FORM_OPEN = "form_open";
    public static final String REROLL = "reroll";
    public static final String OVERTIME = "overtime";
    public static final String UNDO = "undo";
    public static final String CONTRIBUTE = "contribute";
    public static final String SYNTH = "synth";
    public static final String SYNTH_DEPOSIT = "synth_deposit";
    public static final String PICK_REWARD = "pick_reward";
    public static final String BUY = "buy";
    /** Standing orders: arg = item id, number = how many a day. */
    public static final String ORDER = "order";
    public static final String ORDER_STOP = "order_stop";
    public static final String SELL_SAMPLE = "sell_sample";
    /** Enchantment Catalog: arg "enchantment_id|level", number = how many books. */
    public static final String BUY_BOOK = "buy_book";
    /** Locator (Level 9, own desk only): arg = the target player's name. */
    public static final String LOCATE = "locate";
    public static final String VIEW = "view";
    public static final String CAMERA_VIEW = "camera_view";
    /** Fuel tank screen: number = vehicle entity id, arg = "goop|one", "bio|fill" and so on. No terminal needed. */
    public static final String VEHICLE_FUEL = "vehicle_fuel";
    /** Mayor screen button: number = mayor entity id. */
    public static final String MAYOR = "mayor";
    /** Round 21: a notice board's HAND IN button; number = the note's id, source = the board. */
    public static final String BOARD = "board";
    /** Territory Terminal GO: arg = destination id from the list the terminal showed. */
    public static final String TERRITORY_GO = "territory_go";
    /** Transit Pad screen: GO (arg = destination id), code entry, owner's code and name. Source = the pad. */
    public static final String TRANSIT_GO = "transit_go";
    public static final String TRANSIT_CODE = "transit_code";
    public static final String TRANSIT_SETCODE = "transit_setcode";
    public static final String TRANSIT_RENAME = "transit_rename";
    /** Temporal Reassembler (must be held): save here (arg = name), go / delete (number = spot index). */
    public static final String REASSEMBLE_SAVE = "reassemble_save";
    public static final String REASSEMBLE_GO = "reassemble_go";
    public static final String REASSEMBLE_DELETE = "reassemble_delete";
    /** Company Access Terminal: rename the village (arg = name), schedule a drill. Source = the terminal. */
    public static final String ACCESS_NAME = "access_name";
    public static final String ACCESS_DRILL = "access_drill";
    /** Vending machine: arg = snack id. */
    public static final String VEND = "vend";
    /** BENEFITS tab: arg = offer id. */
    public static final String BENEFIT = "benefit";
    public static final String DRONE_VIEW = "drone_view";

    /** How close you must stand to a terminal for its buttons to work. */
    private static final double REACH_SQR = 8 * 8;

    private TerminalActions() {}

    public static void handle(ServerPlayer player, TerminalActionPayload p) {
        BlockPos src = p.source();
        if (VEHICLE_FUEL.equals(p.action())) {
            vehicleFuel(player, p);
            return;
        }
        if (BOARD.equals(p.action())) {
            com.middlemanagement.town.RequestService.handIn(player, src, p.number());
            return;
        }
        if (MAYOR.equals(p.action())) {
            com.middlemanagement.outreach.MayorService.act(player, p.number());
            return;
        }
        if (VEND.equals(p.action())) {
            if (player.blockPosition().distSqr(src) <= REACH_SQR && player.level().getBlockState(src).is(ModBlocks.VENDING_MACHINE.get())) {
                com.middlemanagement.company.VendingMachineBlock.vend(player, p.arg());
            }
            return;
        }
        if (com.middlemanagement.research.ResearchService.isResearchAction(p.action())) {
            com.middlemanagement.research.ResearchService.act(player, p.action(), p.arg());
            return;
        }
        if (TERRITORY_GO.equals(p.action())) {
            if (player.blockPosition().distSqr(src) <= REACH_SQR && player.level().getBlockState(src).is(ModBlocks.TERRITORY_TERMINAL.get())) {
                com.middlemanagement.outreach.TerritoryService.go(player, src, p.arg());
            }
            return;
        }
        if (p.action().startsWith("reassemble_")) {
            if (!com.middlemanagement.reassembler.TemporalReassemblerItem.isHolding(player)) return;
            switch (p.action()) {
                case REASSEMBLE_SAVE -> com.middlemanagement.reassembler.ReassemblerService.save(player, p.arg());
                case REASSEMBLE_GO -> com.middlemanagement.reassembler.ReassemblerService.go(player, p.number());
                case REASSEMBLE_DELETE -> com.middlemanagement.reassembler.ReassemblerService.delete(player, p.number());
                default -> { }
            }
            return;
        }
        if (com.middlemanagement.outreach.AccessService.isAccessAction(p.action())) {
            if (player.blockPosition().distSqr(src) <= REACH_SQR && player.level().getBlockState(src).is(ModBlocks.ACCESS_TERMINAL.get())) {
                com.middlemanagement.outreach.AccessService.act(player, src, p.action(), p.arg());
            }
            return;
        }
        if (p.action().startsWith("transit_")) {
            boolean near = player.blockPosition().distSqr(src) <= REACH_SQR;
            boolean pad = player.level().getBlockState(src).is(ModBlocks.TRANSIT_PAD.get());
            boolean terminal = player.level().getBlockState(src).is(ModBlocks.TERRITORY_TERMINAL.get());
            if (!near || !(pad || terminal)) return;
            switch (p.action()) {
                case TRANSIT_GO -> { if (pad) com.middlemanagement.transit.PadService.go(player, src, p.arg()); }
                case TRANSIT_CODE -> com.middlemanagement.transit.PadService.enterCode(player, src, p.arg());
                case TRANSIT_SETCODE -> { if (pad) com.middlemanagement.transit.PadService.setCode(player, src, p.arg()); }
                case TRANSIT_RENAME -> { if (pad) com.middlemanagement.transit.PadService.rename(player, src, p.arg()); }
                default -> { }
            }
            return;
        }
        boolean fromBlock = !src.equals(BlockPos.ZERO);
        if (fromBlock && player.blockPosition().distSqr(src) > REACH_SQR) {
            return;
        }
        boolean atHiring = fromBlock && player.level().getBlockState(src).is(ModBlocks.HIRING_TERMINAL.get());
        boolean atOwnDesk = fromBlock && player.level().getBlockEntity(src) instanceof DeskComputerBlockEntity desk
                && desk.isOwner(player);
        boolean hasPager = !fromBlock && com.middlemanagement.item.PagerItem.isHolding(player);
        boolean pocket = !fromBlock && com.middlemanagement.item.PagerItem.isHoldingPocketComputer(player);
        boolean atChute = fromBlock && player.level().getBlockState(src).is(ModBlocks.INBOX_CHUTE.get());
        if (fromBlock && player.level().getBlockEntity(src) instanceof com.middlemanagement.machine.SynthesizerBlockEntity synth) {
            if (SYNTH.equals(p.action())) com.middlemanagement.machine.SynthesisService.synthesize(player, synth, p.arg(), p.number());
            else if (SYNTH_DEPOSIT.equals(p.action())) synth.depositAll(player);
            else if (UNDO.equals(p.action())) com.middlemanagement.economy.UndoService.undo(player);
            return;
        }
        // A promotion moves your desk up a floor while the old desk's screen is still open in front of you, so the
        // reward choice must not depend on which desk you're at: it is your own pending reward, whatever screen shows it.
        if (PICK_REWARD.equals(p.action())) {
            CareerService.pickReward(player, p.number());
            return;
        }
        if (!atHiring && !atOwnDesk && !hasPager && !atChute) {
            // Don't ignore the click in silence: say why, so a moved desk doesn't look like a broken one.
            if (fromBlock && player.level().getBlockEntity(src) instanceof DeskComputerBlockEntity) {
                CareerData mine = CareerService.get(player);
                player.sendSystemMessage(mine.desk != null
                        ? Component.translatable("middlemanagement.msg.desk_moved", mine.desk.getX(), mine.desk.getY(), mine.desk.getZ())
                                .withStyle(ChatFormatting.YELLOW)
                        : Component.translatable("middlemanagement.msg.not_your_desk").withStyle(ChatFormatting.YELLOW));
            }
            return;
        }
        switch (p.action()) {
            case HIRE -> {
                if (atHiring) CareerService.hire(player, src);
            }
            case ACCEPT -> CareerService.accept(player, p.number());
            case ACCEPT_DIRECTIVE -> CareerService.acceptDirective(player);
            case ABANDON -> CareerService.abandon(player, p.arg());
            case FILE -> CareerService.fileTask(player, p.arg(), atOwnDesk || atChute || pocket);
            case FORM_OPEN -> Paperwork.opened(player.getUUID(), p.arg());
            case READ_MEMO -> {
                Inbox.markRead(CareerService.get(player), p.number());
                CareerService.sync(player);
            }
            case PAPERWORK -> {
                // The typed code rides in "arg" after the task id: "<id>|<code>".
                int bar = p.arg().indexOf('|');
                if (bar > 0) CareerService.submitPaperwork(player, p.arg().substring(0, bar), p.arg().substring(bar + 1));
            }
            case REROLL -> CareerService.reroll(player);
            case OVERTIME -> CareerService.requestOvertime(player);
            case UNDO -> com.middlemanagement.economy.UndoService.undo(player);
            case CONTRIBUTE -> {
                if (atOwnDesk) com.middlemanagement.worldgen.TowerService.contributeToProject(player);
            }
            case PICK_REWARD -> CareerService.pickReward(player, p.number());
            case BUY -> {
                if (atOwnDesk || pocket) EconomyService.buy(player, p.arg(), p.number());
            }
            case ORDER -> {
                if (atOwnDesk || pocket) com.middlemanagement.economy.StandingOrders.add(player, p.arg(), p.number());
            }
            case ORDER_STOP -> {
                if (atOwnDesk || pocket) com.middlemanagement.economy.StandingOrders.remove(player, p.arg());
            }
            case BUY_BOOK -> {
                int bar = p.arg().indexOf('|');
                if ((atOwnDesk || pocket) && bar > 0) {
                    try {
                        EconomyService.buyBook(player, p.arg().substring(0, bar), Integer.parseInt(p.arg().substring(bar + 1)), p.number());
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            case SELL_SAMPLE -> {
                if (atOwnDesk || pocket) EconomyService.sellSample(player, p.arg());
            }
            case LOCATE -> {
                if (atOwnDesk) com.middlemanagement.tracking.LocatorService.locate(player, p.arg());
            }
            case VIEW -> {
                if (atOwnDesk) com.middlemanagement.tracking.LocatorService.startView(player, p.arg());
            }
            case CAMERA_VIEW -> {
                if (atOwnDesk) com.middlemanagement.outreach.CameraService.view(player, p.number());
            }
            case DRONE_VIEW -> {
                if (atOwnDesk) com.middlemanagement.outreach.CameraService.viewDrone(player);
            }
            case BENEFIT -> {
                if (atOwnDesk || pocket) com.middlemanagement.company.Benefits.buy(player, p.arg());
            }
            default -> { }
        }
    }

    private static void vehicleFuel(ServerPlayer player, TerminalActionPayload p) {
        if (!(player.level().getEntity(p.number()) instanceof com.middlemanagement.vehicle.SpeederEntity speeder)) return;
        if (speeder.distanceToSqr(player) > 64) return;
        int bar = p.arg().indexOf('|');
        if (bar <= 0) return;
        String kind = p.arg().substring(0, bar);
        speeder.refuel(player, kind, p.arg().endsWith("|fill"));
    }
}
