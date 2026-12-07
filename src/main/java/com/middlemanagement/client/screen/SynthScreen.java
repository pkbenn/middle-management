package com.middlemanagement.client.screen;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.client.ClientValues;
import com.middlemanagement.machine.SynthesisService;
import com.middlemanagement.machine.SynthesizerBlockEntity;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/** The Synthesizer's terminal: pick a resource and how many; Goop comes from your inventory, power from the machine. */
public class SynthScreen extends TerminalScreen {
    private static final int ROWS = 10;
    private int page;

    public SynthScreen(BlockPos source) {
        super(Component.translatable("middlemanagement.synth.title"), source);
    }

    private List<Map.Entry<Item, Integer>> list() {
        CareerData d = ClientCareer.get();
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();
        return SynthesisService.sorted(SynthesisService.available(creative ? 12 : d.level), ClientValues.values());
    }

    @Override
    protected void init() {
        super.init();
        List<Map.Entry<Item, Integer>> list = list();
        int pages = Math.max(1, (list.size() + ROWS - 1) / ROWS);
        page = Math.min(page, pages - 1);
        int rowY = top + 40;
        int right = left + PANEL_W - 10;
        for (int i = page * ROWS; i < Math.min(list.size(), (page + 1) * ROWS); i++) {
            String id = BuiltInRegistries.ITEM.getKey(list.get(i).getKey()).toString();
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
        int goop = minecraft != null && minecraft.player != null ? ItemMatch.count(minecraft.player, "middlemanagement:company_goop") : 0;
        Component status = Component.translatable("middlemanagement.synth.status", String.format("%,d", goop), String.format("%,d", power));
        text(g, status, left + PANEL_W - 10 - font.width(status), top + 7, AMBER);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        text(g, Component.translatable("middlemanagement.synth.header"), x - 4, top + 24, DIM);
        List<Map.Entry<Item, Integer>> list = list();
        int rowY = top + 40;
        for (int i = page * ROWS; i < Math.min(list.size(), (page + 1) * ROWS); i++) {
            ItemStack stack = new ItemStack(list.get(i).getKey());
            long cost = SynthesisService.goopCost(ClientValues.values().getOrDefault(list.get(i).getKey(), 0L));
            g.renderItem(stack, x, rowY);
            text(g, Component.literal(font.plainSubstrByWidth(stack.getHoverName().getString(), 130)), x + 20, rowY + 4, GREEN);
            text(g, Component.translatable("middlemanagement.synth.cost", String.format("%,d", cost)), x + 155, rowY + 4, AMBER);
            rowY += 16;
        }
        if (list.isEmpty()) {
            text(g, Component.translatable("middlemanagement.synth.empty"), x, rowY, DIM);
        }
    }
}
