package com.middlemanagement.client.screen;

import com.middlemanagement.network.TerminalActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * The look shared by every company terminal: a dark green CRT with scan lines, phosphor-green text and a blinking
 * cursor. Minecraft's own font is already pixelated, which gives the "Fallout terminal, but Minecraft" feel.
 */
public abstract class TerminalScreen extends net.minecraft.client.gui.screens.Screen {
    public static final int BG = 0xFF04140A;
    public static final int GREEN = 0xFF33FF66;
    public static final int DIM = 0xFF1E8E3E;
    public static final int AMBER = 0xFFFFC94A;
    public static final int RED = 0xFFFF5555;
    /** Panel size: as big as the window allows, between 340 x 230 and 460 x 300. */
    protected int PANEL_W = 340;
    protected int PANEL_H = 230;

    protected final BlockPos source;
    protected int left;
    protected int top;
    protected int ticks;

    protected TerminalScreen(Component title, BlockPos source) {
        super(title);
        this.source = source;
    }

    @Override
    protected void init() {
        PANEL_W = Math.max(Math.min(340, width - 12), Math.min(460, width - 24));
        PANEL_H = Math.max(Math.min(230, height - 12), Math.min(300, height - 24));
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
    }

    @Override
    public void tick() {
        if (ticks == 0) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(com.middlemanagement.registry.ModSounds.TERMINAL_BOOT.get(), 1.0F, 0.3F));
        ticks++;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xC0000000);
        // Bezel, screen, and scan lines.
        g.fill(left - 6, top - 6, left + PANEL_W + 6, top + PANEL_H + 6, 0xFF2B2B26);
        g.fill(left - 2, top - 2, left + PANEL_W + 2, top + PANEL_H + 2, 0xFF0E3A1C);
        g.fill(left, top, left + PANEL_W, top + PANEL_H, BG);
        for (int y = top; y < top + PANEL_H; y += 2) {
            g.fill(left, y, left + PANEL_W, y + 1, 0x18000000);
        }
        // A faint bright band that rolls down the screen, like an old monitor.
        int band = top + (ticks * 2 % (PANEL_H + 20)) - 10;
        g.fill(left, Math.max(top, band), left + PANEL_W, Math.min(top + PANEL_H, band + 6), 0x0A33FF66);
    }

    protected void text(GuiGraphics g, Component text, int x, int y, int color) {
        g.drawString(font, text, x, y, color, false);
    }

    /** Draws wrapped text and returns the y below it. */
    protected int wrapped(GuiGraphics g, Component text, int x, int y, int maxWidth, int color) {
        List<FormattedCharSequence> lines = font.split(FormattedText.composite(text), maxWidth);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    protected boolean cursorOn() {
        return (ticks / 8) % 2 == 0;
    }

    protected void send(String action, String arg, int number) {
        PacketDistributor.sendToServer(new TerminalActionPayload(source, action, arg, number));
    }

    public static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(com.middlemanagement.registry.ModSounds.TERMINAL_CLICK.get(), pitch * 0.7F, 0.35F));
    }
}
