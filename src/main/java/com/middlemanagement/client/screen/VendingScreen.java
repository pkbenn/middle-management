package com.middlemanagement.client.screen;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.company.VendingMachineBlock;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Break-room vending machine: five snacks, credits (or one Goop each before credits unlock). */
public class VendingScreen extends TerminalScreen {
    private int seenVersion = -1;

    public VendingScreen(BlockPos source) {
        super(Component.translatable("middlemanagement.vending.title"), source);
    }

    private boolean credits() {
        CareerData d = ClientCareer.get();
        return d.hired && CareerLevels.hasShop(d.level);
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        for (int i = 0; i < VendingMachineBlock.SNACKS.length; i++) {
            VendingMachineBlock.Snack s = VendingMachineBlock.SNACKS[i];
            TerminalButton buy = new TerminalButton(0, top + 34 + i * 26, Component.translatable("middlemanagement.vending.buy"),
                    () -> send(TerminalActions.VEND, s.id(), 0));
            buy.setX(left + PANEL_W - 12 - buy.getWidth());
            buy.active = !credits() || ClientCareer.get().credits >= s.credits();
            addRenderableWidget(buy);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version()) rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        text(g, Component.translatable("middlemanagement.vending.title"), left + 10, top + 7, GREEN);
        Component wallet = credits()
                ? Component.translatable("middlemanagement.vending.wallet", String.format("%,d", ClientCareer.get().credits))
                : Component.translatable("middlemanagement.vending.goop_mode");
        text(g, wallet, left + PANEL_W - 10 - font.width(wallet), top + 7, AMBER);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        for (int i = 0; i < VendingMachineBlock.SNACKS.length; i++) {
            VendingMachineBlock.Snack s = VendingMachineBlock.SNACKS[i];
            int y = top + 28 + i * 26;
            g.renderItem(new ItemStack(s.item().get()), left + 14, y + 2);
            text(g, Component.translatable("item.middlemanagement." + s.id()), left + 36, y, GREEN);
            text(g, Component.translatable("middlemanagement.vending.desc." + s.id()), left + 36, y + 10, DIM);
            Component price = credits() ? Component.literal(String.format("%,d CR", s.credits())) : Component.translatable("middlemanagement.vending.one_goop");
            text(g, price, left + PANEL_W - 70 - font.width(price), y + 5, AMBER);
        }
    }
}
