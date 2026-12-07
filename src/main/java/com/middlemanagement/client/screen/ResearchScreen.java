package com.middlemanagement.client.screen;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.gear.Module;
import com.middlemanagement.research.ResearchService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

/** Talking to Dr. Pike: the current field test, its progress and reward, and the spare-parts table. */
public class ResearchScreen extends TerminalScreen {
    private static final EquipmentSlot[] PIECES = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.HEAD, EquipmentSlot.CHEST};
    private final int entityId;
    private int seenVersion = -1;
    private boolean spares;

    public ResearchScreen(int entityId) {
        super(Component.translatable("middlemanagement.research.title"), BlockPos.ZERO);
        this.entityId = entityId;
    }

    private CareerData data() {
        return ClientCareer.get();
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        CareerData d = data();
        int done = ResearchService.done(d);
        int bottom = top + PANEL_H - 22;
        addRenderableWidget(new TerminalButton(left + 12, bottom, Component.translatable("middlemanagement.research.bye"), this::onClose));
        if (done >= 1) {
            TerminalButton toggle = new TerminalButton(0, bottom, Component.translatable(spares ? "middlemanagement.research.back" : "middlemanagement.research.spares"),
                    () -> { spares = !spares; rebuildWidgets(); });
            toggle.setX(left + PANEL_W / 2 - toggle.getWidth() / 2);
            addRenderableWidget(toggle);
        }
        if (spares) {
            initSpares(d);
            return;
        }
        if (done < ResearchService.STEPS) {
            TerminalButton claim = new TerminalButton(0, bottom, Component.translatable(done == 2 ? "middlemanagement.research.hand_in" : "middlemanagement.research.claim"),
                    () -> send(ResearchService.CLAIM, "", entityId));
            claim.setX(left + PANEL_W - 12 - claim.getWidth());
            claim.active = minecraft != null && minecraft.player != null && ResearchService.ready(d, minecraft.player);
            addRenderableWidget(claim);
        }
    }

    private int spareRowY(int i) {
        return top + 40 + i * 13;
    }

    private void initSpares(CareerData d) {
        boolean shop = d.level >= CareerLevels.CREDITS_LEVEL;
        int i = 0;
        for (Module m : Module.values()) {
            if (!ResearchService.forSale(d, m)) continue;
            TerminalButton buy = new TerminalButton(0, spareRowY(i), Component.translatable("middlemanagement.research.buy"),
                    () -> send(ResearchService.BUY, m.id(), entityId));
            buy.setX(left + PANEL_W - 12 - buy.getWidth());
            buy.active = shop && d.credits >= com.middlemanagement.department.DepartmentService.modulePrice(d, ResearchService.modulePrice(d.level));
            addRenderableWidget(buy);
            i++;
        }
        int x = left + 14;
        int y = spareRowY(i) + 18;
        for (EquipmentSlot slot : PIECES) {
            if (!ResearchService.earned(d, slot)) continue;
            TerminalButton b = new TerminalButton(x, y, Component.translatable("middlemanagement.synergy.slot." + slot.getName()),
                    () -> send(ResearchService.REISSUE, slot.getName(), entityId));
            b.active = shop && d.credits >= ResearchService.reissuePrice(d.level);
            addRenderableWidget(b);
            x += b.getWidth() + 6;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version() || ticks % 20 == 0) rebuildWidgets();
        if (minecraft != null && minecraft.player != null && minecraft.level != null) {
            var e = minecraft.level.getEntity(entityId);
            if (e == null || e.distanceToSqr(minecraft.player) > 100) onClose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CareerData d = data();
        int done = ResearchService.done(d);
        text(g, Component.translatable("middlemanagement.research.header"), left + 10, top + 7, GREEN);
        Component count = done < ResearchService.STEPS
                ? Component.translatable("middlemanagement.research.count", done + 1, ResearchService.STEPS)
                : Component.translatable("middlemanagement.research.complete");
        text(g, count, left + PANEL_W - 10 - font.width(count), top + 7, DIM);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        if (spares) {
            renderSpares(g, d);
            return;
        }
        int y = top + 26;
        if (!d.hired || d.level < ResearchService.GATE[0]) {
            wrapped(g, quote("middlemanagement.research.early", ResearchService.GATE[0]), left + 14, y, PANEL_W - 28, AMBER);
            return;
        }
        if (done >= ResearchService.STEPS) {
            wrapped(g, quote("middlemanagement.research.done"), left + 14, y, PANEL_W - 28, AMBER);
            return;
        }
        String key = "middlemanagement.research.step" + (done + 1);
        if (d.level < ResearchService.GATE[done]) {
            wrapped(g, quote("middlemanagement.research.wait", ResearchService.GATE[done]), left + 14, y, PANEL_W - 28, AMBER);
            return;
        }
        y = wrapped(g, quote(key + ".say"), left + 14, y, PANEL_W - 28, AMBER);
        y += 8;
        text(g, Component.translatable("middlemanagement.research.objective"), left + 14, y, DIM);
        y += 12;
        y = wrapped(g, Component.translatable(key + ".goal", ResearchService.KILLS), left + 18, y, PANEL_W - 36, GREEN);
        y += 4;
        int[] p = minecraft != null && minecraft.player != null ? ResearchService.progress(d, minecraft.player) : new int[]{0, 1};
        boolean met = p[0] >= p[1];
        text(g, Component.translatable("middlemanagement.research.progress", Math.min(p[0], p[1]), p[1]), left + 18, y, met ? GREEN : AMBER);
        y += 14;
        text(g, Component.translatable("middlemanagement.research.reward"), left + 14, y, DIM);
        y += 12;
        wrapped(g, Component.translatable(key + ".reward"), left + 18, y, PANEL_W - 36, GREEN);
    }

    private void renderSpares(GuiGraphics g, CareerData d) {
        int y = top + 26;
        Component head = d.level >= CareerLevels.CREDITS_LEVEL
                ? Component.translatable("middlemanagement.research.spares_head", String.format("%,d", com.middlemanagement.department.DepartmentService.modulePrice(d, ResearchService.modulePrice(d.level))))
                : Component.translatable("middlemanagement.research.spares_locked", CareerLevels.CREDITS_LEVEL);
        text(g, head, left + 14, y, DIM);
        int i = 0;
        for (Module m : Module.values()) {
            if (!ResearchService.forSale(d, m)) continue;
            int ry = spareRowY(i) + 1;
            text(g, Component.translatable("item.middlemanagement.module_" + m.id()), left + 18, ry, GREEN);
            Component fits = Component.translatable("middlemanagement.synergy.slot." + m.slot.getName());
            text(g, fits, left + 18 + 110, ry, DIM);
            i++;
        }
        int ry = spareRowY(i) + 6;
        text(g, Component.translatable("middlemanagement.research.reissue_head", String.format("%,d", ResearchService.reissuePrice(d.level))), left + 14, ry, DIM);
    }

    private static Component quote(String key, Object... args) {
        return Component.literal("\"").append(Component.translatable(key, args)).append("\"");
    }
}
