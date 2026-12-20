package com.middlemanagement.client;

import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Small list of active tasks in the top-left corner, under the JJK HUD if there is one (bottom-left by client config). */
public final class TaskTrackerHud {
    private static final int GREEN = 0xFF33FF66;
    private static final int DIM = 0xFF1E9E44;

    private TaskTrackerHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        CareerData data = ClientCareer.get();
        if (mc.player == null || mc.options.hideGui || ClientLocator.viewing() || mc.screen != null || !data.hired) return;
        Font font = mc.font;
        int x = 4;
        int width = 0;
        for (ActiveTask t : data.active) {
            width = Math.max(width, font.width(TaskText.title(t)) + font.width(" ") + font.width(TaskText.progress(t, mc.player)));
        }
        width = Math.max(width, font.width(Component.translatable(CareerLevels.titleKey(data.level))) + 30);
        Component refresh = Component.translatable("middlemanagement.hud.new_tasks",
                TaskText.clock((24000 - mc.level.getDayTime() % 24000) * 50));   // the board refreshes each Minecraft day
        width = Math.max(width, font.width(refresh));
        int height = 22 + data.active.size() * 10;
        // Top-left goes under the JJK sorcerer HUD when that's there; bottom-left sits just above the hotbar line.
        int y = com.middlemanagement.ClientConfig.hudBottom() ? g.guiHeight() - height - 18 : Math.max(4, JjkHudSpot.bottom() + 6);
        g.fill(x - 2, y - 2, x + width + 4, y + height, 0x88000000);
        g.drawString(font, Component.translatable("middlemanagement.hud.header", data.level,
                Component.translatable(CareerLevels.titleKey(data.level))), x, y, GREEN, false);
        y += 12;
        for (ActiveTask t : data.active) {
            Component title = TaskText.title(t);
            g.drawString(font, title, x, y, t.objectiveDone() ? GREEN : DIM, false);
            g.drawString(font, TaskText.progress(t, mc.player), x + font.width(title) + font.width(" "), y, 0xFFCCCCCC, false);
            y += 10;
        }
        g.drawString(font, refresh, x, y, DIM, false);
    }
}
