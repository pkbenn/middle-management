package com.middlemanagement.client.screen;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.gear.Module;
import com.middlemanagement.research.BottomDrawer;
import com.middlemanagement.research.ResearchService;
import com.middlemanagement.research.Tooling;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

/** Talking to Dr. Pike: the current field test, its progress and reward, the spare-parts table, and his filing project. */
public class ResearchScreen extends TerminalScreen {
    private static final EquipmentSlot[] PIECES = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.HEAD, EquipmentSlot.CHEST};
    private final int entityId;
    private int seenVersion = -1;
    private boolean spares;
    /** Showing the filing cabinet project instead of the field tests. */
    private boolean drawer;
    /** Showing the Goop-Forged tooling program. */
    private boolean tooling;

    /** Opens on the tooling program (screenshots). */
    public ResearchScreen withTooling() {
        tooling = true;
        return this;
    }

    public ResearchScreen(int entityId) {
        super(Component.translatable("middlemanagement.research.title"), BlockPos.ZERO);
        this.entityId = entityId;
    }

    /** Opens on the filing cabinet project (screenshots). */
    public ResearchScreen withDrawer() {
        drawer = true;
        return this;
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
        boolean aside = spares || drawer || tooling;
        if (done >= 1 || aside) {
            TerminalButton toggle = new TerminalButton(0, bottom, Component.translatable(aside ? "middlemanagement.research.back" : "middlemanagement.research.spares"),
                    () -> { spares = !aside; drawer = false; tooling = false; rebuildWidgets(); });
            toggle.setX(left + PANEL_W / 2 - toggle.getWidth() / 2);
            addRenderableWidget(toggle);
        }
        if (spares) {
            initSpares(d);
            return;
        }
        if (tooling) {
            if (Tooling.done(d) >= Tooling.STEPS) return;
            TerminalButton claim = new TerminalButton(0, bottom, Component.translatable("middlemanagement.research.hand_in"), () -> send(Tooling.CLAIM, "", entityId));
            claim.setX(left + PANEL_W - 12 - claim.getWidth());
            claim.active = minecraft != null && minecraft.player != null && Tooling.ready(d, minecraft.player);
            addRenderableWidget(claim);
            return;
        }
        if (drawer) {
            if (BottomDrawer.done(d) >= BottomDrawer.steps()) return;
            TerminalButton claim = new TerminalButton(0, bottom, Component.translatable(BottomDrawer.done(d) == 1 ? "middlemanagement.research.claim" : "middlemanagement.research.hand_in"),
                    () -> send(BottomDrawer.CLAIM, "", entityId));
            claim.setX(left + PANEL_W - 12 - claim.getWidth());
            claim.active = minecraft != null && minecraft.player != null && BottomDrawer.ready(d, minecraft.player);
            addRenderableWidget(claim);
            return;
        }
        if (d.hired && d.level >= BottomDrawer.GATE[0]) {
            addRenderableWidget(new TerminalButton(left + 12, bottom - 14, Component.translatable("middlemanagement.drawer.ask"),
                    () -> { drawer = true; rebuildWidgets(); }));
        }
        if (d.hired && d.level >= Tooling.GATE[0]) {
            addRenderableWidget(new TerminalButton(left + 12, bottom - 28, Component.translatable("middlemanagement.tooling.ask"),
                    () -> { tooling = true; rebuildWidgets(); }));
        }
        if (done < ResearchService.STEPS) {
            TerminalButton claim = new TerminalButton(0, bottom, Component.translatable(done <= 3 ? "middlemanagement.research.hand_in" : "middlemanagement.research.claim"),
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
        Component count = tooling ? Component.translatable("middlemanagement.tooling.count", Tooling.done(d), Tooling.STEPS) : drawer ? Component.translatable("middlemanagement.drawer.count", Math.min(BottomDrawer.done(d), BottomDrawer.steps()), BottomDrawer.steps())
                : done < ResearchService.STEPS
                ? Component.translatable("middlemanagement.research.count", done + 1, ResearchService.STEPS)
                : Component.translatable("middlemanagement.research.complete");
        text(g, count, left + PANEL_W - 10 - font.width(count), top + 7, DIM);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        if (spares) {
            renderSpares(g, d);
            return;
        }
        int y = top + 26;
        if (tooling) {
            renderTooling(g, d, y);
            return;
        }
        if (drawer) {
            renderDrawer(g, d, y);
            return;
        }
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
        // One line per part of the test, each with its own count.
        y = wrapped(g, quote(key + ".say"), left + 14, y, PANEL_W - 28, AMBER) + 6;
        text(g, Component.translatable("middlemanagement.research.objective"), left + 14, y, DIM);
        y = wrapped(g, Component.translatable(key + ".goal"), left + 18, y + 12, PANEL_W - 36, GREEN);
        if (minecraft != null && minecraft.player != null) {
            for (ResearchService.Part part : ResearchService.parts(d, minecraft.player)) {
                text(g, part.label(), left + 18, y, part.met() ? GREEN : AMBER);
                y += 11;
            }
        }
        text(g, Component.translatable("middlemanagement.research.reward"), left + 14, y + 3, DIM);
        wrapped(g, Component.translatable(key + ".reward"), left + 18, y + 15, PANEL_W - 36, GREEN);
    }

    private void renderTooling(GuiGraphics g, CareerData d, int y) {
        int done = Tooling.done(d);
        if (done >= Tooling.STEPS) {
            wrapped(g, quote("middlemanagement.tooling.done"), left + 14, y, PANEL_W - 28, AMBER);
            return;
        }
        if (d.level < Tooling.GATE[done]) {
            wrapped(g, quote("middlemanagement.tooling.wait", Tooling.GATE[done]), left + 14, y, PANEL_W - 28, AMBER);
            return;
        }
        y = wrapped(g, quote("middlemanagement.tooling.step" + (done + 1) + ".say"), left + 14, y, PANEL_W - 28, AMBER) + 6;
        text(g, Component.translatable("middlemanagement.research.objective"), left + 14, y, DIM);
        y += 12;
        if (minecraft != null && minecraft.player != null) {
            for (ResearchService.Part part : Tooling.parts(d, minecraft.player)) {
                text(g, part.label(), left + 18, y, part.met() ? GREEN : AMBER);
                y += 11;
            }
        }
        text(g, Component.translatable("middlemanagement.research.reward"), left + 14, y + 3, DIM);
        wrapped(g, Component.translatable("middlemanagement.tooling.reward", Tooling.tool(done).getDescription()), left + 18, y + 15, PANEL_W - 36, GREEN);
    }

    private void renderDrawer(GuiGraphics g, CareerData d, int y) {
        int done = BottomDrawer.done(d);
        if (done >= BottomDrawer.steps()) {
            wrapped(g, quote(BottomDrawer.modular() ? "middlemanagement.drawer.done" : "middlemanagement.drawer.done_plain"), left + 14, y, PANEL_W - 28, AMBER);
            return;
        }
        if (d.level < BottomDrawer.GATE[done]) {
            wrapped(g, quote("middlemanagement.drawer.wait", BottomDrawer.GATE[done]), left + 14, y, PANEL_W - 28, AMBER);
            return;
        }
        String key = "middlemanagement.drawer.step" + (done + 1);
        int[] p = minecraft != null && minecraft.player != null ? BottomDrawer.progress(d, minecraft.player) : new int[]{0, 1};
        renderStep(g, y, key, Component.translatable(key + ".goal"), p);
    }

    /** What Pike says, the objective with its progress, and the reward. */
    private void renderStep(GuiGraphics g, int y, String key, Component goal, int[] p) {
        y = wrapped(g, quote(key + ".say"), left + 14, y, PANEL_W - 28, AMBER);
        y += 8;
        text(g, Component.translatable("middlemanagement.research.objective"), left + 14, y, DIM);
        y += 12;
        y = wrapped(g, goal, left + 18, y, PANEL_W - 36, GREEN);
        y += 4;
        boolean met = p[0] >= p[1];
        text(g, Component.translatable("middlemanagement.research.progress", Math.min(p[0], p[1]), p[1]), left + 18, y, met ? GREEN : AMBER);
        y += 14;
        text(g, Component.translatable("middlemanagement.research.reward"), left + 14, y, DIM);
        y += 12;
        // The first drawer upgrade mentions module bays only where something fits in them.
        boolean plain = drawer && !BottomDrawer.modular();
        wrapped(g, Component.translatable(key + (plain ? ".reward_plain" : ".reward")), left + 18, y, PANEL_W - 36, GREEN);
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
        text(g, Component.translatable("middlemanagement.research.reissue_head"), left + 14, ry, DIM);
    }

    private static Component quote(String key, Object... args) {
        return Component.literal("\"").append(Component.translatable(key, args)).append("\"");
    }
}
