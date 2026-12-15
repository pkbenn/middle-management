package com.middlemanagement.client.screen;

import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.gear.ArmorStationBlockEntity;
import com.middlemanagement.gear.ArmorStationMenu;
import com.middlemanagement.gear.Infusion;
import com.middlemanagement.gear.Module;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.gear.SynergyArmorItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Armor Station, drawn in the green-screen style of the company terminals. Left: the four station slots with their
 * buttons. Right: what the Synergy piece is made of, its modules and the fuel table. Bottom: the piece's charge, the
 * station's tank and the credit billing switch, then the player's inventory.
 */
public class ArmorStationScreen extends AbstractContainerScreen<ArmorStationMenu> {
    private static final int MID_X = 32, RIGHT_X = 118, BAR_X = 130, BAR_W = ArmorStationMenu.WIDTH - BAR_X - 8;
    private static final int CHARGE_Y = 118, TANK_Y = 129, BILL_Y = 141;
    private boolean lastBilling;
    private String lastSuitKey = "";

    public ArmorStationScreen(ArmorStationMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = ArmorStationMenu.WIDTH;
        imageHeight = ArmorStationMenu.HEIGHT;
    }

    private static boolean billing() {
        return SuitPower.billing(ClientCareer.get());
    }

    @Override
    protected void init() {
        super.init();
        lastBilling = billing();
        lastSuitKey = suitKey();
        int x = leftPos, y = topPos;
        addRenderableWidget(new TerminalButton(x + MID_X, y + ArmorStationMenu.DONOR_Y + 11,
                Component.translatable("middlemanagement.station.infuse"), () -> press(ArmorStationMenu.BUTTON_INFUSE)));
        addRenderableWidget(new TerminalButton(x + MID_X, y + ArmorStationMenu.MODULE_Y + 11,
                Component.translatable("middlemanagement.station.install"), () -> press(ArmorStationMenu.BUTTON_INSTALL)));
        List<Module> modules = SynergyArmorItem.modules(menu.suit());
        for (int i = 0; i < modules.size() && i < Module.PER_PIECE; i++) {
            int button = i == 0 ? ArmorStationMenu.BUTTON_REMOVE_FIRST : ArmorStationMenu.BUTTON_REMOVE_SECOND;
            TerminalButton remove = new TerminalButton(0, y + 61 + i * 10, Component.literal("X"), () -> press(button));
            remove.setX(x + imageWidth - 8 - remove.getWidth());
            addRenderableWidget(remove);
        }
        addRenderableWidget(new TerminalButton(x + 8, y + BILL_Y,
                Component.translatable(lastBilling ? "middlemanagement.station.billing_button_on" : "middlemanagement.station.billing_button_off",
                        String.format("%,d", SuitPower.creditsPerCharge())),
                () -> press(ArmorStationMenu.BUTTON_BILLING)));
    }

    private String suitKey() {
        ItemStack suit = menu.suit();
        return suit.isEmpty() ? "" : suit.getItem() + "|" + SynergyArmorItem.modules(suit);
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (billing() != lastBilling || !suitKey().equals(lastSuitKey)) rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        TerminalScreen.drawMonitor(g, x, y, imageWidth, imageHeight, (System.currentTimeMillis() % 3_600_000L) / 50.0F);
        g.fill(x + 6, y + 15, x + imageWidth - 6, y + 16, TerminalScreen.DIM);
        g.fill(x + 6, y + 114, x + imageWidth - 6, y + 115, TerminalScreen.DIM);
        g.fill(x + 6, y + ArmorStationMenu.INV_Y - 5, x + imageWidth - 6, y + ArmorStationMenu.INV_Y - 4, TerminalScreen.DIM);
        for (Slot slot : menu.slots) {
            int sx = x + slot.x - 1, sy = y + slot.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, TerminalScreen.DIM);
            g.fill(sx, sy, sx + 17, sy + 17, 0xFF0B3A1A);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF020A05);
        }
        ItemStack suit = menu.suit();
        bar(g, x + BAR_X, y + CHARGE_Y, suit.getItem() instanceof SynergyArmorItem ? (float) SuitPower.charge(suit) / SuitPower.capacity(suit) : 0);
        bar(g, x + BAR_X, y + TANK_Y, (float) menu.tankCharge() / ArmorStationBlockEntity.TANK_CAPACITY_CHARGE);
    }

    private static void bar(GuiGraphics g, int x, int y, float fill) {
        g.fill(x, y, x + BAR_W, y + 7, TerminalScreen.DIM);
        g.fill(x + 1, y + 1, x + BAR_W - 1, y + 6, 0xFF020A05);
        int filled = Math.round((BAR_W - 2) * Math.max(0, Math.min(1, fill)));
        if (filled > 0) g.fill(x + 1, y + 1, x + 1 + filled, y + 6, TerminalScreen.GREEN);
    }

    private void line(GuiGraphics g, Component text, int x, int y, int color, int maxWidth) {
        g.drawString(font, font.plainSubstrByWidth(text.getString(), maxWidth), x, y, color, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, Component.translatable("middlemanagement.station.header"), 8, 4, TerminalScreen.DIM, false);
        int midW = RIGHT_X - MID_X - 4;
        line(g, Component.translatable("middlemanagement.station.slot_suit"), MID_X, ArmorStationMenu.SUIT_Y + 4, TerminalScreen.DIM, midW);
        line(g, Component.translatable("middlemanagement.station.slot_donor"), MID_X, ArmorStationMenu.DONOR_Y + 1, TerminalScreen.DIM, midW);
        line(g, Component.translatable("middlemanagement.station.slot_module"), MID_X, ArmorStationMenu.MODULE_Y + 1, TerminalScreen.DIM, midW);
        line(g, Component.translatable("middlemanagement.station.slot_fuel"), MID_X, ArmorStationMenu.FUEL_Y + 4, TerminalScreen.DIM, midW);

        int rightW = imageWidth - RIGHT_X - 8;
        ItemStack suit = menu.suit();
        if (!(suit.getItem() instanceof SynergyArmorItem)) {
            int y = 19;
            for (var l : font.split(Component.translatable("middlemanagement.station.empty"), rightW)) {
                g.drawString(font, l, RIGHT_X, y, TerminalScreen.GREEN, false);
                y += 10;
            }
        } else {
            line(g, suit.getHoverName(), RIGHT_X, 19, TerminalScreen.AMBER, rightW);
            Infusion inf = Infusion.get(suit);
            float armor = Infusion.frameArmor(suit) + (inf == null ? 0 : inf.armor());
            float tough = Infusion.frameToughness(suit) + (inf == null ? 0 : inf.toughness());
            line(g, Component.translatable("middlemanagement.station.stats", fmt(armor), fmt(tough)), RIGHT_X, 29, TerminalScreen.GREEN, rightW);
            Component infused = inf == null ? Component.translatable("middlemanagement.station.not_infused")
                    : Component.translatable("middlemanagement.station.infused_with", inf.donorName());
            line(g, infused, RIGHT_X, 39, TerminalScreen.DIM, rightW);
            List<Module> modules = SynergyArmorItem.modules(suit);
            line(g, Component.translatable("middlemanagement.station.modules", modules.size(), Module.PER_PIECE, SuitPower.maxDraw(suit)),
                    RIGHT_X, 51, TerminalScreen.DIM, rightW);
            for (int i = 0; i < Module.PER_PIECE; i++) {
                Component name = i < modules.size() ? Component.translatable("middlemanagement.module." + modules.get(i).id() + ".short")
                        : Component.translatable("middlemanagement.station.module_empty");
                line(g, Component.literal((i + 1) + ". ").append(name), RIGHT_X, 61 + i * 10,
                        i < modules.size() ? TerminalScreen.GREEN : TerminalScreen.DIM, rightW - 22);
            }
        }
        line(g, Component.translatable("middlemanagement.station.fuel_head"), RIGHT_X, 85, TerminalScreen.DIM, rightW);
        line(g, Component.translatable("middlemanagement.station.fuel_line1"), RIGHT_X, 95, TerminalScreen.GREEN, rightW);
        line(g, Component.translatable("middlemanagement.station.fuel_line2"), RIGHT_X, 104, TerminalScreen.GREEN, rightW);

        line(g, Component.translatable("middlemanagement.station.charge",
                suit.getItem() instanceof SynergyArmorItem ? SuitPower.charge(suit) / SuitPower.UNITS : 0,
                suit.getItem() instanceof SynergyArmorItem ? SuitPower.capacity(suit) / SuitPower.UNITS : SuitPower.PIECE_CAPACITY_CHARGE),
                8, CHARGE_Y, TerminalScreen.GREEN, BAR_X - 12);
        line(g, Component.translatable("middlemanagement.station.tank", String.format("%,d", menu.tankCharge()),
                String.format("%,d", ArmorStationBlockEntity.TANK_CAPACITY_CHARGE)), 8, TANK_Y, TerminalScreen.GREEN, BAR_X - 12);
    }

    private static String fmt(float v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format("%.1f", v);
    }
}
