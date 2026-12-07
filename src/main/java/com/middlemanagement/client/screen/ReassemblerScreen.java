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

/** Personal Temporal Reassembler: saved spots with their trip price, GO, DELETE, and SAVE HERE. */
public class ReassemblerScreen extends TerminalScreen {
    private static final int ROW = 14;
    private static final int PURPLE = 0xFFC08CFF;
    private int seenVersion = -1;
    private EditBox nameBox;
    private String nameText = "";

    public ReassemblerScreen() {
        super(Component.translatable("middlemanagement.reassembler.title"), BlockPos.ZERO);
    }

    private CompoundTag data() {
        return ClientCareer.get().company.getCompound("reassembler");
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        ListTag spots = data().getList("spots", 10);
        long credits = ClientCareer.get().credits;
        for (int i = 0; i < spots.size(); i++) {
            int index = i;
            int y = top + 52 + i * ROW;
            TerminalButton del = new TerminalButton(0, y, Component.translatable("middlemanagement.reassembler.delete"),
                    () -> send(TerminalActions.REASSEMBLE_DELETE, "", index));
            del.setX(left + PANEL_W - 12 - del.getWidth());
            addRenderableWidget(del);
            TerminalButton go = new TerminalButton(0, y, Component.translatable("middlemanagement.territory.go"), () -> {
                send(TerminalActions.REASSEMBLE_GO, "", index);
                onClose();
            });
            go.setX(del.getX() - 6 - go.getWidth());
            go.active = credits >= spots.getCompound(i).getLong("cost") && !data().getBoolean("busy");
            addRenderableWidget(go);
        }
        if (data().contains("death")) {
            TerminalButton go = new TerminalButton(0, deathY() - 1, Component.translatable("middlemanagement.territory.go"), () -> {
                send(TerminalActions.REASSEMBLE_GO, "", com.middlemanagement.reassembler.ReassemblerService.LAST_DEATH);
                onClose();
            });
            go.setX(left + PANEL_W - 12 - go.getWidth());
            go.active = credits >= data().getCompound("death").getLong("cost") && !data().getBoolean("busy");
            addRenderableWidget(go);
        }
        int bottom = top + PANEL_H - 18;
        nameBox = new EditBox(font, left + 14, bottom - 1, 140, 12, Component.translatable("middlemanagement.reassembler.name_hint"));
        nameBox.setMaxLength(20);
        nameBox.setTextColor(GREEN);
        nameBox.setHint(Component.translatable("middlemanagement.reassembler.name_hint"));
        nameBox.setValue(nameText);
        nameBox.setResponder(s -> nameText = s);
        addRenderableWidget(nameBox);
        TerminalButton save = new TerminalButton(left + 162, bottom, Component.translatable("middlemanagement.reassembler.save"), () -> {
            send(TerminalActions.REASSEMBLE_SAVE, nameBox.getValue(), 0);
            nameText = "";
        });
        save.active = spots.size() < data().getInt("max");
        addRenderableWidget(save);
    }

    /** The Last Known Position row sits under the eight saved-spot rows. */
    private int deathY() {
        return top + PANEL_H - 40;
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
        CompoundTag d = data();
        text(g, Component.translatable("middlemanagement.reassembler.title"), left + 10, top + 7, PURPLE);
        Component cr = Component.translatable("middlemanagement.reassembler.credits", String.format("%,d", ClientCareer.get().credits));
        text(g, cr, left + PANEL_W - 10 - font.width(cr), top + 7, GREEN);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        Component note = d.getInt("percent") < 100
                ? Component.translatable("middlemanagement.reassembler.note_commuter", d.getInt("percent"))
                : Component.translatable("middlemanagement.reassembler.note");
        wrapped(g, note, left + 12, top + 22, PANEL_W - 24, DIM);
        ListTag spots = d.getList("spots", 10);
        text(g, Component.translatable("middlemanagement.reassembler.head", spots.size(), d.getInt("max")), left + 12, top + 40, DIM);
        g.fill(left + 10, top + 49, left + PANEL_W - 10, top + 50, DIM);
        if (spots.isEmpty()) {
            wrapped(g, Component.translatable("middlemanagement.reassembler.empty"), left + 14, top + 56, PANEL_W - 28, GREEN);
        }
        long credits = ClientCareer.get().credits;
        for (int i = 0; i < spots.size(); i++) {
            CompoundTag s = spots.getCompound(i);
            int y = top + 53 + i * ROW;
            BlockPos p = BlockPos.of(s.getLong("pos"));
            String name = s.getString("name");
            if (font.width(name) > 96) name = font.plainSubstrByWidth(name, 90) + "..";
            text(g, Component.literal(name), left + 14, y, PURPLE);
            text(g, Component.literal(p.getX() + ", " + p.getY() + ", " + p.getZ() + " " + dim(s.getString("dim"))), left + 114, y, DIM);
            long cost = s.getLong("cost");
            Component price = Component.translatable("middlemanagement.reassembler.cost", String.format("%,d", cost));
            text(g, price, left + PANEL_W - 110 - font.width(price), y, credits >= cost ? AMBER : RED);
        }
        if (d.contains("death")) {
            CompoundTag s = d.getCompound("death");
            int y = deathY() + 1;
            g.fill(left + 10, y - 5, left + PANEL_W - 10, y - 4, DIM);
            BlockPos p = BlockPos.of(s.getLong("pos"));
            Component label = Component.translatable("middlemanagement.reassembler.last_death");
            text(g, label, left + 14, y, RED);
            int coordsX = Math.max(left + 114, left + 14 + font.width(label) + 10);
            text(g, Component.literal(p.getX() + ", " + p.getY() + ", " + p.getZ() + " " + dim(s.getString("dim"))), coordsX, y, DIM);
            long cost = s.getLong("cost");
            Component price = s.getBoolean("free") ? Component.translatable("middlemanagement.reassembler.free_today")
                    : Component.translatable("middlemanagement.reassembler.cost", String.format("%,d", cost));
            text(g, price, left + PANEL_W - 60 - font.width(price), y, credits >= cost ? AMBER : RED);
        }
        g.fill(left + 10, top + PANEL_H - 24, left + PANEL_W - 10, top + PANEL_H - 23, DIM);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameBox != null && nameBox.isFocused() && keyCode == 257) {
            send(TerminalActions.REASSEMBLE_SAVE, nameBox.getValue(), 0);
            nameText = "";
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
