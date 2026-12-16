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
        drawMonitor(g, left, top, PANEL_W, PANEL_H, ticks + partialTick);
    }

    /**
     * The company monitor round a screen area: a beige plastic case lit from the top left like the terminal blocks,
     * a recessed glass well, screws, a model plate and a power light, then the phosphor screen itself with a vignette,
     * scan lines, a soft glare and the bright band that rolls down it.
     */
    public static void drawMonitor(GuiGraphics g, int left, int top, int w, int h, float time) {
        final int b = 10;
        int x0 = left - b, y0 = top - b, x1 = left + w + b, y1 = top + h + b + 4;
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF141412);
        g.fill(x0, y0, x1, y1, 0xFFC6BC9E);
        g.fillGradient(x0, y0, x1, y1, 0x14FFFFFF, 0x22000000);
        g.fill(x0, y0, x1, y0 + 1, 0xFFE8E0C8);
        g.fill(x0, y0, x0 + 1, y1, 0xFFE8E0C8);
        g.fill(x0, y1 - 1, x1, y1, 0xFF7E7560);
        g.fill(x1 - 1, y0, x1, y1, 0xFF7E7560);
        for (int[] s : new int[][] {{x0 + 3, y0 + 3}, {x1 - 6, y0 + 3}, {x0 + 3, y1 - 6}, {x1 - 6, y1 - 6}}) {
            g.fill(s[0], s[1], s[0] + 3, s[1] + 3, 0xFF8E856C);
            g.fill(s[0] + 1, s[1], s[0] + 2, s[1] + 3, 0xFF5C5544);
            g.fill(s[0], s[1], s[0] + 1, s[1] + 1, 0xFFE8E0C8);
        }
        // Recessed well: shadow on the top and left, catch-light on the bottom and right, then black glass edge.
        g.fill(left - 3, top - 3, left + w + 3, top + h + 3, 0xFFE2DAC0);
        g.fill(left - 3, top - 3, left + w + 2, top + h + 2, 0xFF6A624E);
        g.fill(left - 2, top - 2, left + w + 2, top + h + 2, 0xFF0A0E0B);
        g.fill(left, top, left + w, top + h, BG);
        // Phosphor glow from the middle, darker corners (vignette).
        g.fillGradient(left, top, left + w, top + h / 2, 0x00000000, 0x1033FF66);
        g.fillGradient(left, top + h / 2, left + w, top + h, 0x1033FF66, 0x00000000);
        for (int i = 0; i < 6; i++) {
            int a = (6 - i) * 7 << 24;
            g.fill(left + i, top + i, left + w - i, top + i + 1, a);
            g.fill(left + i, top + h - i - 1, left + w - i, top + h - i, a);
            g.fill(left + i, top + i + 1, left + i + 1, top + h - i - 1, a);
            g.fill(left + w - i - 1, top + i + 1, left + w - i, top + h - i - 1, a);
        }
        for (int y = top; y < top + h; y += 2) {
            g.fill(left, y, left + w, y + 1, 0x18000000);
        }
        // A soft glare across the top third of the glass.
        g.fillGradient(left + 2, top + 2, left + w * 2 / 3, top + h / 4, 0x0EFFFFFF, 0x00FFFFFF);
        // A faint bright band that rolls down the screen, like an old monitor.
        int band = top + ((int) (time * 2) % (h + 20)) - 10;
        g.fill(left, Math.max(top, band), left + w, Math.min(top + h, band + 6), 0x0A33FF66);
        // Model plate on the chin, embossed, and the power light.
        var font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(left + 2, top + h + 6, 0);
        g.pose().scale(0.5F, 0.5F, 1.0F);
        g.drawString(font, "COMPANY TERMINAL  MODEL 12", 0, 1, 0xFFE8E0C8, false);
        g.drawString(font, "COMPANY TERMINAL  MODEL 12", 0, 0, 0xFF6A624E, false);
        g.pose().popPose();
        int pulse = 150 + (int) (60 * Math.sin(time * 0.15F));
        int lx = left + w - 6, ly = top + h + 6;
        g.fill(lx - 1, ly - 1, lx + 5, ly + 3, 0xFF5C5544);
        g.fill(lx, ly, lx + 4, ly + 2, 0xFF000000 | (pulse / 3) << 16 | pulse << 8 | (pulse / 2));
        g.fill(lx, ly, lx + 2, ly + 1, 0x80FFFFFF);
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
