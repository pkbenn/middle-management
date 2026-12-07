package com.middlemanagement.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/** Overlay while seeing through another player's eyes: a company camera feed. */
public final class RemoteViewHud {
    private static final int GREEN = 0xFF33FF66;
    private static final int DIM = 0xFF1E9E44;
    private static final int RED = 0xFFFF4040;

    private RemoteViewHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientLocator.viewing() || mc.options.hideGui) return;
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        long t = ClientLocator.viewTicksIn();

        // Feed tint, scanlines and a rolling band.
        g.fill(0, 0, w, h, 0x1A2BFF5A);
        for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, 0x1C000000);
        int band = (int) ((t * 3) % (h + 40)) - 20;
        g.fill(0, Math.max(0, band), w, Math.min(h, band + 10), 0x0D66FF99);
        // Dark edges.
        for (int i = 0; i < 12; i++) {
            int a = (12 - i) * 6 << 24;
            g.fill(0, i, w, i + 1, a);
            g.fill(0, h - i - 1, w, h - i, a);
            g.fill(i, 0, i + 1, h, a);
            g.fill(w - i - 1, 0, w - i, h, a);
        }

        // Corner brackets.
        int m = 10, len = 22;
        bracket(g, m, m, len, 1, 1);
        bracket(g, w - m, m, len, -1, 1);
        bracket(g, m, h - m, len, 1, -1);
        bracket(g, w - m, h - m, len, -1, -1);

        // Centre reticle.
        int cx = w / 2, cy = h / 2;
        g.fill(cx - 8, cy, cx - 3, cy + 1, 0x9933FF66);
        g.fill(cx + 4, cy, cx + 9, cy + 1, 0x9933FF66);
        g.fill(cx, cy - 8, cx + 1, cy - 3, 0x9933FF66);
        g.fill(cx, cy + 4, cx + 1, cy + 9, 0x9933FF66);

        // Top left: REC and the feed name.
        int x = m + 8, y = m + 6;
        Component title = Component.translatable("middlemanagement.view.title", ClientLocator.viewTarget().toUpperCase(Locale.ROOT));
        Component feed = Component.translatable("middlemanagement.view.feed." + (ClientLocator.viewFeed().isEmpty() ? "player" : ClientLocator.viewFeed()));
        g.fill(x - 4, y - 3, x + Math.max(font.width(title), font.width(feed)) + 4, y + 33, 0x88000000);
        if ((t / 10) % 2 == 0) {
            g.fill(x, y + 1, x + 6, y + 7, RED);
        }
        g.drawString(font, "REC", x + 9, y, RED, false);
        g.drawString(font, title, x, y + 12, GREEN, false);
        g.drawString(font, feed, x, y + 23, GREEN, false);

        // Top right: time left.
        long left = (ClientLocator.viewTicksLeft() + 19) / 20;
        String clock = String.format("%02d:%02d", left / 60, left % 60);
        Component remaining = Component.translatable("middlemanagement.view.remaining", clock);
        g.fill(w - m - 12 - font.width(remaining), y - 3, w - m - 4, y + 10, 0x88000000);
        g.drawString(font, remaining, w - m - 8 - font.width(remaining), y, left <= 5 ? RED : GREEN, false);

        // Bottom left: what the company sees about them.
        Entity camera = mc.getCameraEntity();
        int by = h - m - 8 - 33;
        if (camera instanceof Player target && camera != mc.player) {
            Component pos = Component.translatable("middlemanagement.view.pos", target.getBlockX(), target.getBlockY(), target.getBlockZ());
            Component vitals = Component.translatable("middlemanagement.view.vitals",
                    String.format("%.0f", target.getHealth()), String.format("%.0f", target.getMaxHealth()));
            String held = target.getMainHandItem().isEmpty() ? "-" : target.getMainHandItem().getHoverName().getString();
            Component holding = Component.translatable("middlemanagement.view.holding", held);
            int bw = Math.max(font.width(pos), Math.max(font.width(vitals), font.width(holding)));
            g.fill(x - 4, by - 3, x + bw + 4, by + 31, 0x88000000);
            g.drawString(font, pos, x, by, GREEN, false);
            g.drawString(font, vitals, x, by + 11, target.getHealth() <= target.getMaxHealth() / 3 ? RED : GREEN, false);
            g.drawString(font, holding, x, by + 22, GREEN, false);
        } else if (camera != null && camera != mc.player) {
            Component pos = Component.translatable("middlemanagement.view.pos", camera.getBlockX(), camera.getBlockY(), camera.getBlockZ());
            Component kind = Component.translatable("middlemanagement.view.kind." + ClientLocator.viewFeed());
            int bw = Math.max(font.width(pos), font.width(kind));
            g.fill(x - 4, by + 8, x + bw + 4, by + 31, 0x88000000);
            g.drawString(font, pos, x, by + 11, GREEN, false);
            g.drawString(font, kind, x, by + 22, GREEN, false);
        } else {
            g.drawString(font, Component.translatable("middlemanagement.view.connecting"), x, by + 22, DIM, false);
        }

        // Bottom centre: how to leave.
        Component hint = Component.translatable("middlemanagement.view.hint", mc.options.keyShift.getTranslatedKeyMessage());
        g.fill((w - font.width(hint)) / 2 - 4, h - m - 17, (w + font.width(hint)) / 2 + 4, h - m - 4, 0x88000000);
        g.drawString(font, hint, (w - font.width(hint)) / 2, h - m - 14, GREEN, false);
    }

    private static void bracket(GuiGraphics g, int x, int y, int len, int dx, int dy) {
        int x2 = x + dx * len, y2 = y + dy * len;
        g.fill(Math.min(x, x2), Math.min(y, y + dy * 2), Math.max(x, x2), Math.max(y, y + dy * 2), 0xCC33FF66);
        g.fill(Math.min(x, x + dx * 2), Math.min(y, y2), Math.max(x, x + dx * 2), Math.max(y, y2), 0xCC33FF66);
    }
}
