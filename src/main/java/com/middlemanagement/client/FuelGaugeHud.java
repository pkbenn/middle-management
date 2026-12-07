package com.middlemanagement.client;

import com.middlemanagement.vehicle.SpeederEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** A fuel bar above the hotbar while you ride a speeder. */
public final class FuelGaugeHud {
    private FuelGaugeHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof SpeederEntity speeder)) return;
        int fuel = speeder.fuel();
        int w = 120, h = 5;
        int x = g.guiWidth() / 2 - w / 2;
        int y = g.guiHeight() - 60;
        float part = fuel / (float) SpeederEntity.MAX_FUEL;
        int color = part < 1 / 6F ? 0xFFFF5555 : part < 1 / 3F ? 0xFFFFC94A : 0xFF33FF66;
        if (fuel > 0 && part < 1 / 6F && (mc.player.tickCount / 10) % 2 == 0) color = 0xFF802020;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0000000);
        g.fill(x, y, x + Math.round(w * part), y + h, color);
        int secs = fuel / 20;
        Component label = fuel > 0
                ? Component.translatable("middlemanagement.fuel.hud", secs / 60 + ":" + String.format("%02d", secs % 60))
                : Component.translatable("middlemanagement.speeder.empty");
        g.drawString(mc.font, label, g.guiWidth() / 2 - mc.font.width(label) / 2, y - 10, color, true);
    }
}
