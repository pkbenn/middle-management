package com.middlemanagement.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

/**
 * What a jammed feed shows: animated snow, rolling tear lines and NO SIGNAL. Closes itself after a few seconds.
 * id &gt; 0 is a camera number, 0 the Field Drone, anything else a generic feed.
 */
public class StaticScreen extends TerminalScreen {
    private static final int CELL = 3;
    private static final int LIFETIME = 120;
    private final int id;
    private final RandomSource noise = RandomSource.create();

    public StaticScreen(int id) {
        super(Component.translatable("middlemanagement.static.title"), BlockPos.ZERO);
        this.id = id;
    }

    private Component label() {
        if (id > 0) return Component.literal(String.format("CAM-%02d", id));
        if (id == 0) return Component.literal("DRONE");
        return Component.literal("FEED");
    }

    @Override
    public void tick() {
        super.tick();
        if (ticks > LIFETIME) onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xC0000000);
        g.fill(left - 6, top - 6, left + PANEL_W + 6, top + PANEL_H + 6, 0xFF2B2B26);
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xFF101010);
        // Snow: a fresh random grey for every cell, every frame.
        for (int y = top; y < top + PANEL_H; y += CELL) {
            for (int x = left; x < left + PANEL_W; x += CELL) {
                int v = noise.nextInt(256);
                if (v < 70) continue;
                int c = 0xFF000000 | (v << 16) | (v << 8) | v;
                g.fill(x, y, Math.min(x + CELL, left + PANEL_W), Math.min(y + CELL, top + PANEL_H), c);
            }
        }
        // Two tear bands rolling down at different speeds.
        for (int band = 0; band < 2; band++) {
            int h = 6 + band * 5;
            int y = top + Math.floorMod(ticks * (3 + band * 2) + band * 97, PANEL_H + h) - h;
            int shift = noise.nextInt(9) - 4;
            g.fill(left, Math.max(top, y), left + PANEL_W, Math.min(top + PANEL_H, y + h), 0x50FFFFFF);
            g.fill(left + Math.max(0, shift), Math.max(top, y + h / 2), left + PANEL_W + Math.min(0, shift),
                    Math.min(top + PANEL_H, y + h / 2 + 1), 0x90000000);
        }
        for (int y = top; y < top + PANEL_H; y += 2) g.fill(left, y, left + PANEL_W, y + 1, 0x30000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        text(g, label(), left + 8, top + 7, 0xFFFFFFFF);
        if (ticks / 10 % 2 == 0) {
            g.fill(left + PANEL_W - 14, top + 8, left + PANEL_W - 8, top + 14, 0xFFFF3030);
        }
        Component msg = Component.translatable("middlemanagement.static.no_signal");
        int w = font.width(msg) * 2 + 24;
        int cx = left + PANEL_W / 2;
        int cy = top + PANEL_H / 2;
        g.fill(cx - w / 2, cy - 14, cx + w / 2, cy + 14, 0xE0000000);
        g.pose().pushPose();
        g.pose().translate(cx - font.width(msg), cy - 8, 0);
        g.pose().scale(2.0F, 2.0F, 1.0F);
        g.drawString(font, msg, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
        Component sub = Component.translatable("middlemanagement.static.jammed");
        int sw = font.width(sub);
        g.fill(cx - sw / 2 - 6, cy + 16, cx + sw / 2 + 6, cy + 31, 0xE0000000);
        text(g, sub, cx - sw / 2, cy + 20, 0xFFBBBBBB);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        onClose();
        return true;
    }
}
