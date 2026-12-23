package com.middlemanagement.client.screen;

import com.middlemanagement.career.ActiveTask;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.RewardOption;
import com.middlemanagement.career.TaskType;
import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.client.ClientCareer;
import com.middlemanagement.client.ClientValues;
import com.middlemanagement.client.TaskText;
import com.middlemanagement.economy.SampleEntry;
import com.middlemanagement.economy.ShopRules;
import com.middlemanagement.economy.ShopTable;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The desk computer (and, with {@code pager = true}, the Company Pager). Tabs:
 * TASKS (assignments, board, directive), INBOX (memos and the story), REWARDS (promotion picks),
 * SHOP and SAMPLES (from Level 4, desk only).
 */
public class DeskScreen extends TerminalScreen {
    public enum Tab { TASKS, INBOX, REWARDS, PROJECT, SHOP, SAMPLES, LOCATE, CAMERAS, BENEFITS, SPECIAL }

    private static final int ROW = 11;
    /** Extra height taken by a second row of tabs when they don't fit on one line. */
    private int tabExtra;

    private int bodyTop() {
        return top + 40 + tabExtra;
    }

    private int shopRows() {
        return Math.max(4, (PANEL_H - 40 - tabExtra - 18 - 24 - ROW) / 15);
    }

    private int sampleRows() {
        return Math.max(4, (PANEL_H - 40 - tabExtra - ROW - 24) / 15);
    }

    private final boolean pager;
    /** Opened from an Inbox Chute: like the pager, but delivery hand-ins are allowed. */
    private final boolean chute;
    /** Pocket computer: the pager view plus the shop and mob drop sales. */
    private final boolean pocket;
    private EditBox qtyBox;
    private String qty = "1";
    private boolean typingQty;
    private Tab tab = Tab.TASKS;

    /** Opens on a given tab (used by the screenshot run). */
    /** Opens the shop on the Enchantment Catalog (screenshots). */
    public DeskScreen withCatalog() {
        catalog = true;
        return withTab(Tab.SHOP);
    }

    /** Opens the shop with a search typed in (screenshots). */
    public DeskScreen withSearch(String text) {
        search = text;
        return withTab(Tab.SHOP);
    }

    /** Opens the shop on the standing orders (screenshots). */
    public DeskScreen withOrders() {
        standing = true;
        return withTab(Tab.SHOP);
    }

    public DeskScreen withTab(Tab tab) {
        this.tab = tab;
        return this;
    }

    /** Opens a memo, scrolled (screenshots). */
    public DeskScreen withMemo(int memo, int scroll) {
        this.memoOpen = memo;
        this.memoScroll = scroll;
        return withTab(Tab.INBOX);
    }
    private int seenVersion = -1;
    /** Paperwork form being filled in, or null. */
    private ActiveTask form;
    /** When the open form appeared (its clock); see Paperwork.SECONDS. */
    private long formOpenedAt;
    private EditBox formBox;
    private EditBox searchBox;
    private String search = "";
    private int shopPage;
    private int samplePage;
    private int memoOpen = -1;
    /** Memos this screen already reported as read (the server's answer arrives with the next sync). */
    private final java.util.Set<Integer> readSent = new java.util.HashSet<>();
    private int memoScroll;

    public DeskScreen(BlockPos source, boolean pager) {
        this(source, pager, false);
    }

    public DeskScreen(BlockPos source, boolean pager, boolean chute) {
        this(source, pager, chute, false);
    }

    public DeskScreen(BlockPos source, boolean pager, boolean chute, boolean pocket) {
        super(Component.translatable(pocket ? "middlemanagement.pocket.title" : chute ? "middlemanagement.chute.title"
                : pager ? "middlemanagement.pager.title" : "middlemanagement.desk.title"), source);
        this.pager = pager;
        this.chute = chute;
        this.pocket = pocket;
    }

    /** The shop and mob drop tabs show at your desk and on the pocket computer. */
    private boolean shopHere() {
        return !pager || pocket;
    }

    private CareerData data() {
        return ClientCareer.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (seenVersion != ClientCareer.version()) {
            rebuildWidgets();
        }
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientCareer.version();
        CareerData d = data();
        if (form != null && d.findActive(form.id).isEmpty()) {
            form = null;
        }
        if (tab == Tab.REWARDS && d.pendingRewards.isEmpty()) tab = Tab.TASKS;
        if (tab == Tab.PROJECT && !hasProject(d)) tab = Tab.TASKS;
        if ((tab == Tab.SHOP || tab == Tab.SAMPLES) && (!shopHere() || !CareerLevels.hasShop(d.level))) tab = Tab.TASKS;
        if (!tabShown(d, tab)) tab = Tab.TASKS;

        // Tab bar: wraps onto a second line when the tabs don't fit.
        int x = left + 10;
        int y = top + 20;
        tabExtra = 0;
        for (Tab t : Tab.values()) {
            if (!tabShown(d, t)) continue;
            Component label = Component.translatable("middlemanagement.desk.tab." + t.name().toLowerCase(Locale.ROOT));
            int unread = t == Tab.INBOX ? com.middlemanagement.career.Inbox.unread(d) : 0;
            if (unread > 0) label = Component.translatable("middlemanagement.desk.tab.inbox_unread", unread);
            int w = font.width("[ ") + font.width(label) + font.width(" ]");
            if (x + w > rightEdge() && x > left + 10) {
                x = left + 10;
                y += 12;
                tabExtra += 12;
            }
            TerminalButton b = new TerminalButton(x, y, label, () -> {
                tab = t;
                form = null;
                memoOpen = -1;
                rebuildWidgets();
            });
            b.active = tab != t;
            addRenderableWidget(b);
            x += b.getWidth() + 6;
        }

        int bodyY = bodyTop();
        switch (tab) {
            case TASKS -> initTasks(bodyY);
            case INBOX -> initInbox(bodyY);
            case REWARDS -> initRewards(bodyY);
            case SHOP -> initShop(bodyY);
            case SAMPLES -> initSamples(bodyY);
            case PROJECT -> initProject(bodyY);
            case LOCATE -> initLocate(bodyY);
            case CAMERAS -> initCameras(bodyY);
            case BENEFITS -> initBenefits(bodyY);
            case SPECIAL -> { }
        }
    }

    private boolean tabShown(CareerData d, Tab t) {
        return switch (t) {
            case REWARDS -> !d.pendingRewards.isEmpty();
            case PROJECT -> hasProject(d);
            case SHOP, SAMPLES -> shopHere() && CareerLevels.hasShop(d.level);
            case LOCATE -> locatorHere(d);
            case CAMERAS -> !pager && (d.level >= 3 || !d.company.getList("cameras", 10).isEmpty() || d.company.contains("drone"));
            case BENEFITS -> shopHere() && d.hired && d.level >= 2;
            case SPECIAL -> d.hired;
            default -> true;
        };
    }

    private int rightEdge() {
        return left + PANEL_W - 10;
    }

    /** Board rows show the task's name over what it asks for, while there's room; on a crowded desk, just what it asks for. */
    private static int boardRow(CareerData d) {
        return (d.active.size() + d.board.size()) * 2 <= 14 ? ROW * 2 : ROW;
    }

    /** A task's name, its one-line brief and what it asks for: the hover text on ACCEPT. */
    private static Component briefing(ActiveTask t) {
        net.minecraft.network.chat.MutableComponent out = TaskText.title(t).copy().withStyle(net.minecraft.ChatFormatting.GREEN);
        Component brief = TaskText.brief(t);
        if (brief != null) out.append("\n").append(brief.copy().withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
        return out.append("\n").append(TaskText.describe(t).withStyle(net.minecraft.ChatFormatting.WHITE));
    }

    private void addRight(int y, Component label, Runnable action) {
        TerminalButton b = new TerminalButton(0, y, label, action);
        b.setX(rightEdge() - b.getWidth());
        addRenderableWidget(b);
    }

    private void initTasks(int y) {
        CareerData d = data();
        if (form != null) {
            formBox = new EditBox(font, left + 14, y + 40, PANEL_W - 28, 14, Component.empty());
            formBox.setMaxLength(64);
            formBox.setTextColor(GREEN);
            formBox.setBordered(true);
            addRenderableWidget(formBox);
            setInitialFocus(formBox);
            addRenderableWidget(new TerminalButton(left + 14, y + 62, Component.translatable("middlemanagement.desk.submit"), () -> {
                send(TerminalActions.PAPERWORK, form.id + "|" + formBox.getValue(), 0);
                form = null;
                rebuildWidgets();
            }));
            addRenderableWidget(new TerminalButton(left + 90, y + 62, Component.translatable("middlemanagement.desk.back"), () -> {
                form = null;
                rebuildWidgets();
            }));
            return;
        }
        // Active tasks: two lines each, buttons on the first line.
        y += ROW;
        for (ActiveTask t : d.active) {
            if (t.type == TaskType.PAPERWORK) {
                addRight(y, Component.translatable("middlemanagement.desk.open_form"), () -> {
                    form = t;
                    formOpenedAt = System.currentTimeMillis();
                    send(TerminalActions.FORM_OPEN, t.id, 0);
                    rebuildWidgets();
                });
            } else {
                boolean deliverHere = !t.needsDelivery() || !pager || chute || pocket;
                TerminalButton file = new TerminalButton(0, y, Component.translatable("middlemanagement.desk.file"),
                        () -> send(TerminalActions.FILE, t.id, 0));
                file.active = t.objectiveDone() && deliverHere;
                TerminalButton drop = new TerminalButton(0, y, Component.translatable("middlemanagement.desk.abandon"),
                        () -> minecraft.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(yes -> {
                            minecraft.setScreen(this);
                            if (yes) send(TerminalActions.ABANDON, t.id, 0);
                        }, Component.translatable("middlemanagement.desk.abandon_confirm"), TaskText.title(t))));
                drop.setX(rightEdge() - drop.getWidth());
                file.setX(drop.getX() - file.getWidth() - 6);
                addRenderableWidget(file);
                addRenderableWidget(drop);
            }
            y += ROW * 2;
        }
        if (d.active.isEmpty()) y += ROW;
        // Directive
        y += 4 + ROW;
        if (d.level >= CareerLevels.DIRECTIVE_LEVEL && d.directiveOffer != null && !d.hasActiveDirective() && d.directiveCharges > 0) {
            TerminalButton b = new TerminalButton(0, y, Component.translatable("middlemanagement.desk.accept"), () -> send(TerminalActions.ACCEPT_DIRECTIVE, "", 0));
            b.setX(rightEdge() - b.getWidth());
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(briefing(d.directiveOffer)));
            addRenderableWidget(b);
        }
        y += ROW + 4;
        // Board
        y += ROW;
        boolean full = d.regularActiveCount() >= com.middlemanagement.career.PromotionPerks.maxActiveTasks(d.level);
        for (int i = 0; i < d.board.size(); i++) {
            int slot = i;
            TerminalButton b = new TerminalButton(0, y, Component.translatable("middlemanagement.desk.accept"),
                    () -> send(TerminalActions.ACCEPT, "", slot));
            b.setX(rightEdge() - b.getWidth());
            b.active = !full;
            b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(briefing(d.board.get(i))));
            addRenderableWidget(b);
            y += boardRow(d);
        }
        if (com.middlemanagement.career.CareerService.canRequestOvertime(d, java.time.LocalDate.now().toEpochDay())) {
            addRight(y, Component.translatable("middlemanagement.desk.overtime"), () -> send(TerminalActions.OVERTIME, "", 0));
        }
        if (d.level >= CareerLevels.REROLL_LEVEL) {
            TerminalButton reroll = new TerminalButton(left + 14, top + PANEL_H - 16,
                    Component.translatable("middlemanagement.desk.reroll"), () -> send(TerminalActions.REROLL, "", 0));
            reroll.active = d.rerollDay != currentGameDay();
            addRenderableWidget(reroll);
        }
    }

    private long currentGameDay() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getDayTime() / 24000L : -1;
    }

    private void initInbox(int y) {
        if (memoOpen >= 0) {
            addRenderableWidget(new TerminalButton(left + 14, top + PANEL_H - 16, Component.translatable("middlemanagement.desk.back"), () -> {
                memoOpen = -1;
                memoScroll = 0;
                rebuildWidgets();
            }));
            addRight(top + PANEL_H - 16, Component.literal("v"), () -> memoScroll++);
            TerminalButton up = new TerminalButton(0, top + PANEL_H - 16, Component.literal("^"), () -> memoScroll = Math.max(0, memoScroll - 1));
            up.setX(rightEdge() - 50);
            addRenderableWidget(up);
            return;
        }
        int level = Math.max(1, data().level);
        int row = 0;
        // Round 16: after Herobrine is sent home the board's memo (13) sits on top of the company's.
        if (com.middlemanagement.union.Union.board(data())) {
            int board = com.middlemanagement.union.Union.BOARD_MEMO;
            addRenderableWidget(new TerminalButton(left + 14, y, subject(board), () -> {
                memoOpen = board;
                memoScroll = 0;
                rebuildWidgets();
            }));
            row++;
        }
        for (int memo = level; memo >= 1; memo--) {
            int m = memo;
            addRenderableWidget(new TerminalButton(left + 14, y + row * ROW, subject(memo), () -> {
                memoOpen = m;
                memoScroll = 0;
                rebuildWidgets();
            }));
            row++;
        }
        // Round 15: Dr. Pike's personal emails, newest first, in their own column on the right.
        int mails = com.middlemanagement.union.Union.mail(data());
        for (int i = 0; i < mails; i++) {
            int m = com.middlemanagement.union.Union.MAIL_BASE + mails - i;
            addRight(y + i * ROW, subject(m), () -> {
                memoOpen = m;
                memoScroll = 0;
                rebuildWidgets();
            });
        }
    }

    /** A memo's subject, flagged NEW until it's been read to the end. */
    private Component subject(int memo) {
        Component s = Component.translatable("middlemanagement.memo." + memo + ".subject");
        return com.middlemanagement.career.Inbox.isRead(data(), memo) ? s : Component.translatable("middlemanagement.desk.memo_new", s);
    }

    private void initRewards(int y) {
        CareerData d = data();
        if (d.pendingRewards.isEmpty()) return;
        List<RewardOption> choices = d.pendingRewards.get(0);
        y += ROW * 2;
        for (int i = 0; i < choices.size(); i++) {
            int index = i;
            addRight(y, Component.translatable("middlemanagement.desk.choose"), () -> send(TerminalActions.PICK_REWARD, "", index));
            y += ROW * 2;
        }
    }

    /** SHOP tab showing the Enchantment Catalog instead of items. */
    private boolean catalog;
    /** SHOP tab showing the standing orders instead of items. */
    private boolean standing;

    private record Book(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment, int level) {
        Component name() {
            return net.minecraft.world.item.enchantment.Enchantment.getFullname(enchantment, level);
        }

        String id() {
            return enchantment.unwrapKey().map(k -> k.location().toString()).orElse("");
        }

        ItemStack stack() {
            return net.minecraft.world.item.EnchantedBookItem.createForEnchantment(
                    new net.minecraft.world.item.enchantment.EnchantmentInstance(enchantment, level));
        }
    }

    /** Every catalogued book matching the search, cheapest first. */
    private List<Book> catalogList() {
        List<Book> out = new ArrayList<>();
        if (minecraft == null || minecraft.level == null) return out;
        String q = search.toLowerCase(Locale.ROOT).trim();
        var registry = minecraft.level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        int playerLevel = data().shopLevel();
        registry.holders().forEach(h -> {
            for (int lvl = 1; lvl <= h.value().getMaxLevel(); lvl++) {
                if (!ShopRules.catalogued(h, lvl, playerLevel)) continue;
                Book b = new Book(h, lvl);
                if (!q.isEmpty() && !b.name().getString().toLowerCase(Locale.ROOT).contains(q)) continue;
                out.add(b);
            }
        });
        int level = data().shopLevel();
        out.sort(java.util.Comparator.<Book>comparingLong(b -> ShopRules.bookPrice(b.enchantment(), b.level(), level))
                .thenComparing(b -> b.name().getString()));
        return out;
    }

    private List<Item> cachedShop = List.of();
    private String cachedShopKey = "";

    /** The filtered, sorted shop list. Cached: with tens of thousands of items in a big pack, rebuilding it every frame lags. */
    private List<Item> shopList() {
        CareerData d = data();
        String key = search + "|" + d.shopLevel() + "|" + d.scanned.size() + "|" + ShopTable.all().size();
        if (!key.equals(cachedShopKey)) {
            cachedShop = buildShopList(d);
            cachedShopKey = key;
        }
        return cachedShop;
    }

    private List<Item> buildShopList(CareerData d) {
        List<Item> list = new ArrayList<>();
        String q = search.toLowerCase(Locale.ROOT).trim();
        // "@mod" (or "@mod rest") filters by mod id or mod name, then by the rest of the text.
        String mod = null;
        if (q.startsWith("@")) {
            int space = q.indexOf(' ');
            mod = space < 0 ? q.substring(1) : q.substring(1, space);
            q = space < 0 ? "" : q.substring(space + 1).trim();
        }
        for (Item item : ShopTable.all().keySet()) {
            ResourceLocation rl = BuiltInRegistries.ITEM.getKey(item);
            ShopRules.Verdict verdict = ShopRules.check(item, d.shopLevel(), d.scanned);
            // Locked items stay on the list, greyed out. Other mods' items still need their scan to be listed at all.
            boolean locked = verdict == ShopRules.Verdict.UNEARNED
                    || verdict == ShopRules.Verdict.GATED && (!ShopRules.needsScan(item) || d.scanned.contains(rl.toString()));
            if (verdict != ShopRules.Verdict.OK && !locked) continue;
            if (mod != null && !mod.isEmpty() && !rl.getNamespace().contains(mod) && !modName(rl.getNamespace()).contains(mod)) continue;
            if (!q.isEmpty()) {
                String name = new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT);
                if (!name.contains(q) && !rl.toString().contains(q)) continue;
            }
            list.add(item);
        }
        // What you can buy first, then what's locked by the level it opens at. Cheapest first, alphabetical within a price.
        list.sort(java.util.Comparator.<Item>comparingInt(i -> Math.max(d.shopLevel(), ShopTable.get(i).level()))
                .thenComparing(i -> lockLabel(i, d) != null)
                .thenComparingLong(i -> ShopRules.unitPrice(i, d.shopLevel()))
                .thenComparing(i -> new ItemStack(i).getHoverName().getString()));
        return list;
    }

    /** "LEVEL 7" for an item the store lists but won't sell you yet, null for one it will. */
    private static Component lockLabel(Item item, CareerData d) {
        return switch (ShopRules.check(item, d.shopLevel(), d.scanned)) {
            case GATED -> Component.translatable("middlemanagement.shop.locked", ShopTable.get(item).level());
            case UNEARNED -> Component.translatable("middlemanagement.shop.locked.unearned");
            default -> null;
        };
    }

    private static final Map<String, String> MOD_NAMES = new java.util.HashMap<>();

    private static String modName(String namespace) {
        return MOD_NAMES.computeIfAbsent(namespace, ns -> net.neoforged.fml.ModList.get().getModContainerById(ns)
                .map(c -> c.getModInfo().getDisplayName().toLowerCase(Locale.ROOT)).orElse(ns));
    }

    private int quantity() {
        try {
            return Math.max(1, Math.min(com.middlemanagement.economy.EconomyService.MAX_BUY, Integer.parseInt(qty.trim())));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private void initShop(int y) {
        searchBox = new EditBox(font, left + 14, y, 150, 12, Component.translatable("middlemanagement.shop.search"));
        searchBox.setValue(search);
        searchBox.setTextColor(GREEN);
        searchBox.setHint(Component.translatable("middlemanagement.shop.search_hint"));
        searchBox.setResponder(s -> {
            if (!s.equals(search)) {
                search = s;
                shopPage = 0;
                rebuildWidgets();
            }
        });
        addRenderableWidget(searchBox);
        qtyBox = new EditBox(font, left + 14 + 150 + 44, y, 44, 12, Component.translatable("middlemanagement.shop.qty"));
        qtyBox.setValue(qty);
        qtyBox.setTextColor(AMBER);
        qtyBox.setMaxLength(4);
        qtyBox.setFilter(s -> s.chars().allMatch(Character::isDigit));
        qtyBox.setResponder(s -> {
            if (!s.equals(qty)) {
                qty = s;
                typingQty = true; // the rebuilt box must keep focus, or the next keystroke lands in search
                rebuildWidgets();
            }
        });
        addRenderableWidget(qtyBox);
        setInitialFocus(typingQty ? qtyBox : searchBox);
        typingQty = false;
        TerminalButton mode = new TerminalButton(left + 66, top + PANEL_H - 16,
                Component.translatable(catalog ? "middlemanagement.shop.mode_orders" : standing ? "middlemanagement.shop.mode_items" : "middlemanagement.shop.mode_books"), () -> {
            // Items, then books, then standing orders, then round again. The button names the next one.
            boolean toBooks = !catalog && !standing;
            standing = catalog;
            catalog = toBooks;
            shopPage = 0;
            rebuildWidgets();
        });
        addRenderableWidget(mode);
        if (catalog) {
            initCatalog(y);
            return;
        }
        if (standing) {
            initOrders(y);
            return;
        }
        List<Item> list = shopList();
        int pages = Math.max(1, (list.size() + shopRows() - 1) / shopRows());
        shopPage = Math.min(shopPage, pages - 1);
        int rowY = y + 18;
        int level = data().shopLevel();
        if (level < data().level) rowY += ROW; // room for the "raise your keycard" line
        int n = quantity();
        for (int i = shopPage * shopRows(); i < Math.min(list.size(), (shopPage + 1) * shopRows()); i++) {
            Item item = list.get(i);
            long price = ShopRules.unitPrice(item, level);
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            TerminalButton buy = new TerminalButton(0, rowY + 3, Component.translatable("middlemanagement.shop.buy"),
                    () -> send(TerminalActions.BUY, id, quantity()));
            boolean locked = lockLabel(item, data()) != null;
            // A locked item's button still answers: the desk says when it unlocks.
            buy.active = locked || data().credits >= price * n;
            buy.setX(rightEdge() - buy.getWidth());
            addRenderableWidget(buy);
            TerminalButton daily = new TerminalButton(0, rowY + 3, Component.translatable("middlemanagement.shop.daily"),
                    () -> send(TerminalActions.ORDER, id, quantity()));
            daily.setX(buy.getX() - 4 - daily.getWidth());
            daily.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("middlemanagement.shop.daily.tip")));
            daily.active = !locked && com.middlemanagement.economy.EconomyService.goopIn(item) == 0;
            addRenderableWidget(daily);
            rowY += 15;
        }
        TerminalButton prev = new TerminalButton(left + 14, top + PANEL_H - 16, Component.literal("<"), () -> {
            shopPage--;
            rebuildWidgets();
        });
        prev.active = shopPage > 0;
        addRenderableWidget(prev);
        TerminalButton next = new TerminalButton(left + 40, top + PANEL_H - 16, Component.literal(">"), () -> {
            shopPage++;
            rebuildWidgets();
        });
        next.active = shopPage < pages - 1;
        addRenderableWidget(next);
        addUndoButton();
    }

    private List<String> orderIds() {
        return com.middlemanagement.economy.StandingOrders.orders(data()).getAllKeys().stream().sorted().toList();
    }

    private void initOrders(int y) {
        int rowY = y + 18;
        for (String id : orderIds()) {
            TerminalButton stop = new TerminalButton(0, rowY + 3, Component.translatable("middlemanagement.orders.stop"),
                    () -> send(TerminalActions.ORDER_STOP, id, 0));
            stop.setX(rightEdge() - stop.getWidth());
            addRenderableWidget(stop);
            rowY += 15;
        }
    }

    private void renderOrders(GuiGraphics g, int y) {
        int x = left + 14;
        Component head = Component.translatable("middlemanagement.orders.header");
        text(g, head, left + PANEL_W - 10 - font.width(head), y + 2, DIM);
        int rowY = y + 18;
        int priceX = left + PANEL_W - 10 - 40 - 90;
        var orders = com.middlemanagement.economy.StandingOrders.orders(data());
        for (String id : orderIds()) {
            ItemStack stack = ItemMatch.displayStack(id);
            long price = com.middlemanagement.economy.StandingOrders.price(stack.getItem(), orders.getInt(id), data().shopLevel());
            g.renderItem(stack, x, rowY);
            text(g, clip(Component.translatable("middlemanagement.reward.item", orders.getInt(id), stack.getHoverName()), priceX - x - 26), x + 20, rowY + 4, GREEN);
            text(g, Component.literal(String.format("%,d", price)), priceX, rowY + 4, data().credits >= price ? AMBER : RED);
            rowY += 15;
        }
        wrapped(g, Component.translatable("middlemanagement.orders.help", com.middlemanagement.economy.StandingOrders.MAX_ORDERS), x, rowY + 6, PANEL_W - 28, DIM);
    }

    private void initCatalog(int y) {
        List<Book> list = catalogList();
        int pages = Math.max(1, (list.size() + shopRows() - 1) / shopRows());
        shopPage = Math.min(shopPage, pages - 1);
        int rowY = y + 18;
        int level = data().shopLevel();
        int n = Math.min(64, quantity());
        for (int i = shopPage * shopRows(); i < Math.min(list.size(), (shopPage + 1) * shopRows()); i++) {
            Book b = list.get(i);
            long price = ShopRules.bookPrice(b.enchantment(), b.level(), level);
            TerminalButton buy = new TerminalButton(0, rowY + 3, Component.translatable("middlemanagement.shop.buy"),
                    () -> send(TerminalActions.BUY_BOOK, b.id() + "|" + b.level(), Math.min(64, quantity())));
            buy.active = data().credits >= price * n;
            buy.setX(rightEdge() - buy.getWidth());
            addRenderableWidget(buy);
            rowY += 15;
        }
        TerminalButton prev = new TerminalButton(left + 14, top + PANEL_H - 16, Component.literal("<"), () -> {
            shopPage--;
            rebuildWidgets();
        });
        prev.active = shopPage > 0;
        addRenderableWidget(prev);
        TerminalButton next = new TerminalButton(left + 40, top + PANEL_H - 16, Component.literal(">"), () -> {
            shopPage++;
            rebuildWidgets();
        });
        next.active = shopPage < pages - 1;
        addRenderableWidget(next);
    }

    private void renderCatalog(GuiGraphics g, int y) {
        int x = left + 14;
        Component head = Component.translatable("middlemanagement.shop.catalog");
        text(g, head, left + PANEL_W - 10 - font.width(head), y + 2, DIM);
        int rowY = y + 18;
        int level = data().shopLevel();
        int n = Math.min(64, quantity());
        int priceX = left + PANEL_W - 10 - 40 - 90;
        List<Book> list = catalogList();
        for (int i = shopPage * shopRows(); i < Math.min(list.size(), (shopPage + 1) * shopRows()); i++) {
            Book b = list.get(i);
            long price = ShopRules.bookPrice(b.enchantment(), b.level(), level);
            g.renderItem(b.stack(), x, rowY);
            text(g, clip(b.name(), priceX - x - 26), x + 20, rowY + 4, GREEN);
            text(g, Component.literal(String.format("%,d", price * n)), priceX, rowY + 4, data().credits >= price * n ? AMBER : RED);
            rowY += 15;
        }
        if (list.isEmpty()) text(g, Component.translatable("middlemanagement.shop.empty"), x, rowY, DIM);
    }

    /** "UNDO: BOUGHT 64 TORCH" in the bottom-right corner, for the last trade. */
    private void addUndoButton() {
        com.middlemanagement.economy.Transaction tx = data().lastTransaction;
        if (tx == null) return;
        boolean bought = !tx.kind().equals("sell_sample");
        String id = bought ? tx.gotItem() : tx.paidItem();
        int count = bought ? tx.gotCount() : tx.paidCount();
        Component name = ItemMatch.displayStack(id).getHoverName();
        Component label = Component.translatable("middlemanagement.undo.button." + tx.kind(), count, name);
        TerminalButton undo = new TerminalButton(0, top + PANEL_H - 16, Component.literal(clip(label, 170).getString()),
                () -> send(TerminalActions.UNDO, "", 0));
        undo.setX(rightEdge() - undo.getWidth());
        addRenderableWidget(undo);
    }

    private static boolean hasProject(CareerData d) {
        return d.level >= com.middlemanagement.fortify.FortificationService.LEVEL && d.towerInfo.contains("fortified");
    }

    private void initProject(int y) {
        if (pager || data().towerInfo.getBoolean("fortified")) return;
        TerminalButton give = new TerminalButton(0, top + PANEL_H - 16, Component.translatable("middlemanagement.fortify.contribute"),
                () -> send(TerminalActions.CONTRIBUTE, "", 0));
        give.setX(rightEdge() - give.getWidth());
        addRenderableWidget(give);
    }

    private void renderProject(GuiGraphics g, int y) {
        int x = left + 14;
        CareerData d = data();
        text(g, Component.translatable("middlemanagement.fortify.title"), x - 4, y, AMBER);
        y += ROW + 2;
        if (d.towerInfo.getBoolean("fortified")) {
            text(g, Component.translatable("middlemanagement.fortify.complete"), x, y, GREEN);
            return;
        }
        for (String line : font.getSplitter().splitLines(Component.translatable("middlemanagement.fortify.brief"), PANEL_W - 28,
                net.minecraft.network.chat.Style.EMPTY).stream().map(net.minecraft.network.chat.FormattedText::getString).toList()) {
            text(g, Component.literal(line), x, y, DIM);
            y += ROW;
        }
        y += 4;
        net.minecraft.nbt.CompoundTag progress = d.towerInfo.getCompound("progress");
        for (java.util.Map.Entry<String, Integer> req : com.middlemanagement.fortify.FortificationService.REQUIREMENTS.entrySet()) {
            ItemStack stack = ItemMatch.displayStack(req.getKey());
            int have = progress.getInt(req.getKey());
            g.renderItem(stack, x, y);
            text(g, clip(stack.getHoverName(), 150), x + 20, y + 4, have >= req.getValue() ? DIM : GREEN);
            text(g, Component.literal(String.format("%,d / %,d", have, req.getValue())), x + 175, y + 4, have >= req.getValue() ? GREEN : AMBER);
            y += 15;
        }
    }

    private static boolean takesLoose(SampleEntry s) {
        return com.middlemanagement.economy.EconomyService.takesLoose(ItemMatch.displayStack(s.item()).getItem());
    }

    private void initSamples(int y) {
        List<SampleEntry> samples = ClientValues.samples();
        int pages = Math.max(1, (samples.size() + sampleRows() - 1) / sampleRows());
        samplePage = Math.min(samplePage, pages - 1);
        int rowY = y + ROW + 2;
        for (int i = samplePage * sampleRows(); i < Math.min(samples.size(), (samplePage + 1) * sampleRows()); i++) {
            SampleEntry s = samples.get(i);
            TerminalButton sell = new TerminalButton(0, rowY + 3, Component.translatable("middlemanagement.samples.sell"),
                    () -> send(TerminalActions.SELL_SAMPLE, s.item(), 0));
            sell.setX(rightEdge() - sell.getWidth());
            sell.active = takesLoose(s) && minecraft != null && minecraft.player != null
                    && ItemMatch.count(minecraft.player, s.item()) >= s.lot();
            addRenderableWidget(sell);
            rowY += 15;
        }
        TerminalButton prev = new TerminalButton(left + 14, top + PANEL_H - 16, Component.literal("<"), () -> {
            samplePage--;
            rebuildWidgets();
        });
        prev.active = samplePage > 0;
        addRenderableWidget(prev);
        TerminalButton next = new TerminalButton(left + 40, top + PANEL_H - 16, Component.literal(">"), () -> {
            samplePage++;
            rebuildWidgets();
        });
        next.active = samplePage < pages - 1;
        addRenderableWidget(next);
        addUndoButton();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CareerData d = data();
        String name = minecraft != null && minecraft.player != null ? minecraft.player.getGameProfile().getName() : "";
        Component header = Component.translatable("middlemanagement.desk.header", name.toUpperCase(Locale.ROOT), d.level,
                Component.translatable(CareerLevels.titleKey(d.level)));
        Component right = d.level >= CareerLevels.MAX_LEVEL
                ? (com.middlemanagement.career.Shares.next(d) > 0
                        ? Component.translatable("middlemanagement.desk.shares", com.middlemanagement.career.Shares.get(d), com.middlemanagement.career.Shares.next(d))
                        : Component.translatable("middlemanagement.desk.shares_all", com.middlemanagement.career.Shares.get(d)))
                : Component.translatable("middlemanagement.desk.points", d.points, d.pointsForNextLevel());
        if (CareerLevels.hasShop(d.level)) {
            right = Component.translatable("middlemanagement.desk.points_credits", right, String.format("%,d", d.credits));
        }
        text(g, right, left + PANEL_W - 10 - font.width(right), top + 7, AMBER);
        text(g, clip(header, PANEL_W - 30 - font.width(right)), left + 10, top + 7, DIM);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);
        g.fill(left + 10, top + 32 + tabExtra, left + PANEL_W - 10, top + 33 + tabExtra, DIM);

        int y = bodyTop();
        switch (tab) {
            case TASKS -> renderTasks(g, y);
            case INBOX -> renderInbox(g, y);
            case REWARDS -> renderRewards(g, y);
            case SHOP -> renderShop(g, y);
            case SAMPLES -> renderSamples(g, y);
            case PROJECT -> renderProject(g, y);
            case LOCATE -> renderLocate(g, y);
            case CAMERAS -> renderCameras(g, y);
            case BENEFITS -> renderBenefits(g, y);
            case SPECIAL -> renderSpecial(g, y);
        }
    }

    private void renderTasks(GuiGraphics g, int y) {
        CareerData d = data();
        int x = left + 14;
        int textWidth = PANEL_W - 120;
        if (form != null) {
            long left = com.middlemanagement.career.Paperwork.SECONDS * 1000L - (System.currentTimeMillis() - formOpenedAt);
            text(g, Component.translatable("middlemanagement.desk.form_instructions", com.middlemanagement.career.Paperwork.SECONDS), x, y, DIM);
            text(g, Component.literal(form.code + (cursorOn() ? "_" : "")), x, y + 16, AMBER);
            // Past the clock the form still files, for credits only (no task credit).
            text(g, left > 0 ? Component.literal(String.format("TIME LEFT: %.1f", left / 1000.0))
                    : Component.translatable("middlemanagement.desk.form_late"), x, y + 28, left < 5000 ? RED : AMBER);
            return;
        }
        text(g, Component.translatable("middlemanagement.desk.active", d.regularActiveCount(), com.middlemanagement.career.PromotionPerks.maxActiveTasks(d.level)), x - 4, y, DIM);
        y += ROW;
        for (ActiveTask t : d.active) {
            text(g, clip(TaskText.title(t), textWidth), x, y, t.directive ? AMBER : GREEN);
            text(g, clip(TaskText.describe(t).append(" - ").append(TaskText.progress(t, minecraft.player)), PANEL_W - 30), x + 6, y + ROW, DIM);
            y += ROW * 2;
        }
        if (d.active.isEmpty()) {
            text(g, Component.translatable("middlemanagement.desk.no_active"), x, y, DIM);
            y += ROW;
        }
        y += 4;
        text(g, Component.translatable("middlemanagement.desk.directive", d.directiveCharges), x - 4, y, DIM);
        y += ROW;
        if (d.level < CareerLevels.DIRECTIVE_LEVEL) {
            text(g, Component.translatable("middlemanagement.desk.directive_locked"), x, y, DIM);
        } else if (d.hasActiveDirective()) {
            text(g, Component.translatable("middlemanagement.desk.directive_active"), x, y, DIM);
        } else if (d.directiveOffer != null && d.directiveCharges > 0) {
            text(g, clip(TaskText.grade(d.directiveOffer).append(" ").append(TaskText.describe(d.directiveOffer)), textWidth), x, y, AMBER);
        } else {
            text(g, Component.translatable("middlemanagement.desk.directive_none"), x, y, DIM);
        }
        y += ROW + 4;
        text(g, Component.translatable("middlemanagement.desk.board"), x - 4, y, DIM);
        y += ROW;
        for (ActiveTask t : d.board) {
            if (boardRow(d) > ROW) {
                text(g, clip(TaskText.title(t), textWidth + 40), x, y, GREEN);
                text(g, clip(TaskText.describe(t), PANEL_W - 30), x + 6, y + ROW, DIM);
            } else {
                text(g, clip(TaskText.describe(t), textWidth + 40), x, y, GREEN);
            }
            y += boardRow(d);
        }
        if (d.board.isEmpty()) {
            text(g, Component.translatable("middlemanagement.desk.board_empty"), x, y, DIM);
            y += ROW;
        }
        Component team = teamLine(d);
        if (team != null && y + 4 + ROW < top + PANEL_H - 28) {
            text(g, clip(team, PANEL_W - 30), x - 4, y + 4, CYAN_TEXT);
        }
        long today = java.time.LocalDate.now().toEpochDay();
        int doneToday = d.completedDay == today ? d.completedToday : 0;
        if (doneToday > 0) {
            Component streak = Component.translatable("middlemanagement.desk.streak", doneToday);
            text(g, streak, left + PANEL_W - 10 - font.width(streak), top + PANEL_H - (pager ? 27 : 15), AMBER);
        }
        if (pager && !chute && !pocket) {
            text(g, Component.translatable("middlemanagement.pager.note"), left + PANEL_W - 10 - font.width(Component.translatable("middlemanagement.pager.note")),
                    top + PANEL_H - 15, DIM);
        }
    }

    private static final int CYAN_TEXT = 0xFF5FD7E0;

    /** "Team directive: Kill 150 hostile mobs (40/150, you: 12, 3 days left)", or null without a tower. */
    @org.jetbrains.annotations.Nullable
    public static Component teamLine(CareerData d) {
        net.minecraft.nbt.CompoundTag t = d.towerInfo.getCompound("team");
        if (!t.contains("kind")) return null;
        if (t.getBoolean("done")) return Component.translatable("middlemanagement.team.line_done", t.getInt("days"));
        Component goal = Component.translatable("middlemanagement.team." + t.getString("kind"), t.getInt("target"));
        return Component.translatable("middlemanagement.team.line", goal, t.getInt("progress"), t.getInt("target"), t.getInt("mine"), t.getInt("days"));
    }

    // ------------------------------------------------------------------ locator (Level 9, desk only)

    private static final int LIST_W = 210;
    private int locatePage;

    private boolean locatorHere(CareerData d) {
        return !pager && d.level >= com.middlemanagement.tracking.LocatorService.LEVEL;
    }

    private List<net.minecraft.client.multiplayer.PlayerInfo> locatorTargets() {
        List<net.minecraft.client.multiplayer.PlayerInfo> list = new ArrayList<>();
        if (minecraft == null || minecraft.getConnection() == null || minecraft.player == null) return list;
        for (var info : minecraft.getConnection().getOnlinePlayers()) {
            if (!info.getProfile().getId().equals(minecraft.player.getUUID())) list.add(info);
        }
        list.sort(java.util.Comparator.comparing(i -> i.getProfile().getName().toLowerCase(Locale.ROOT)));
        return list;
    }

    private int locateRows() {
        int avail = PANEL_H - 50 - tabExtra - ROW - 2 - 8 - 7 * ROW - 14;
        return Math.max(2, avail / 15);
    }

    private int mapPx() {
        return Math.max(65, Math.min(PANEL_H - 50 - tabExtra, PANEL_W - 30 - LIST_W));
    }

    private void initLocate(int y) {
        List<net.minecraft.client.multiplayer.PlayerInfo> targets = locatorTargets();
        int rows = locateRows();
        int pages = Math.max(1, (targets.size() + rows - 1) / rows);
        locatePage = Math.min(locatePage, pages - 1);
        int rowY = y + ROW + 2;
        int colRight = left + 10 + LIST_W;
        for (int i = locatePage * rows; i < Math.min(targets.size(), (locatePage + 1) * rows); i++) {
            String name = targets.get(i).getProfile().getName();
            TerminalButton view = new TerminalButton(0, rowY, Component.translatable("middlemanagement.locator.view"), () -> {
                send(TerminalActions.VIEW, name, 0);
                onClose();
            });
            view.setX(colRight - view.getWidth());
            view.active = data().credits >= com.middlemanagement.OfficeConfig.viewCost();
            addRenderableWidget(view);
            TerminalButton track = new TerminalButton(0, rowY, Component.translatable("middlemanagement.locator.track"),
                    () -> send(TerminalActions.LOCATE, name, 0));
            track.setX(view.getX() - 4 - track.getWidth());
            track.active = data().credits >= com.middlemanagement.OfficeConfig.locateCost();
            addRenderableWidget(track);
            rowY += 15;
        }
        if (pages > 1) {
            int py = y + ROW + 2 + rows * 15;
            TerminalButton prev = new TerminalButton(left + 14, py, Component.literal("<"), () -> {
                locatePage--;
                rebuildWidgets();
            });
            prev.active = locatePage > 0;
            addRenderableWidget(prev);
            TerminalButton next = new TerminalButton(left + 40, py, Component.literal(">"), () -> {
                locatePage++;
                rebuildWidgets();
            });
            next.active = locatePage < pages - 1;
            addRenderableWidget(next);
        }
    }

    private void renderLocate(GuiGraphics g, int y) {
        int x = left + 10;
        Component costs = Component.translatable("middlemanagement.locator.costs",
                compact(com.middlemanagement.OfficeConfig.locateCost()),
                compact(com.middlemanagement.OfficeConfig.viewCost()), com.middlemanagement.OfficeConfig.viewSeconds());
        text(g, clip(costs, LIST_W), x, y, DIM);
        List<net.minecraft.client.multiplayer.PlayerInfo> targets = locatorTargets();
        int rows = locateRows();
        int rowY = y + ROW + 2;
        int nameW = LIST_W - 12 - 8 - font.width("[ ][ ]  ")
                - font.width(Component.translatable("middlemanagement.locator.track"))
                - font.width(Component.translatable("middlemanagement.locator.view"));
        for (int i = locatePage * rows; i < Math.min(targets.size(), (locatePage + 1) * rows); i++) {
            var info = targets.get(i);
            net.minecraft.client.gui.components.PlayerFaceRenderer.draw(g, info.getSkin(), x, rowY, 8);
            text(g, clip(Component.literal(info.getProfile().getName()), nameW), x + 12, rowY, GREEN);
            rowY += 15;
        }
        if (targets.isEmpty()) {
            text(g, Component.translatable("middlemanagement.locator.nobody"), x, rowY, DIM);
        }

        // Intel lines under the list.
        var r = com.middlemanagement.client.ClientLocator.last();
        int iy = y + ROW + 2 + rows * 15 + 14;
        g.fill(x, iy - 5, x + LIST_W, iy - 4, DIM);
        int vx = x + 52;
        if (r == null) {
            text(g, Component.translatable("middlemanagement.locator.idle"), x, iy, DIM);
        } else {
            Component unknown = Component.literal("???");
            text(g, Component.translatable("middlemanagement.locator.k.target"), x, iy, DIM);
            Component age = Component.translatable("middlemanagement.locator.age", com.middlemanagement.client.ClientLocator.secondsSinceResult());
            text(g, age, x + LIST_W - font.width(age), iy, DIM);
            text(g, clip(Component.literal(r.name()), LIST_W - 56 - font.width(age)), vx, iy, GREEN);
            iy += ROW;
            text(g, Component.translatable("middlemanagement.locator.k.coords"), x, iy, DIM);
            text(g, Component.literal(r.x() + ", " + r.y() + ", " + r.z()), vx, iy, r.jammed() ? RED : AMBER);
            iy += ROW;
            text(g, Component.translatable("middlemanagement.locator.k.dim"), x, iy, DIM);
            text(g, r.jammed() ? unknown : Component.literal(prettyDim(r.dim())), vx, iy, GREEN);
            iy += ROW;
            text(g, Component.translatable("middlemanagement.locator.k.biome"), x, iy, DIM);
            text(g, r.jammed() || r.biome().isEmpty() ? unknown : clip(biomeName(r.biome()), LIST_W - 52), vx, iy, GREEN);
            iy += ROW;
            text(g, Component.translatable("middlemanagement.locator.k.health"), x, iy, DIM);
            text(g, r.jammed() ? unknown : Component.literal(String.format("%.0f / %.0f", r.health(), r.maxHealth())), vx, iy,
                    !r.jammed() && r.health() <= r.maxHealth() / 3 ? RED : GREEN);
            iy += ROW;
            text(g, Component.translatable("middlemanagement.locator.k.holding"), x, iy, DIM);
            if (r.jammed()) {
                text(g, unknown, vx, iy, GREEN);
            } else if (r.held().isEmpty()) {
                text(g, Component.translatable("middlemanagement.locator.empty_hand"), vx, iy, GREEN);
            } else {
                ItemStack held = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.held())));
                g.pose().pushPose();
                g.pose().translate(vx, iy - 1, 0);
                g.pose().scale(0.625F, 0.625F, 1);
                g.renderItem(held, 0, 0);
                g.pose().popPose();
                text(g, clip(held.getHoverName(), LIST_W - 64), vx + 12, iy, GREEN);
            }
            iy += ROW;
            text(g, Component.translatable("middlemanagement.locator.k.range"), x, iy, DIM);
            Component range = r.jammed() ? Component.translatable("middlemanagement.locator.no_fix")
                    : r.distance() < 0 ? Component.translatable("middlemanagement.locator.other_dim")
                    : Component.translatable("middlemanagement.locator.range", String.format("%,d", r.distance()), compass(r.bearing()));
            text(g, range, vx, iy, r.jammed() ? RED : GREEN);
        }

        // Map on the right.
        int px = mapPx();
        int mx = rightEdge() - px;
        int my = y;
        g.fill(mx - 2, my - 2, mx + px + 2, my + px + 2, DIM);
        g.fill(mx - 1, my - 1, mx + px + 1, my + px + 1, BG);
        if (r != null && com.middlemanagement.client.ClientLocator.hasMap()) {
            g.blit(com.middlemanagement.client.ClientLocator.MAP_TEXTURE, mx, my, px, px, 0, 0, 65, 65, 65, 65);
            // Grid and scanlines over the map.
            for (int k = 1; k < 4; k++) {
                g.fill(mx + px * k / 4, my, mx + px * k / 4 + 1, my + px, 0x3333FF66);
                g.fill(mx, my + px * k / 4, mx + px, my + px * k / 4 + 1, 0x3333FF66);
            }
            for (int sy = my; sy < my + px; sy += 2) g.fill(mx, sy, mx + px, sy + 1, 0x14000000);
            int cx = mx + px / 2, cy = my + px / 2;
            // You, if you're on the map.
            if (r.distance() >= 0) {
                double rad = Math.toRadians(r.bearing());
                double dx = -Math.sin(rad) * r.distance(), dz = Math.cos(rad) * r.distance();
                double scale = px / (double) (65 * 2);
                int ux = cx + (int) Math.round(dx * scale), uy = cy + (int) Math.round(dz * scale);
                if (ux > mx + 2 && ux < mx + px - 2 && uy > my + 2 && uy < my + px - 2) {
                    g.fill(ux - 2, uy - 2, ux + 2, uy + 2, 0xFF000000);
                    g.fill(ux - 1, uy - 1, ux + 1, uy + 1, GREEN);
                    text(g, Component.translatable("middlemanagement.locator.you"), ux + 4, uy - 4, GREEN);
                }
            }
            // The target: a blinking blip with a ring.
            int ring = 3 + (ticks % 20) / 3;
            int ringColor = 0xFFFF5555;
            g.fill(cx - ring, cy - ring, cx + ring + 1, cy - ring + 1, ringColor);
            g.fill(cx - ring, cy + ring, cx + ring + 1, cy + ring + 1, ringColor);
            g.fill(cx - ring, cy - ring, cx - ring + 1, cy + ring + 1, ringColor);
            g.fill(cx + ring, cy - ring, cx + ring + 1, cy + ring + 1, ringColor);
            g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFF000000);
            if ((ticks / 6) % 2 == 0) g.fill(cx - 1, cy - 1, cx + 2, cy + 2, RED);
            Component tag = Component.literal(r.name());
            g.fill(cx + 9, cy - 6, cx + 11 + font.width(tag), cy + 5, 0xAA000000);
            text(g, tag, cx + 10, cy - 4, RED);
            // North and scale.
            text(g, Component.literal("N"), mx + px / 2 - 2, my + 3, 0xFFFFFFFF);
            Component scaleText = Component.translatable("middlemanagement.locator.scale", 65 * 2);
            g.fill(mx + 3, my + px - 12, mx + 7 + font.width(scaleText), my + px - 2, 0xAA000000);
            text(g, scaleText, mx + 5, my + px - 11, GREEN);
        } else if (r != null && r.jammed()) {
            // Static.
            java.util.Random noise = new java.util.Random(ticks / 2);
            for (int sy = 0; sy < px; sy += 3) {
                for (int sx = 0; sx < px; sx += 3) {
                    int v = noise.nextInt(160);
                    g.fill(mx + sx, my + sy, mx + Math.min(px, sx + 3), my + Math.min(px, sy + 3), 0xFF000000 | v << 16 | v << 8 | v);
                }
            }
            Component lost = Component.translatable("middlemanagement.locator.no_signal");
            int w = font.width(lost);
            int bx0 = mx + (px - w) / 2 - 5, by0 = my + px / 2 - 8, bx1 = mx + (px + w) / 2 + 5, by1 = my + px / 2 + 7;
            g.fill(bx0, by0, bx1, by1, (ticks / 10) % 2 == 0 ? RED : 0xFF801818);
            g.fill(bx0 + 1, by0 + 1, bx1 - 1, by1 - 1, 0xF0000000);
            text(g, lost, mx + (px - w) / 2, my + px / 2 - 4, RED);
        } else {
            for (int k = 1; k < 4; k++) {
                g.fill(mx + px * k / 4, my, mx + px * k / 4 + 1, my + px, 0x2233FF66);
                g.fill(mx, my + px * k / 4, mx + px, my + px * k / 4 + 1, 0x2233FF66);
            }
            Component idle = Component.translatable("middlemanagement.locator.no_target");
            text(g, idle, mx + (px - font.width(idle)) / 2, my + px / 2 - 4, DIM);
        }
    }

    // ------------------------------------------------------------------ cameras

    private int cameraPage;

    private net.minecraft.nbt.ListTag cameraList() {
        return data().company.getList("cameras", 10);
    }

    private boolean hasDrone() {
        return data().company.contains("drone");
    }

    private int cameraRows() {
        return Math.max(3, (PANEL_H - 50 - tabExtra - ROW - 4 - 14 - 2 * ROW) / 15 - (hasDrone() ? 1 : 0));
    }

    /** Where camera rows start: below the header, and below the drone's row if you have one out. */
    private int cameraTop(int y) {
        return y + ROW + 4 + (hasDrone() ? 15 : 0);
    }

    private void initCameras(int y) {
        net.minecraft.nbt.ListTag cams = cameraList();
        int rows = cameraRows();
        int pages = Math.max(1, (cams.size() + rows - 1) / rows);
        cameraPage = Math.min(cameraPage, pages - 1);
        if (hasDrone()) {
            TerminalButton dv = new TerminalButton(0, y + ROW + 4, Component.translatable("middlemanagement.camera.view"), () -> {
                send(TerminalActions.DRONE_VIEW, "", 0);
                onClose();
            });
            dv.setX(rightEdge() - dv.getWidth());
            addRenderableWidget(dv);
        }
        int rowY = cameraTop(y);
        for (int i = cameraPage * rows; i < Math.min(cams.size(), (cameraPage + 1) * rows); i++) {
            net.minecraft.nbt.CompoundTag cam = cams.getCompound(i);
            int number = cam.getInt("n");
            TerminalButton view = new TerminalButton(0, rowY, Component.translatable("middlemanagement.camera.view"), () -> {
                send(TerminalActions.CAMERA_VIEW, "", number);
                onClose();
            });
            view.setX(rightEdge() - view.getWidth());
            view.active = !cam.getBoolean("jammed");
            addRenderableWidget(view);
            rowY += 15;
        }
        if (pages > 1) {
            int py = cameraTop(y) + rows * 15;
            TerminalButton prev = new TerminalButton(left + 14, py, Component.literal("<"), () -> {
                cameraPage--;
                rebuildWidgets();
            });
            prev.active = cameraPage > 0;
            addRenderableWidget(prev);
            TerminalButton next = new TerminalButton(left + 40, py, Component.literal(">"), () -> {
                cameraPage++;
                rebuildWidgets();
            });
            next.active = cameraPage < pages - 1;
            addRenderableWidget(next);
        }
    }

    private void renderCameras(GuiGraphics g, int y) {
        int x = left + 10;
        net.minecraft.nbt.ListTag cams = cameraList();
        text(g, Component.translatable("middlemanagement.camera.header", cams.size(), com.middlemanagement.OfficeConfig.cameraSeconds()), x, y, DIM);
        if (hasDrone()) {
            net.minecraft.nbt.CompoundTag dr = data().company.getCompound("drone");
            BlockPos dp = BlockPos.of(dr.getLong("pos"));
            int ry = y + ROW + 4;
            text(g, Component.literal("DRONE"), x + 4, ry + 1, AMBER);
            text(g, Component.translatable(dr.getBoolean("stay") ? "middlemanagement.drone.parked" : "middlemanagement.drone.following"),
                    x + 4 + font.width("CAM-00") + 8, ry + 1, GREEN);
            int secs = dr.getInt("fuel") / 20;
            Component info = Component.literal(dp.getX() + ", " + dp.getY() + ", " + dp.getZ() + "  FUEL " + secs / 60 + ":" + String.format("%02d", secs % 60));
            text(g, clip(info, PANEL_W - 140), x + 4 + font.width("CAM-00") + 8 + font.width("FOLLOWING") + 8, ry + 1, DIM);
        }
        if (cams.isEmpty()) {
            int ly = cameraTop(y) + 2;
            for (String key : new String[]{"middlemanagement.camera.empty1", "middlemanagement.camera.empty2", "middlemanagement.camera.empty3"}) {
                for (var line : font.split(Component.translatable(key), PANEL_W - 28)) {
                    g.drawString(font, line, x + 4, ly, GREEN, false);
                    ly += ROW;
                }
                ly += 4;
            }
            return;
        }
        int rows = cameraRows();
        int rowY = cameraTop(y);
        int viewW = font.width("[ ") + font.width(Component.translatable("middlemanagement.camera.view")) + font.width(" ]");
        for (int i = cameraPage * rows; i < Math.min(cams.size(), (cameraPage + 1) * rows); i++) {
            net.minecraft.nbt.CompoundTag cam = cams.getCompound(i);
            BlockPos pos = BlockPos.of(cam.getLong("pos"));
            int tx = x + 4;
            text(g, Component.literal(cam.getString("label")), tx, rowY + 1, AMBER);
            tx += font.width("CAM-00") + 8;
            Component where = Component.translatable(cam.getBoolean("village") ? "middlemanagement.camera.village" : "middlemanagement.camera.field");
            text(g, where, tx, rowY + 1, GREEN);
            tx += font.width("VILLAGE") + 8;
            Component coords = Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "  " + prettyDim(cam.getString("dim")));
            int statusW = cam.getBoolean("jammed") ? font.width(Component.translatable("middlemanagement.camera.jammed")) + 8 : 0;
            text(g, clip(coords, rightEdge() - viewW - 8 - statusW - tx), tx, rowY + 1, DIM);
            if (cam.getBoolean("jammed")) {
                Component st = Component.translatable("middlemanagement.camera.jammed");
                text(g, st, rightEdge() - viewW - 6 - font.width(st), rowY + 1, RED);
            }
            rowY += 15;
        }
        int hintY = cameraTop(y) + rows * 15 + 14;
        text(g, clip(Component.translatable("middlemanagement.camera.hint"), PANEL_W - 20), x, Math.min(hintY, top + PANEL_H - 12), DIM);
    }

    // ------------------------------------------------------------------ benefits

    private static final int BROW = 13;

    private int benefitRowY(int y, int index) {
        // Two lines of Employee of the Month, then a heading, four perks, a heading, three services.
        int base = y + 2 * ROW + 8;
        return index < 4 ? base + ROW + index * BROW : base + ROW + 4 * BROW + 6 + ROW + (index - 4) * BROW;
    }

    private void initBenefits(int y) {
        CareerData d = data();
        for (int i = 0; i < com.middlemanagement.company.Benefits.OFFERS.length; i++) {
            var offer = com.middlemanagement.company.Benefits.OFFERS[i];
            String id = offer.id();
            TerminalButton buy = new TerminalButton(0, benefitRowY(y, i), Component.translatable("middlemanagement.benefits.buy"),
                    () -> send(TerminalActions.BENEFIT, id, 0));
            buy.setX(rightEdge() - buy.getWidth());
            boolean owned = (id.equals("life") && com.middlemanagement.company.Benefits.policies(d) >= com.middlemanagement.company.Benefits.MAX_POLICIES)
                    || (id.equals("branch") && d.extras.getBoolean("branchBought"));
            boolean affordable = offer.paysInGoop(d.level)
                    ? com.middlemanagement.economy.GoopWallet.held(minecraft.player) >= offer.goopPrice(d.level)
                    : d.level >= CareerLevels.CREDITS_LEVEL && d.credits >= com.middlemanagement.company.Benefits.priceFor(offer, d);
            buy.active = d.level >= offer.level() && affordable && !owned;
            addRenderableWidget(buy);
        }
    }

    private void renderBenefits(GuiGraphics g, int y) {
        CareerData d = data();
        int x = left + 10;
        net.minecraft.nbt.CompoundTag e = d.company.getCompound("eotm");
        String last = e.getString("last");
        text(g, clip(Component.translatable("middlemanagement.eotm.line1", last.isEmpty() ? "-" : last, e.getLong("daysLeft")), PANEL_W - 20), x, y, AMBER);
        Component second = e.getInt("rank") > 0
                ? Component.translatable("middlemanagement.eotm.line2", e.getInt("rank"), e.getInt("mine"), e.getString("leader"), e.getInt("leaderCount"))
                : Component.translatable("middlemanagement.eotm.line2_none");
        if (e.getBoolean("bonus")) second = Component.translatable("middlemanagement.eotm.bonus", second);
        text(g, clip(second, PANEL_W - 20), x, y + ROW, e.getBoolean("bonus") ? GREEN : DIM);
        int base = y + 2 * ROW + 8;
        text(g, Component.translatable("middlemanagement.benefits.package"), x, base, DIM);
        text(g, Component.translatable("middlemanagement.benefits.services"), x, base + ROW + 4 * BROW + 6, DIM);
        long now = System.currentTimeMillis();
        int buyW = font.width("[ ") + font.width(Component.translatable("middlemanagement.benefits.buy")) + font.width(" ]");
        for (int i = 0; i < com.middlemanagement.company.Benefits.OFFERS.length; i++) {
            var offer = com.middlemanagement.company.Benefits.OFFERS[i];
            int ry = benefitRowY(y, i) + 1;
            text(g, Component.translatable("middlemanagement.benefits." + offer.id()), x + 4, ry, GREEN);
            Component state;
            int color = DIM;
            if (d.level < offer.level()) {
                state = Component.translatable("middlemanagement.benefits.locked", offer.level());
            } else if (offer.id().equals("life") && com.middlemanagement.company.Benefits.policies(d) > 0) {
                state = Component.translatable("middlemanagement.benefits.covered", com.middlemanagement.company.Benefits.policies(d),
                        com.middlemanagement.company.Benefits.MAX_POLICIES);
                color = GREEN;
            } else if (offer.id().equals("branch") && d.extras.getBoolean("branchBought")) {
                state = Component.translatable("middlemanagement.benefits.issued");
                color = GREEN;
            } else if (!offer.service() && d.extras.getLong("perk_" + offer.id()) > now) {
                long left = d.extras.getLong("perk_" + offer.id()) - now;
                state = Component.translatable("middlemanagement.benefits.active", left / 86_400_000L, left / 3_600_000L % 24);
                color = GREEN;
            } else {
                state = Component.translatable("middlemanagement.benefits.desc." + offer.id());
            }
            int priceX = rightEdge() - buyW - 6;
            if (d.level < CareerLevels.CREDITS_LEVEL && !offer.paysInGoop(d.level) && d.level >= offer.level()) {
                state = Component.translatable("middlemanagement.benefits.locked", CareerLevels.CREDITS_LEVEL);
                color = DIM;
            }
            Component price = offer.paysInGoop(d.level)
                    ? Component.translatable("middlemanagement.benefits.goop_price", offer.goopPrice(d.level))
                    : d.level < CareerLevels.CREDITS_LEVEL ? Component.literal("-") : Component.literal(compact(com.middlemanagement.company.Benefits.priceFor(offer, d)) + " CR");
            text(g, price, priceX - font.width(price), ry, AMBER);
            int stateX = x + 4 + 104;
            text(g, clip(state, priceX - font.width(price) - 8 - stateX), stateX, ry, color);
        }
    }

    // ------------------------------------------------------------------ special projects

    private void renderSpecial(GuiGraphics g, int y) {
        CareerData d = data();
        var projects = com.middlemanagement.research.SpecialProjects.available();
        int x = left + 10;
        text(g, clip(Component.translatable("middlemanagement.project.header",
                com.middlemanagement.research.SpecialProjects.doneCount(d), projects.size()), PANEL_W - 20), x, y, DIM);
        int rowY = y + 13;
        int rowH = Math.max(9, Math.min(11, (top + PANEL_H - 6 - rowY) / projects.size()));
        for (var p : projects) {
            boolean done = com.middlemanagement.research.SpecialProjects.done(d, p.id());
            Component title = Component.literal(done ? "[X] " : "[ ] ").append(Component.translatable("middlemanagement.project." + p.id()));
            Component reward = done ? Component.translatable("middlemanagement.project.filed_short")
                    : Component.translatable("middlemanagement.project." + p.id() + ".reward",
                    compact(com.middlemanagement.research.SpecialProjects.credits(p, d.level)));
            int rw = Math.min(font.width(reward), PANEL_W / 2 - 10);
            text(g, clip(reward, rw), rightEdge() - rw, rowY, done ? DIM : AMBER);
            text(g, clip(title, rightEdge() - rw - 8 - x), x, rowY, done ? DIM : GREEN);
            rowY += rowH;
        }
    }

    /** 25000 -> "25K", 1500000 -> "1.5M"; small or odd numbers keep their digits. */
    private static String compact(long n) {
        if (n >= 1_000_000 && n % 100_000 == 0) return (n % 1_000_000 == 0 ? String.valueOf(n / 1_000_000) : String.valueOf(n / 100_000 / 10.0)) + "M";
        if (n >= 10_000 && n % 1_000 == 0) return (n / 1_000) + "K";
        return String.format("%,d", n);
    }

    private static String prettyDim(String id) {
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        StringBuilder b = new StringBuilder();
        for (String word : path.split("[_/]")) {
            if (word.isEmpty()) continue;
            if (!b.isEmpty()) b.append(' ');
            b.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return b.toString();
    }

    private static Component biomeName(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Component.literal(id) : Component.translatable("biome." + rl.getNamespace() + "." + rl.getPath());
    }

    private static String compass(float bearing) {
        String[] points = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return points[Math.floorMod(Math.round(bearing / 45F), 8)];
    }

    private Component clip(Component c, int width) {
        String s = c.getString();
        if (font.width(s) <= width) return c;
        return Component.literal(font.plainSubstrByWidth(s, width - font.width("...")) + "...");
    }

    /**
     * A promotion memo: the letter, its P.S. and what the new level brings. The reader's name is passed in as %1$s,
     * for the letters that use it (so a literal percent sign in a memo is written %% in the lang file).
     */
    static Component memoText(int memo) {
        String base = "middlemanagement.memo." + memo;
        var player = net.minecraft.client.Minecraft.getInstance().player;
        Component name = player != null ? player.getName() : Component.literal("Employee");
        var out = Component.empty();
        if (com.middlemanagement.union.Union.late(com.middlemanagement.client.ClientCareer.get(), memo)) {
            out.append(Component.translatable("middlemanagement.memo.late").withStyle(net.minecraft.ChatFormatting.AQUA)).append("\n\n");
        }
        out.append(Component.translatable(base + ".body", name));
        if (net.minecraft.client.resources.language.I18n.exists(base + ".ps")) {
            out.append("\n\n").append(Component.translatable(base + ".ps", name));
        }
        if (net.minecraft.client.resources.language.I18n.exists(base + ".unlocks")) {
            out.append("\n\n").append(Component.translatable("middlemanagement.memo.unlocks_header"))
                    .append("\n").append(Component.translatable(base + ".unlocks"));
        }
        return out;
    }

    private void renderInbox(GuiGraphics g, int y) {
        int x = left + 14;
        if (memoOpen < 0) {
            return;
        }
        text(g, Component.translatable("middlemanagement.memo." + memoOpen + ".subject"), x, y, AMBER);
        String fromKey = "middlemanagement.memo." + memoOpen + ".from";
        text(g, Component.translatable(net.minecraft.client.resources.language.I18n.exists(fromKey) ? fromKey : "middlemanagement.memo.from"), x, y + ROW, DIM);
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(memoText(memoOpen), PANEL_W - 28);
        int ly = y + ROW * 2 + 4;
        // Stop above the BACK / scroll buttons, wherever the tab rows left the text's first line.
        int maxLines = Math.max(1, (top + PANEL_H - 20 - ly) / 10);
        memoScroll = Math.max(0, Math.min(memoScroll, Math.max(0, lines.size() - maxLines)));
        for (int i = memoScroll; i < Math.min(lines.size(), memoScroll + maxLines); i++) {
            g.drawString(font, lines.get(i), x, ly, GREEN, false);
            ly += 10;
        }
        // Read once the last line has been on screen.
        if (memoScroll + maxLines >= lines.size() && !com.middlemanagement.career.Inbox.isRead(data(), memoOpen) && readSent.add(memoOpen)) {
            send(TerminalActions.READ_MEMO, "", memoOpen);
        }
    }

    private void renderRewards(GuiGraphics g, int y) {
        CareerData d = data();
        if (d.pendingRewards.isEmpty()) return;
        int x = left + 14;
        text(g, Component.translatable("middlemanagement.desk.rewards_intro"), x, y, AMBER);
        y += ROW * 2;
        for (RewardOption o : d.pendingRewards.get(0)) {
            if (o.isCredits()) {
                text(g, Component.translatable("middlemanagement.reward.credits", String.format("%,d", o.credits())), x + 20, y, GREEN);
            } else {
                ResourceLocation id = ResourceLocation.tryParse(o.item());
                ItemStack stack = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
                g.renderItem(stack, x, y - 4);
                text(g, Component.translatable("middlemanagement.reward.item", o.count(), stack.getHoverName()), x + 20, y, GREEN);
            }
            y += ROW * 2;
        }
    }

    private void renderShop(GuiGraphics g, int y) {
        int x = left + 14;
        text(g, Component.translatable("middlemanagement.shop.qty"), x + 150 + 8, y + 2, DIM);
        if (catalog) {
            renderCatalog(g, y);
            return;
        }
        if (standing) {
            renderOrders(g, y);
            return;
        }
        List<Item> list = shopList();
        Component tier = Component.translatable("middlemanagement.shop.tier", data().shopLevel());
        text(g, tier, left + PANEL_W - 10 - font.width(tier), y + 2, DIM);
        int rowY = y + 18;
        int level = data().shopLevel();
        if (level < data().level) {
            Component behind = Component.translatable("middlemanagement.shop.keycard_behind", Math.max(0, data().keycardLevel), data().level);
            text(g, clip(behind, PANEL_W - 28), x, rowY, AMBER);
            rowY += ROW;
        }
        int n = quantity();
        int dailyW = font.width("[  ]") + font.width(Component.translatable("middlemanagement.shop.daily")) + 4;
        int priceX = left + PANEL_W - 10 - 40 - 74 - dailyW;
        for (int i = shopPage * shopRows(); i < Math.min(list.size(), (shopPage + 1) * shopRows()); i++) {
            ItemStack stack = new ItemStack(list.get(i));
            long price = ShopRules.unitPrice(list.get(i), level);
            g.renderItem(stack, x, rowY);
            int nameW = priceX - x - 26;
            Component lock = lockLabel(list.get(i), data());
            text(g, clip(stack.getHoverName(), nameW), x + 20, rowY + 4, lock == null ? GREEN : DIM);
            String p = n > 1 ? String.format("%,d", price * n) : String.format("%,d", price);
            if (lock != null) text(g, lock, priceX, rowY + 4, DIM);
            else text(g, Component.literal(p), priceX, rowY + 4, data().credits >= price * n ? AMBER : RED);
            rowY += 15;
        }
        if (list.isEmpty()) {
            text(g, Component.translatable(search.startsWith("@") ? "middlemanagement.shop.empty_mod" : "middlemanagement.shop.empty"), x, rowY, DIM);
        }
    }

    private void renderSamples(GuiGraphics g, int y) {
        int x = left + 14;
        CareerData d = data();
        text(g, Component.translatable("middlemanagement.samples.header"), x - 4, y, DIM);
        Component stored = Component.translatable("middlemanagement.samples.stored", String.format("%,d", d.company.getLong("goop")));
        text(g, stored, left + PANEL_W - 10 - font.width(stored), y, AMBER);
        int rowY = y + ROW + 2;
        List<SampleEntry> samples = ClientValues.samples();
        for (int i = samplePage * sampleRows(); i < Math.min(samples.size(), (samplePage + 1) * sampleRows()); i++) {
            SampleEntry s = samples.get(i);
            ItemStack stack = ItemMatch.displayStack(s.item());
            long pay = com.middlemanagement.economy.EconomyService.lotBlobs(s, ClientValues.valueOf(s));
            boolean discovery = !d.samplesEverSold.contains(s.item());
            g.renderItem(stack, x, rowY);
            text(g, Component.translatable("middlemanagement.samples.row", s.lot(), stack.getHoverName()), x + 20, rowY + 4, GREEN);
            Component payText = takesLoose(s) ? Component.literal(String.format("%,d", discovery ? pay * 2 : pay) + (discovery ? " *" : ""))
                    : Component.translatable("middlemanagement.samples.kills_tag");
            text(g, payText, x + 190, rowY + 4, AMBER);
            rowY += 15;
        }
        text(g, Component.translatable("middlemanagement.samples.discovery_note"), x + 70, top + PANEL_H - 15, DIM);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Don't let the inventory key close the screen while typing.
        if ((form != null && formBox != null && formBox.isFocused()) || (tab == Tab.SHOP && ((searchBox != null && searchBox.isFocused()) || (qtyBox != null && qtyBox.isFocused())))) {
            if (keyCode == 256) { // Escape
                onClose();
                return true;
            }
            if (keyCode == 257 && form != null && formBox != null) { // Enter submits the form
                send(TerminalActions.PAPERWORK, form.id + "|" + formBox.getValue(), 0);
                form = null;
                rebuildWidgets();
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
