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

/**
 * A Transit Pad's screen: where you can go from here and what it costs. Private pads ask for their code first.
 * The pad's owner can rename it and set its code. Everyone can type a code to add a private network to the list.
 */
public class TransitScreen extends TerminalScreen {
    private static final int ROW = 13;
    private int scroll;
    private int seenVersion = -1;
    private EditBox codeBox;
    private EditBox nameBox;
    private EditBox setBox;
    private String codeText = "";
    private String nameText = "";
    private String setText = "";

    public TransitScreen(BlockPos source) {
        super(Component.translatable("middlemanagement.transit.title"), source);
    }

    private CompoundTag data() {
        return ClientCareer.get().company.getCompound("transit");
    }

    private boolean costs() {
        return data().getInt("cost") > 0;
    }

    private boolean fueled() {
        return !costs() || data().getInt("goop") >= data().getInt("cost");
    }

    private boolean owner() {
        return data().getBoolean("owner");
    }

    private int listTop() {
        return top + 52;
    }

    private int listBottom() {
        return top + PANEL_H - (owner() ? 50 : 34);
    }

    private int rows() {
        return Math.max(2, (listBottom() - listTop()) / ROW);
    }

    private static String up(String s) {
        return s.toUpperCase(Locale.ROOT);
    }

    private EditBox box(int x, int y, int w, String value, Component hint, int max, boolean code) {
        EditBox b = new EditBox(font, x, y, w, 12, hint);
        b.setMaxLength(max);
        b.setTextColor(code ? AMBER : GREEN);
        b.setHint(hint);
        if (code) b.setFilter(s -> s.chars().allMatch(Character::isLetterOrDigit));
        b.setValue(value);
        addRenderableWidget(b);
        return b;
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        CompoundTag d = data();
        codeBox = nameBox = setBox = null;
        int bottom = top + PANEL_H - 16;
        boolean pending = d.getBoolean("pending");
        boolean locked = d.getBoolean("locked");
        if (d.getBoolean("denied")) return;

        if (pending) {
            if (owner()) {
                setBox = box(left + 14, top + 70, 120, setText, Component.translatable("middlemanagement.transit.code_hint"), 12, true);
                setBox.setResponder(s -> setText = s);
                addRenderableWidget(new TerminalButton(left + 142, top + 71, Component.translatable("middlemanagement.transit.set_code"),
                        () -> send(TerminalActions.TRANSIT_SETCODE, setBox.getValue(), 0)));
                setInitialFocus(setBox);
            }
            return;
        }
        if (locked) {
            codeBox = box(left + 14, top + 70, 120, codeText, Component.translatable("middlemanagement.transit.code_hint"), 12, true);
            codeBox.setResponder(s -> codeText = s);
            addRenderableWidget(new TerminalButton(left + 142, top + 71, Component.translatable("middlemanagement.transit.enter"),
                    () -> send(TerminalActions.TRANSIT_CODE, codeBox.getValue(), 0)));
            setInitialFocus(codeBox);
            return;
        }

        ListTag list = d.getList("dests", 10);
        scroll = Math.max(0, Math.min(scroll, list.size() - rows()));
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            String id = list.getCompound(i).getString("id");
            TerminalButton go = new TerminalButton(0, listTop() + (i - scroll) * ROW, Component.translatable("middlemanagement.territory.go"), () -> {
                send(TerminalActions.TRANSIT_GO, id, 0);
                onClose();
            });
            go.setX(left + PANEL_W - 12 - go.getWidth());
            go.active = fueled();
            addRenderableWidget(go);
        }
        if (list.size() > rows()) {
            TerminalButton upB = new TerminalButton(left + PANEL_W - 40, listBottom() - 2, Component.literal("^"), () -> {
                scroll = Math.max(0, scroll - rows());
                rebuildWidgets();
            });
            upB.active = scroll > 0;
            addRenderableWidget(upB);
            TerminalButton down = new TerminalButton(left + PANEL_W - 22, listBottom() - 2, Component.literal("v"), () -> {
                scroll += rows();
                rebuildWidgets();
            });
            down.active = scroll + rows() < list.size();
            addRenderableWidget(down);
        }

        // Any pad: type a code to add that private network to the list (a private pad already shows its own).
        if (!"private".equals(d.getString("kind"))) {
            codeBox = box(left + 14, bottom - 1, 110, codeText, Component.translatable("middlemanagement.transit.code_hint"), 12, true);
            codeBox.setResponder(s -> codeText = s);
            addRenderableWidget(new TerminalButton(left + 130, bottom, Component.translatable("middlemanagement.transit.enter"),
                    () -> send(TerminalActions.TRANSIT_CODE, codeBox.getValue(), 0)));
        }
        if (owner()) {
            int y = bottom - 17;
            nameBox = box(left + 14, y - 1, 110, nameText, Component.translatable("middlemanagement.transit.name_hint"), 24, false);
            nameBox.setResponder(s -> nameText = s);
            addRenderableWidget(new TerminalButton(left + 130, y, Component.translatable("middlemanagement.transit.rename"), () -> {
                send(TerminalActions.TRANSIT_RENAME, nameBox.getValue(), 0);
                nameText = "";
            }));
            if ("private".equals(d.getString("kind"))) {
                int x = left + PANEL_W / 2 + 20;
                setBox = box(x, bottom - 1, 90, setText, Component.translatable("middlemanagement.transit.code_hint"), 12, true);
                setBox.setResponder(s -> setText = s);
                addRenderableWidget(new TerminalButton(x + 96, bottom, Component.translatable("middlemanagement.transit.set_code"), () -> {
                    send(TerminalActions.TRANSIT_SETCODE, setBox.getValue(), 0);
                    setText = "";
                }));
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version()) rebuildWidgets();
    }

    private static String dim(String id) {
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return up(path.replace('_', ' '));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CompoundTag d = data();
        String kind = d.getString("kind");
        text(g, Component.literal(up(d.getString("label"))), left + 10, top + 7, GREEN);
        Component tag = Component.translatable("middlemanagement.transit.kind." + (kind.isEmpty() ? "public" : kind));
        text(g, tag, left + PANEL_W - 10 - font.width(tag), top + 7, costs() ? AMBER : DIM);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);

        Component fuel;
        int fuelColor;
        if (!costs()) {
            fuel = Component.translatable("middlemanagement.transit.free");
            fuelColor = DIM;
        } else if (d.getInt("goop") <= 0) {
            fuel = Component.translatable("middlemanagement.transit.no_canister");
            fuelColor = RED;
        } else {
            fuel = Component.translatable("middlemanagement.transit.canister", d.getInt("goop"), d.getInt("goop") / Math.max(1, d.getInt("cost")));
            fuelColor = GREEN;
        }
        text(g, fuel, left + 12, top + 23, fuelColor);

        if (d.getBoolean("denied")) {
            wrapped(g, Component.translatable("middlemanagement.transit.denied"), left + 14, top + 42, PANEL_W - 28, RED);
            return;
        }
        if (d.getBoolean("pending")) {
            wrapped(g, Component.translatable(owner() ? "middlemanagement.transit.pending_owner" : "middlemanagement.transit.pending"),
                    left + 14, top + 42, PANEL_W - 28, AMBER);
            return;
        }
        if (d.getBoolean("locked")) {
            wrapped(g, Component.translatable("middlemanagement.transit.locked"), left + 14, top + 42, PANEL_W - 28, AMBER);
            return;
        }

        ListTag list = d.getList("dests", 10);
        text(g, Component.translatable("middlemanagement.transit.head", list.size()), left + 12, top + 38, DIM);
        g.fill(left + 10, top + 48, left + PANEL_W - 10, top + 49, DIM);
        if (list.isEmpty()) {
            wrapped(g, Component.translatable(d.getBoolean("employee") ? "middlemanagement.transit.empty" : "middlemanagement.transit.empty_public"),
                    left + 14, listTop() + 2, PANEL_W - 28, GREEN);
        }
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            CompoundTag e = list.getCompound(i);
            int ry = listTop() + (i - scroll) * ROW + 1;
            String k = e.getString("kind");
            int color = switch (k) {
                case "lobby", "return", "company", "branch" -> AMBER;
                case "private" -> 0xFF66CCFF;
                default -> GREEN;
            };
            String label = e.getString("label");
            if (font.width(label) > 120) label = font.plainSubstrByWidth(label, 114) + "..";
            text(g, Component.literal(label), left + 14, ry, color);
            if (!k.equals("lobby") && !k.equals("return")) {
                BlockPos p = BlockPos.of(e.getLong("pos"));
                text(g, Component.literal(p.getX() + ", " + p.getY() + ", " + p.getZ() + "  " + dim(e.getString("dim"))), left + 140, ry, DIM);
            } else {
                text(g, Component.translatable("middlemanagement.transit.kind_dest." + k), left + 140, ry, DIM);
            }
        }
        g.fill(left + 10, listBottom() + 10, left + PANEL_W - 10, listBottom() + 11, DIM);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = (codeBox != null && codeBox.isFocused()) || (nameBox != null && nameBox.isFocused())
                || (setBox != null && setBox.isFocused());
        if (typing && keyCode == 257) { // Enter
            if (codeBox != null && codeBox.isFocused()) send(TerminalActions.TRANSIT_CODE, codeBox.getValue(), 0);
            else if (nameBox != null && nameBox.isFocused()) send(TerminalActions.TRANSIT_RENAME, nameBox.getValue(), 0);
            else if (setBox != null) send(TerminalActions.TRANSIT_SETCODE, setBox.getValue(), 0);
            return true;
        }
        if (typing && keyCode != 256 && super.keyPressed(keyCode, scanCode, modifiers)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
