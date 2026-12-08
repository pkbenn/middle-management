package com.middlemanagement.client.screen;

import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.network.TerminalActionPayload;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Round 21: a village notice board. A cork board in a wooden frame with up to three notes pinned to it, each in the
 * villager's words, with how far along it is, what it pays, and a HAND IN button for deliveries. The village's name,
 * how it's doing and when market day is are on a plaque across the top.
 */
public class NoticeBoardScreen extends Screen {
    private static final int FRAME = 0xFF6E4C30, FRAME_LIGHT = 0xFF8A6240, FRAME_DARK = 0xFF4A3220, CORK = 0xFFB0805A;
    private static final int INK = 0xFF2E2A36, INK_SOFT = 0xFF5A5466, DONE = 0xFF2E8B3A, PLAQUE = 0xFF3A2A1C, GOLD = 0xFFF2D27A;
    private static final int[] PAPER = {0xFFF2ECD8, 0xFFEFE4AE, 0xFFEDEDE6};
    private static final int[] PINS = {0xFFC8322E, 0xFF3C6EC8, 0xFFE6B428};
    private static final String[] TIERS = {"struggling", "steady", "thriving", "grand"};
    private final BlockPos board;
    private int seenVersion = -1;
    private int left, top, w, h;

    public NoticeBoardScreen(BlockPos board) {
        super(Component.translatable("block.middlemanagement.notice_board"));
        this.board = board;
    }

    private CompoundTag view() {
        return ClientCareer.get().company.getCompound("board");
    }

    private ListTag notes() {
        return view().getList("notes", Tag.TAG_COMPOUND);
    }

    @Override
    protected void init() {
        seenVersion = ClientCareer.version();
        w = Math.min(380, width - 16);
        h = Math.min(236, height - 16);
        left = (width - w) / 2;
        top = (height - h) / 2;
        ListTag notes = notes();
        int noteW = (w - 32) / 3;
        for (int i = 0; i < notes.size() && i < 3; i++) {
            CompoundTag n = notes.getCompound(i);
            if (!n.getString("kind").equals("deliver") || n.getBoolean("done")) continue;
            int x = left + 12 + i * (noteW + 4);
            int have = Math.min(n.getInt("have"), n.getInt("need") - n.getInt("progress"));
            Button b = Button.builder(Component.translatable("middlemanagement.request.hand_in", have),
                    btn -> PacketDistributor.sendToServer(new TerminalActionPayload(board, TerminalActions.BOARD, "", n.getInt("id"))))
                    .bounds(x + 6, top + h - 30, noteW - 12, 18).build();
            b.active = have > 0;
            addRenderableWidget(b);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version()) rebuildWidgets();
        if (minecraft != null && minecraft.player != null && minecraft.player.blockPosition().distSqr(board) > 8 * 8) onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        // The frame and the cork.
        g.fill(left - 6, top - 6, left + w + 6, top + h + 6, FRAME_DARK);
        g.fill(left - 5, top - 5, left + w + 5, top + h + 5, FRAME);
        g.fill(left - 5, top - 5, left + w + 5, top - 3, FRAME_LIGHT);
        g.fill(left, top, left + w, top + h, CORK);
        long seed = 0x5DEECE66DL;
        for (int i = 0; i < 520; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int x = left + (int) ((seed >>> 33) % w);
            int y = top + (int) ((seed >>> 13) % h);
            int c = ((seed >>> 7) & 3) == 0 ? 0xFF9A6E4A : ((seed >>> 7) & 3) == 1 ? 0xFFC4936C : 0xFFA67652;
            g.fill(x, y, x + 1 + (int) ((seed >>> 5) & 1), y + 1, c);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CompoundTag v = view();
        // The plaque: village, how it's doing, market day.
        int px0 = left + w / 2 - 110, px1 = left + w / 2 + 110;
        g.fill(px0, top + 4, px1, top + 30, PLAQUE);
        g.fill(px0, top + 4, px1, top + 5, 0xFF5A4430);
        Component name = Component.literal(v.getString("village"));
        g.drawString(font, name, left + w / 2 - font.width(name) / 2, top + 8, GOLD, false);
        Component sub;
        if (v.contains("festKind")) {
            sub = Component.translatable("middlemanagement.board.festival", Component.translatable(
                    "middlemanagement.festival.reason." + v.getString("festKind"), v.getString("festSubject")));
        } else {
            int in = v.getInt("marketIn");
            sub = in == 0 ? Component.translatable("middlemanagement.board.market_today") : in == 1
                    ? Component.translatable("middlemanagement.board.market_tomorrow") : Component.translatable("middlemanagement.board.market_in", in);
        }
        Component tier = Component.translatable("middlemanagement.board.tier." + TIERS[Math.max(0, Math.min(3, v.getInt("tier")))]);
        Component line = tier.copy().append(" · ").append(sub);
        g.drawString(font, line, left + w / 2 - font.width(line) / 2, top + 19, 0xFFD8C8A8, false);

        // Your standing in this village, bottom right of the plaque's shadow.
        int title = Math.max(0, Math.min(4, v.getInt("title")));
        Component titleName = Component.translatable("middlemanagement.title." + com.middlemanagement.town.RequestService.TITLES[title]);
        int nextAt = v.getInt("nextAt");
        Component standing = nextAt > 0
                ? Component.translatable("middlemanagement.board.standing_next", titleName, v.getInt("fame"), nextAt,
                        Component.translatable("middlemanagement.title." + com.middlemanagement.town.RequestService.TITLES[title + 1]))
                : Component.translatable("middlemanagement.board.standing", titleName);
        g.drawString(font, standing, left + w / 2 - font.width(standing) / 2, top + h - 10, title == 4 ? GOLD : 0xFF3A2A1C, false);

        ListTag notes = notes();
        if (notes.isEmpty()) {
            Component none = Component.translatable("middlemanagement.board.empty");
            g.drawString(font, none, left + w / 2 - font.width(none) / 2, top + h / 2, INK, false);
            return;
        }
        int noteW = (w - 32) / 3;
        for (int i = 0; i < notes.size() && i < 3; i++) {
            drawNote(g, notes.getCompound(i), left + 12 + i * (noteW + 4), top + 38, noteW, h - 74, i);
        }
        // Widgets again, so the buttons sit on top of the notes.
        for (var r : this.renderables) r.render(g, mouseX, mouseY, partialTick);
    }

    private void drawNote(GuiGraphics g, CompoundTag n, int x, int y, int nw, int nh, int i) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + nw / 2F, y + nh / 2F, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(i == 0 ? -1.6F : i == 1 ? 1.1F : -0.7F));
        pose.translate(-nw / 2F, -nh / 2F, 0);
        int paper = PAPER[i % PAPER.length];
        g.fill(2, 3, nw + 2, nh + 3, 0x55000000);                       // shadow
        g.fill(0, 0, nw, nh, paper);
        g.fill(0, nh - 2, nw, nh, 0xFFD6CDB8);
        int pin = PINS[i % PINS.length];
        g.fill(nw / 2 - 2, 2, nw / 2 + 2, 6, pin);
        g.fill(nw / 2 - 1, 3, nw / 2, 4, 0xFFFFFFFF);

        String kind = n.getString("kind");
        ItemStack icon = stack(n.getString("icon"));
        g.renderItem(icon, 4, 8);
        Component from = Component.translatable("middlemanagement.request.signed", Component.translatable("middlemanagement.request.from." + n.getString("from")));
        int ty = 12;
        for (FormattedCharSequence l : font.split(from, nw - 26)) {
            g.drawString(font, l, 22, ty, INK_SOFT, false);
            ty += 9;
        }
        ty = Math.max(ty, 26) + 2;
        Component body = Component.translatable("middlemanagement.request." + kind + "." + n.getInt("variant"), n.getInt("need"), itemName(n.getString("item")));
        List<FormattedCharSequence> lines = font.split(body, nw - 10);
        for (FormattedCharSequence l : lines) {
            if (ty > nh - 40) break;
            g.drawString(font, l, 5, ty, INK, false);
            ty += 9;
        }
        int by = nh - 34;
        if (n.getBoolean("done")) {
            Component stamp = Component.translatable("middlemanagement.request.done");
            g.drawString(font, stamp, nw / 2 - font.width(stamp) / 2, by - 4, DONE, false);
            String thanks = n.getString("thanks");
            if (!thanks.isEmpty()) {
                int yy = by + 6;
                for (FormattedCharSequence l : font.split(Component.translatable("middlemanagement.request.thanks", thanks), nw - 10)) {
                    g.drawString(font, l, 5, yy, INK_SOFT, false);
                    yy += 9;
                }
            }
        } else {
            Component prog = Component.translatable("middlemanagement.request.progress", n.getInt("progress"), n.getInt("need"));
            g.drawString(font, prog, 5, by - 8, INK_SOFT, false);
            g.renderItem(new ItemStack(Items.EMERALD), nw - 22, by - 13);
            Component pay = Component.literal("x" + n.getInt("emeralds"));
            g.drawString(font, pay, nw - 24 - font.width(pay), by - 8, DONE, false);
            if (!kind.equals("deliver")) {
                for (FormattedCharSequence l : font.split(Component.translatable("middlemanagement.request.how." + kind), nw - 10)) {
                    g.drawString(font, l, 5, by + 4, INK_SOFT, false);
                    by += 9;
                }
            }
        }
        pose.popPose();
    }

    private static ItemStack stack(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.get(rl));
    }

    private static Component itemName(String spec) {
        if (spec.isEmpty()) return Component.empty();
        if (spec.startsWith("#")) return Component.translatable("middlemanagement.request.tag." + spec.substring(1).replace(':', '.'));
        return stack(spec).getHoverName();
    }
}
