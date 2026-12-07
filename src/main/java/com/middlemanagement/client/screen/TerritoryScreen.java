package com.middlemanagement.client.screen;

import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** The lobby's Territory Terminal: company towers, Transit Pads you can travel to, and company villages. */
public class TerritoryScreen extends TerminalScreen {
    private enum Page { PADS, VILLAGES, TOWERS }

    private static final int ROW = 13;
    private Page page = Page.PADS;
    private int scroll;
    private int seenVersion = -1;
    private EditBox codeBox;
    private String codeText = "";

    public TerritoryScreen(BlockPos source) {
        super(Component.translatable("middlemanagement.territory.title"), source);
    }

    /** Opens on another page: 0 pads, 1 villages, 2 towers. */
    public TerritoryScreen withPage(int index) {
        this.page = Page.values()[Math.floorMod(index, Page.values().length)];
        return this;
    }

    private CompoundTag data() {
        return ClientCareer.get().company.getCompound("territory");
    }

    private ListTag list() {
        return data().getList(page.name().toLowerCase(Locale.ROOT), 10);
    }

    private int rows() {
        return Math.max(3, (PANEL_H - 62 - 22) / ROW);
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        int x = left + 10;
        for (Page p : Page.values()) {
            TerminalButton b = new TerminalButton(x, top + 20, Component.translatable("middlemanagement.territory.tab." + p.name().toLowerCase(Locale.ROOT)), () -> {
                page = p;
                scroll = 0;
                rebuildWidgets();
            });
            b.active = page != p;
            addRenderableWidget(b);
            x += b.getWidth() + 6;
        }
        ListTag list = list();
        scroll = Math.max(0, Math.min(scroll, list.size() - rows()));
        codeBox = null;
        if (page == Page.PADS) {
            for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
                String id = list.getCompound(i).getString("id");
                int index = i;
                TerminalButton go = new TerminalButton(0, top + 52 + (i - scroll) * ROW, Component.translatable("middlemanagement.territory.go"), () -> {
                    send(TerminalActions.TERRITORY_GO, id, index);
                    onClose();
                });
                go.setX(left + PANEL_W - 12 - go.getWidth());
                addRenderableWidget(go);
            }
            // Type a private network's code to add its pads to the list.
            codeBox = new EditBox(font, left + 12, top + PANEL_H - 17, 100, 12, Component.translatable("middlemanagement.transit.code_hint"));
            codeBox.setMaxLength(12);
            codeBox.setTextColor(AMBER);
            codeBox.setHint(Component.translatable("middlemanagement.transit.code_hint"));
            codeBox.setFilter(s -> s.chars().allMatch(Character::isLetterOrDigit));
            codeBox.setValue(codeText);
            codeBox.setResponder(s -> codeText = s);
            addRenderableWidget(codeBox);
            addRenderableWidget(new TerminalButton(left + 118, top + PANEL_H - 16, Component.translatable("middlemanagement.transit.enter"),
                    () -> send(TerminalActions.TRANSIT_CODE, codeBox.getValue(), 0)));
        }
        if (list.size() > rows()) {
            TerminalButton up = new TerminalButton(left + PANEL_W - 40, top + PANEL_H - 16, Component.literal("^"), () -> {
                scroll = Math.max(0, scroll - rows());
                rebuildWidgets();
            });
            up.active = scroll > 0;
            addRenderableWidget(up);
            TerminalButton down = new TerminalButton(left + PANEL_W - 22, top + PANEL_H - 16, Component.literal("v"), () -> {
                scroll += rows();
                rebuildWidgets();
            });
            down.active = scroll + rows() < list.size();
            addRenderableWidget(down);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (codeBox != null && codeBox.isFocused() && keyCode == 257) {
            send(TerminalActions.TRANSIT_CODE, codeBox.getValue(), 0);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version()) rebuildWidgets();
    }

    private static String dim(String id) {
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return path.replace('_', ' ').toUpperCase(Locale.ROOT);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        text(g, Component.translatable("middlemanagement.territory.title"), left + 10, top + 7, GREEN);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        g.fill(left + 10, top + 33, left + PANEL_W - 10, top + 34, DIM);
        ListTag list = list();
        int y = top + 40;
        text(g, Component.translatable("middlemanagement.territory.head." + page.name().toLowerCase(Locale.ROOT), list.size()), left + 12, y, DIM);
        y += 12;
        if (list.isEmpty()) {
            wrapped(g, Component.translatable("middlemanagement.territory.empty." + page.name().toLowerCase(Locale.ROOT)), left + 14, y + 2, PANEL_W - 28, GREEN);
        }
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            CompoundTag e = list.getCompound(i);
            int ry = y + (i - scroll) * ROW + 2;
            switch (page) {
                case PADS -> {
                    BlockPos p = BlockPos.of(e.getLong("pos"));
                    String k = e.getString("kind");
                    int color = "private".equals(k) ? 0xFF66CCFF : e.getBoolean("company") ? AMBER : GREEN;
                    text(g, Component.literal(e.getString("label")), left + 14, ry, color);
                    Component where = Component.literal(p.getX() + ", " + p.getY() + ", " + p.getZ() + "  " + dim(e.getString("dim")));
                    text(g, where, left + 14 + Math.min(150, PANEL_W / 3), ry, DIM);
                }
                case VILLAGES -> {
                    BlockPos b = BlockPos.of(e.getLong("bell"));
                    text(g, Component.literal(e.getString("name")), left + 14, ry, AMBER);
                    Component info = Component.translatable("middlemanagement.territory.village_line", b.getX(), b.getZ(),
                            dim(e.getString("dim")), e.getString("mayor"), e.getString("by"));
                    text(g, info, left + 14 + 90, ry, DIM);
                }
                case TOWERS -> {
                    BlockPos o = BlockPos.of(e.getLong("pos"));
                    Component name = Component.translatable("middlemanagement.territory.tower_line", i + 1, e.getInt("floors"));
                    text(g, name, left + 14, ry, e.getBoolean("fortified") ? AMBER : GREEN);
                    text(g, Component.literal((o.getX() + 20) + ", " + (o.getZ() + 20) + "  " + dim(e.getString("dim"))), left + 14 + 120, ry, DIM);
                }
            }
        }
        if (page == Page.PADS) {
            Component foot = Component.translatable("middlemanagement.territory.ready");
            text(g, foot, left + 180, top + PANEL_H - 14, DIM);
        }
    }
}
