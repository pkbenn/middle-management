package com.middlemanagement.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** A green-screen text button: "[ ACCEPT ]", lit up when hovered. */
public class TerminalButton extends AbstractWidget {
    private final Runnable action;

    public TerminalButton(int x, int y, Component label, Runnable action) {
        super(x, y, Minecraft.getInstance().font.width("[ ") + Minecraft.getInstance().font.width(label)
                + Minecraft.getInstance().font.width(" ]"), 10, label);
        this.action = action;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean hot = isHoveredOrFocused() && active;
        if (hot) {
            g.fill(getX() - 1, getY() - 1, getX() + width + 1, getY() + height - 1, TerminalScreen.GREEN);
        }
        int color = !active ? TerminalScreen.DIM : hot ? TerminalScreen.BG : TerminalScreen.GREEN;
        g.drawString(Minecraft.getInstance().font, Component.literal("[ ").append(getMessage()).append(" ]"), getX(), getY(), color, false);
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        TerminalScreen.click(1.4F);
        action.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
