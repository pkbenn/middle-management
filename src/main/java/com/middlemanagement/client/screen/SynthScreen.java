package com.middlemanagement.client.screen;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.client.ClientValues;
import com.middlemanagement.economy.GoopWallet;
import com.middlemanagement.economy.ShopTable;
import com.middlemanagement.machine.SynthesisService;
import com.middlemanagement.machine.SynthesizerBlockEntity;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The Synthesizer's terminal: search, pick an item and how many; goop comes from your account, then your inventory; power from the machine. */
public class SynthScreen extends TerminalScreen {
    private static final int ROWS = 10;
    private int page;
    private String search = "";
    private List<Item> cached = List.of();
    private String cachedKey = "";

    public SynthScreen(BlockPos source) {
        super(Component.translatable("middlemanagement.synth.title"), source);
    }

    private int level() {
        return minecraft != null && minecraft.player != null && minecraft.player.isCreative() ? 12 : ClientCareer.get().shopLevel();
    }

    private long cost(Item item) {
        return SynthesisService.blobCost(item, level(), 1, ClientValues.values().getOrDefault(item, 0L));
    }

    /** Everything the player can make that matches the search, cheapest first. Cached: a big pack has thousands. */
    private List<Item> list() {
        CareerData d = ClientCareer.get();
        String key = search + "|" + level() + "|" + d.scanned.size() + "|" + ShopTable.all().size();
        if (key.equals(cachedKey)) return cached;
        cachedKey = key;
        String q = search.toLowerCase(Locale.ROOT).trim();
        List<Item> out = new ArrayList<>(ShopTable.all().keySet());
        out.addAll(SynthesisService.exclusives(level()).keySet());
        out.removeIf(i -> !SynthesisService.canMake(i, level(), d.scanned) || !q.isEmpty()
                && !new ItemStack(i).getHoverName().getString().toLowerCase(Locale.ROOT).contains(q) && !BuiltInRegistries.ITEM.getKey(i).toString().contains(q));
        out.sort(Comparator.comparingLong(this::cost).thenComparing(i -> new ItemStack(i).getHoverName().getString()));
        return cached = out;
    }

    @Override
    protected void init() {
        super.init();
        List<Item> list = list();
        int pages = Math.max(1, (list.size() + ROWS - 1) / ROWS);
        page = Math.min(page, pages - 1);
        EditBox box = new EditBox(font, left + 66, top + PANEL_H - 17, 96, 12, Component.translatable("middlemanagement.shop.search"));
        box.setValue(search);
        box.setTextColor(GREEN);
        box.setHint(Component.translatable("middlemanagement.shop.search"));
        box.setResponder(s -> {
            if (s.equals(search)) return;
            search = s;
            page = 0;
            rebuildWidgets();
        });
        addRenderableWidget(box);
        setInitialFocus(box);
        int rowY = top + 40;
        int right = left + PANEL_W - 10;
        for (int i = page * ROWS; i < Math.min(list.size(), (page + 1) * ROWS); i++) {
            String id = BuiltInRegistries.ITEM.getKey(list.get(i)).toString();
            int x = right;
            for (int n : new int[]{64, 16, 1}) {
                TerminalButton b = new TerminalButton(0, rowY + 2, Component.literal("x" + n), () -> send(TerminalActions.SYNTH, id, n));
                x -= b.getWidth();
                b.setX(x);
                x -= 4;
                addRenderableWidget(b);
            }
            rowY += 16;
        }
        TerminalButton prev = new TerminalButton(left + 14, top + PANEL_H - 16, Component.literal("<"), () -> {
            page--;
            rebuildWidgets();
        });
        prev.active = page > 0;
        addRenderableWidget(prev);
        TerminalButton next = new TerminalButton(left + 40, top + PANEL_H - 16, Component.literal(">"), () -> {
            page++;
            rebuildWidgets();
        });
        next.active = page < pages - 1;
        addRenderableWidget(next);
        TerminalButton store = new TerminalButton(0, top + 21, Component.translatable("middlemanagement.synth.deposit"),
                () -> send(TerminalActions.SYNTH_DEPOSIT, "", 0));
        store.setX(right - store.getWidth());
        addRenderableWidget(store);
        CareerData d = ClientCareer.get();
        if (d.lastTransaction != null && d.lastTransaction.kind().equals("goop")) {
            Component label = Component.translatable("middlemanagement.undo.button.goop", d.lastTransaction.gotCount(),
                    ItemMatch.displayStack(d.lastTransaction.gotItem()).getHoverName());
            TerminalButton undo = new TerminalButton(0, top + PANEL_H - 16, label, () -> send(TerminalActions.UNDO, "", 0));
            undo.setX(right - undo.getWidth());
            addRenderableWidget(undo);
        }
    }

    private int lastVersion = -1;

    @Override
    public void tick() {
        super.tick();
        if (lastVersion != ClientCareer.version()) {
            lastVersion = ClientCareer.version();
            rebuildWidgets();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = left + 14;
        text(g, Component.translatable("middlemanagement.synth.title"), left + 10, top + 7, DIM);
        int power = minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(source) instanceof SynthesizerBlockEntity be ? be.stored() : 0;
        long carried = minecraft != null && minecraft.player != null ? GoopWallet.heldBlobs(minecraft.player) : 0;
        Component status = Component.translatable("middlemanagement.synth.status",
                String.format("%,d", ClientCareer.get().company.getLong("goop")), String.format("%,d", carried), String.format("%,d", power));
        text(g, status, left + PANEL_W - 10 - font.width(status), top + 7, AMBER);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        text(g, Component.translatable("middlemanagement.synth.header"), x - 4, top + 24, DIM);
        List<Item> list = list();
        int rowY = top + 40;
        for (int i = page * ROWS; i < Math.min(list.size(), (page + 1) * ROWS); i++) {
            ItemStack stack = new ItemStack(list.get(i));
            long cost = cost(list.get(i));
            g.renderItem(stack, x, rowY);
            text(g, Component.literal(font.plainSubstrByWidth(stack.getHoverName().getString(), 130)), x + 20, rowY + 4, GREEN);
            text(g, Component.translatable("middlemanagement.synth.cost", String.format("%,d", cost)), x + 155, rowY + 4, AMBER);
            rowY += 16;
        }
        if (list.isEmpty()) {
            text(g, Component.translatable(search.isBlank() ? "middlemanagement.synth.empty" : "middlemanagement.shop.empty"), x, rowY, DIM);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Don't let the inventory key close the screen while typing.
        if (keyCode != 256 && getFocused() instanceof EditBox box && box.isFocused()) {
            box.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
