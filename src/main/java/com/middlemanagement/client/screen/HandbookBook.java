package com.middlemanagement.client.screen;

import com.middlemanagement.client.ClientCareer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Builds the Employee Handbook's pages (the cover, then one section per level reached) for the vanilla book screen. */
public final class HandbookBook {
    /** The vanilla book page: 114 pixels wide, 14 lines tall. */
    private static final int PAGE_WIDTH = 114;
    private static final int PAGE_LINES = 14;

    private HandbookBook() {}

    public static BookViewScreen screen() {
        return new BookViewScreen(new BookViewScreen.BookAccess(pages(Math.max(1, ClientCareer.get().level))));
    }

    /** The handbook opened at {@code page}. The page buttons only exist after init, so the page is turned there. */
    public static BookViewScreen screenAt(int page) {
        return new BookViewScreen(new BookViewScreen.BookAccess(pages(Math.max(1, ClientCareer.get().level)))) {
            @Override
            protected void init() {
                super.init();
                setPage(page);
            }
        };
    }

    public static List<Component> pages(int level) {
        Font font = Minecraft.getInstance().font;
        List<Component> pages = new ArrayList<>();
        pages.add(Component.translatable("middlemanagement.handbook.cover", level));
        for (int n = 1; n <= level && n <= 12; n++) {
            String header = I18n.get("middlemanagement.handbook.section", n, I18n.get("middlemanagement.handbook." + n + ".title"));
            int count = parse(I18n.get("middlemanagement.handbook." + n + ".count"));
            StringBuilder page = new StringBuilder(ChatFormatting.BOLD + header + ChatFormatting.RESET + "\n\n");
            boolean pageHasEntry = false;
            for (int i = 0; i < count; i++) {
                String entry = I18n.get("middlemanagement.handbook." + n + "." + i);
                String candidate = page + entry + "\n\n";
                if (pageHasEntry && lines(font, candidate) > PAGE_LINES) {
                    pages.add(Component.literal(page.toString().stripTrailing()));
                    page = new StringBuilder();
                    candidate = entry + "\n\n";
                }
                if (lines(font, candidate) > PAGE_LINES) {
                    // One long entry: break it across pages a word at a time.
                    for (String word : entry.split(" ")) {
                        if (lines(font, page + word + " ") > PAGE_LINES) {
                            pages.add(Component.literal(page.toString().stripTrailing()));
                            page = new StringBuilder();
                        }
                        page.append(word).append(' ');
                    }
                    page.append("\n\n");
                } else {
                    page = new StringBuilder(candidate);
                }
                pageHasEntry = true;
            }
            if (!page.isEmpty()) pages.add(Component.literal(page.toString().stripTrailing()));
        }
        return pages;
    }

    private static int lines(Font font, String text) {
        return font.split(Component.literal(text), PAGE_WIDTH).size();
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
