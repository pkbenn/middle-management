package com.middlemanagement.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Prescience Crystal's screen: everyone online down the left, the one you click on the right. */
public class PrescienceScreen extends TerminalScreen {
    private final List<CompoundTag> players = new ArrayList<>();
    private int selected;

    public PrescienceScreen(CompoundTag data) {
        super(Component.translatable("item.middlemanagement.prescience_crystal"), BlockPos.ZERO);
        for (Tag t : data.getList("players", Tag.TAG_COMPOUND)) players.add((CompoundTag) t);
    }

    public static void open(CompoundTag data) {
        net.minecraft.client.Minecraft.getInstance().setScreen(new PrescienceScreen(data));
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < players.size() && i < (PANEL_H - 40) / 12; i++) {
            int index = i;
            addRenderableWidget(new TerminalButton(left + 10, top + 30 + i * 12, Component.literal(players.get(i).getString("name")), () -> selected = index));
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, Component.translatable("middlemanagement.prescience_crystal.title"), left + 10, top + 12, AMBER, false);
        if (players.isEmpty()) return;
        CompoundTag p = players.get(Math.min(selected, players.size() - 1));
        int x = left + PANEL_W / 2 - 10, y = top + 30;
        g.drawString(font, p.getString("name"), x, y, AMBER, false);
        y += 16;
        if (p.getBoolean("jammed")) {
            g.drawString(font, Component.translatable("middlemanagement.prescience_crystal.jammed"), x, y, RED, false);
            return;
        }
        ResourceLocation dim = ResourceLocation.parse(p.getString("dimension"));
        y = line(g, x, y, "dimension", Component.literal(dimensionName(dim)));
        y = line(g, x, y, "mod", Component.literal(modName(dim.getNamespace())));
        int level = p.getInt("level");
        y = line(g, x, y, "company_level", level > 0 ? Component.literal(String.valueOf(level)) : Component.translatable("middlemanagement.prescience_crystal.not_employed"));
        y = line(g, x, y, "health", Component.literal(String.format(Locale.ROOT, "%.0f / %.0f", p.getFloat("health"), p.getFloat("maxHealth"))));
        y = line(g, x, y, "armor", Component.literal(String.valueOf(p.getInt("armor"))));
        y = line(g, x, y, "xp", Component.literal(String.valueOf(p.getInt("xp"))));
        line(g, x, y, "status", Component.translatable("middlemanagement.prescience_crystal.status." + p.getString("status")));
    }

    private int line(GuiGraphics g, int x, int y, String key, Component value) {
        g.drawString(font, Component.translatable("middlemanagement.prescience_crystal." + key), x, y, DIM, false);
        g.drawString(font, value, x + 70, y, GREEN, false);
        return y + 12;
    }

    /** "minecraft:the_nether" as "The Nether", or the dimension's own translated name if its mod gives one. */
    static String dimensionName(ResourceLocation dim) {
        String key = "dimension." + dim.getNamespace() + "." + dim.getPath();
        if (I18n.exists(key)) return I18n.get(key);
        String path = dim.getPath().substring(dim.getPath().lastIndexOf('/') + 1);
        StringBuilder out = new StringBuilder();
        for (String word : path.split("_")) {
            if (word.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    /** The mod that adds a dimension, by its display name ("Minecraft" for vanilla). */
    static String modName(String namespace) {
        return ModList.get().getModContainerById(namespace).map(c -> c.getModInfo().getDisplayName()).orElse(namespace);
    }
}
