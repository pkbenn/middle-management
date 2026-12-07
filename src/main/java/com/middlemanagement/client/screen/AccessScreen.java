package com.middlemanagement.client.screen;

import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * A Company Access Terminal: the village's name on file (editable), what the company has counted there, partner
 * status, and the preparedness drill button.
 */
public class AccessScreen extends TerminalScreen {
    private int seenVersion = -1;
    private EditBox nameBox;
    private String nameText;

    public AccessScreen(BlockPos source) {
        super(Component.translatable("middlemanagement.access.title"), source);
    }

    private CompoundTag data() {
        return ClientCareer.get().company.getCompound("access");
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        CompoundTag d = data();
        nameBox = null;
        if (d.getBoolean("gone") || !d.getBoolean("owner")) return;
        if (nameText == null) nameText = d.getString("name");
        int y = top + 40;
        nameBox = new EditBox(font, left + 14, y, 150, 12, Component.translatable("middlemanagement.access.name_hint"));
        nameBox.setMaxLength(24);
        nameBox.setTextColor(GREEN);
        nameBox.setHint(Component.translatable("middlemanagement.access.name_hint"));
        nameBox.setValue(nameText);
        nameBox.setResponder(s -> nameText = s);
        addRenderableWidget(nameBox);
        addRenderableWidget(new TerminalButton(left + 172, y + 1, Component.translatable("middlemanagement.access.save"),
                () -> send(TerminalActions.ACCESS_NAME, nameBox.getValue(), 0)));
        setInitialFocus(nameBox);

        drill = new TerminalButton(left + 14, top + PANEL_H - 30, Component.translatable("middlemanagement.access.drill_button"),
                () -> send(TerminalActions.ACCESS_DRILL, "", 0));
        drill.active = d.getString("drill").isEmpty();
        addRenderableWidget(drill);
    }

    private TerminalButton drill;

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version()) rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CompoundTag d = data();
        text(g, Component.translatable("middlemanagement.access.title"), left + 10, top + 7, GREEN);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        if (d.getBoolean("gone")) {
            wrapped(g, Component.translatable("middlemanagement.access.gone"), left + 14, top + 28, PANEL_W - 28, RED);
            return;
        }
        BlockPos p = BlockPos.of(d.getLong("pos"));
        text(g, Component.translatable("middlemanagement.access.community"), left + 14, top + 28, DIM);
        Component since = Component.translatable("middlemanagement.access.since", d.getLong("day"), p.getX(), p.getZ());
        text(g, since, left + PANEL_W - 12 - font.width(since), top + 28, DIM);

        int y = top + 62;
        y = wrapped(g, Component.translatable("middlemanagement.access.coverage", d.getInt("radius")), left + 14, y, PANEL_W - 28, GREEN) + 4;
        text(g, Component.translatable("middlemanagement.access.cams", d.getInt("cams")), left + 14, y, GREEN);
        text(g, Component.translatable("middlemanagement.access.shelves", d.getInt("shelves")), left + 150, y, GREEN);
        y += 12;
        text(g, Component.translatable("middlemanagement.access.property_count", d.getInt("property")), left + 14, y, DIM);
        text(g, Component.translatable("middlemanagement.access.claims", d.getInt("claims"), d.getInt("maxClaims")), left + 150, y, DIM);
        y += 16;
        if (d.contains("partner")) {
            y = wrapped(g, Component.translatable("middlemanagement.access.partner", d.getString("partner")), left + 14, y, PANEL_W - 28, AMBER) + 4;
        } else {
            y = wrapped(g, Component.translatable("middlemanagement.access.not_partner"), left + 14, y, PANEL_W - 28, DIM) + 4;
        }

        g.fill(left + 10, top + PANEL_H - 52, left + PANEL_W - 10, top + PANEL_H - 51, DIM);
        text(g, Component.translatable("middlemanagement.access.drill_head"), left + 14, top + PANEL_H - 46, AMBER);
        String blocker = d.getString("drill");
        Component status = blocker.isEmpty()
                ? Component.translatable("middlemanagement.access.drill_ready")
                : blocker.equals("cooldown")
                ? Component.translatable("middlemanagement.access.drill_wait", d.getLong("drillLeft") / 60 + 1)
                : Component.translatable("middlemanagement.access.drill." + blocker);
        int x = (drill != null ? drill.getX() + drill.getWidth() : left + 120) + 8;
        wrapped(g, status, x, top + PANEL_H - 29, left + PANEL_W - 12 - x, blocker.isEmpty() ? GREEN : DIM);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameBox != null && nameBox.isFocused()) {
            if (keyCode == 257) { // Enter
                send(TerminalActions.ACCESS_NAME, nameBox.getValue(), 0);
                return true;
            }
            if (keyCode != 256 && super.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
