package com.middlemanagement.client.screen;

import com.middlemanagement.career.TerminalActions;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModTags;
import com.middlemanagement.vehicle.SpeederEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A vehicle's fuel tank: a gauge, the three fuels it takes, how many of each you carry, and +1 / FILL buttons. */
public class FuelTankScreen extends TerminalScreen {
    private final int entityId;
    private int seenFuel = -1;

    public FuelTankScreen(int entityId) {
        super(Component.translatable("middlemanagement.fuel.title"), BlockPos.ZERO);
        this.entityId = entityId;
    }

    private SpeederEntity vehicle() {
        if (minecraft == null || minecraft.level == null) return null;
        return minecraft.level.getEntity(entityId) instanceof SpeederEntity s ? s : null;
    }

    private int carried(String kind) {
        if (minecraft == null || minecraft.player == null) return 0;
        int n = 0;
        var inv = minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && kind.equals(SpeederEntity.fuelKind(s))) n += s.getCount();
        }
        return n;
    }

    private static int perItem(String kind) {
        return switch (kind) {
            case "goop" -> SpeederEntity.GOOP_FUEL;
            case "enriched" -> SpeederEntity.ENRICHED_FUEL;
            default -> SpeederEntity.OTHER_FUEL;
        };
    }

    private static ItemStack icon(String kind) {
        return switch (kind) {
            case "goop" -> new ItemStack(ModItems.COMPANY_GOOP.get());
            case "enriched" -> new ItemStack(ModItems.ENRICHED_GOOP.get());
            default -> {
                Item bio = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mekanism", "bio_fuel"));
                if (bio == Items.AIR) {
                    for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(ModTags.SPEEDER_FUEL)) {
                        bio = holder.value();
                        break;
                    }
                }
                yield bio == Items.AIR ? new ItemStack(Items.WHEAT_SEEDS) : new ItemStack(bio);
            }
        };
    }

    private static String time(int ticks) {
        int secs = ticks / 20;
        return secs / 60 + ":" + String.format("%02d", secs % 60);
    }

    private int rowY(int i) {
        return top + 52 + i * 26;
    }

    @Override
    protected void init() {
        super.init();
        SpeederEntity v = vehicle();
        if (v == null) return;
        seenFuel = v.fuel();
        for (int i = 0; i < SpeederEntity.FUELS.length; i++) {
            String kind = SpeederEntity.FUELS[i];
            int y = rowY(i) + 3;
            boolean room = v.fuel() + perItem(kind) <= SpeederEntity.MAX_FUEL;
            boolean have = carried(kind) > 0;
            TerminalButton fill = new TerminalButton(0, y, Component.translatable("middlemanagement.fuel.fill"),
                    () -> send(TerminalActions.VEHICLE_FUEL, kind + "|fill", entityId));
            fill.setX(left + PANEL_W - 12 - fill.getWidth());
            fill.active = room && have;
            addRenderableWidget(fill);
            TerminalButton one = new TerminalButton(0, y, Component.literal("+1"),
                    () -> send(TerminalActions.VEHICLE_FUEL, kind + "|one", entityId));
            one.setX(fill.getX() - 4 - one.getWidth());
            one.active = room && have;
            addRenderableWidget(one);
        }
    }

    @Override
    public void tick() {
        super.tick();
        SpeederEntity v = vehicle();
        if (v == null || minecraft == null || minecraft.player == null || v.distanceToSqr(minecraft.player) > 64) {
            onClose();
            return;
        }
        if (v.fuel() != seenFuel || ticks % 10 == 0) rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        SpeederEntity v = vehicle();
        if (v == null) return;
        text(g, Component.translatable("middlemanagement.fuel.title"), left + 10, top + 7, GREEN);
        g.fill(left + 10, top + 17, left + PANEL_W - 10, top + 18, DIM);

        // Gauge on the left: a tall bar that empties from the top.
        int gx = left + 14, gy = top + 28, gw = 22, gh = PANEL_H - 70;
        g.fill(gx - 2, gy - 2, gx + gw + 2, gy + gh + 2, DIM);
        g.fill(gx, gy, gx + gw, gy + gh, 0xFF021006);
        int filled = Math.round(gh * (v.fuel() / (float) SpeederEntity.MAX_FUEL));
        int color = v.fuel() < SpeederEntity.MAX_FUEL / 6 ? RED : v.fuel() < SpeederEntity.MAX_FUEL / 3 ? AMBER : GREEN;
        g.fill(gx, gy + gh - filled, gx + gw, gy + gh, color);
        for (int i = 1; i < 6; i++) {
            int ty = gy + gh * i / 6;
            g.fill(gx, ty, gx + 5, ty + 1, 0xFF000000);
        }
        Component left1 = Component.literal(time(v.fuel()));
        text(g, left1, gx + gw / 2 - font.width(left1) / 2, gy + gh + 6, color);

        int tx = gx + gw + 16;
        text(g, Component.translatable("middlemanagement.fuel.flight", time(v.fuel()), time(SpeederEntity.MAX_FUEL)), tx, top + 28, AMBER);
        text(g, Component.translatable("middlemanagement.fuel.header"), tx, top + 40, DIM);
        for (int i = 0; i < SpeederEntity.FUELS.length; i++) {
            String kind = SpeederEntity.FUELS[i];
            int y = rowY(i);
            g.renderItem(icon(kind), tx, y + 1);
            text(g, Component.translatable("middlemanagement.fuel." + kind), tx + 20, y, GREEN);
            text(g, Component.translatable("middlemanagement.fuel.each", time(perItem(kind)), carried(kind)), tx + 20, y + 10, DIM);
        }
        int fy = top + PANEL_H - 24;
        text(g, Component.translatable("middlemanagement.fuel.note1"), left + 10, fy, DIM);
        text(g, Component.translatable("middlemanagement.fuel.note2"), left + 10, fy + 10, DIM);
    }
}
