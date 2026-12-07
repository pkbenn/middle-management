package com.middlemanagement.client.screen;

import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Talking to a company village's mayor: what they say, the current errand, and a HAND IN button. */
public class MayorScreen extends TerminalScreen {
    private static final int DISCOUNT_PER_STEP = com.middlemanagement.outreach.MayorService.DISCOUNT_PER_STEP;
    private static final int STEPS = 5;
    private final int entityId;
    private int seenVersion = -1;

    public MayorScreen(int entityId) {
        super(Component.translatable("middlemanagement.mayor.title"), BlockPos.ZERO);
        this.entityId = entityId;
    }

    private CompoundTag view() {
        return ClientCareer.get().company.getCompound("mayor");
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        CompoundTag v = view();
        int step = v.getInt("step");
        if (step < STEPS) {
            boolean ready = v.getInt("progress") >= v.getInt("need");
            TerminalButton b = new TerminalButton(0, top + PANEL_H - 22, Component.translatable("middlemanagement.mayor.step" + (step + 1) + ".button"),
                    () -> send(TerminalActions.MAYOR, "", entityId));
            b.setX(left + PANEL_W - 12 - b.getWidth());
            b.active = ready;
            addRenderableWidget(b);
        }
        TerminalButton close = new TerminalButton(left + 12, top + PANEL_H - 22, Component.translatable("middlemanagement.mayor.bye"), this::onClose);
        addRenderableWidget(close);
    }

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version()) rebuildWidgets();
        if (minecraft != null && minecraft.player != null && minecraft.level != null) {
            var e = minecraft.level.getEntity(entityId);
            if (e == null || e.distanceToSqr(minecraft.player) > 100) onClose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CompoundTag v = view();
        int step = v.getInt("step");
        Component header = Component.translatable("middlemanagement.mayor.header", v.getString("mayor").toUpperCase(), v.getString("village").toUpperCase());
        text(g, header, left + 10, top + 7, GREEN);
        if (step < STEPS) {
            Component count = Component.translatable("middlemanagement.mayor.errand", step + 1, STEPS);
            text(g, count, left + PANEL_W - 10 - font.width(count), top + 7, DIM);
        }
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        int y = top + 26;
        String key = step < STEPS ? "middlemanagement.mayor.step" + (step + 1) : "middlemanagement.mayor.done";
        y = wrapped(g, Component.literal("\"").append(Component.translatable(key + ".say")).append("\""), left + 14, y, PANEL_W - 28, AMBER);
        if (step < STEPS) {
            y += 10;
            text(g, Component.translatable("middlemanagement.mayor.objective"), left + 14, y, DIM);
            y += 12;
            y = wrapped(g, Component.translatable(key + ".goal", v.getInt("need")), left + 18, y, PANEL_W - 36, GREEN);
            y += 4;
            int progress = Math.min(v.getInt("progress"), v.getInt("need"));
            text(g, Component.translatable("middlemanagement.mayor.progress", progress, v.getInt("need")), left + 18, y,
                    progress >= v.getInt("need") ? GREEN : AMBER);
            y += 14;
            String reward = step == STEPS - 1 ? "middlemanagement.mayor.reward_last" : "middlemanagement.mayor.reward";
            y = wrapped(g, Component.translatable(v.getBoolean("repeat") ? reward + "_repeat" : reward,
                    DISCOUNT_PER_STEP), left + 14, y, PANEL_W - 28, DIM);
        }
        y += 6;
        int discount = v.getInt("discount");
        if (discount > 0) {
            text(g, Component.translatable("middlemanagement.mayor.discount", discount), left + 14, y, AMBER);
        }
    }
}
