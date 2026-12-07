package com.middlemanagement.company;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.WaypointsPayload;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Map waypoints for employees: their own office, every company tower, the transit pads they may use and the company's
 * villages. The client hands them to a map mod if one is installed; /company waypoints lists them in chat too.
 * Sent on login, on changing dimension, and again within two minutes of anything on the list changing.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class WaypointService {
    public static final int OFFICE = 0;
    public static final int TOWER = 1;
    public static final int PAD = 2;
    public static final int VILLAGE = 3;

    /** What each player was last sent, so the two-minute check only sends when something changed. */
    private static final Map<UUID, Integer> LAST_SENT = new ConcurrentHashMap<>();

    private WaypointService() {}

    public record Mark(int kind, String name, String dim, BlockPos pos) {}

    public static List<Mark> marksFor(ServerPlayer player) {
        List<Mark> out = new ArrayList<>();
        CareerData data = CareerService.get(player);
        if (!data.hired) return out;
        for (ServerLevel level : player.server.getAllLevels()) {
            String dim = level.dimension().location().toString();
            for (TowerData.Tower t : TowerService.towers(level)) {
                boolean mine = data.tower != null && level.dimension().equals(data.towerDim) && t.origin.equals(data.tower);
                out.add(new Mark(mine ? OFFICE : TOWER,
                        Component.translatable(mine ? "middlemanagement.waypoint.office" : "middlemanagement.waypoint.tower").getString(),
                        dim, t.center()));
            }
        }
        TerritoryData territory = TerritoryData.get(player.server);
        for (TerritoryData.Pad p : territory.padsFor(player.getUUID(), true)) {
            String label = p.label() == null || p.label().isBlank()
                    ? Component.translatable("middlemanagement.waypoint.pad").getString() : p.label();
            out.add(new Mark(PAD, label, p.dim().location().toString(), p.pos().above()));
        }
        for (TerritoryData.Village v : territory.villages) {
            String name = v.name == null || v.name.isBlank()
                    ? Component.translatable("middlemanagement.waypoint.village").getString() : v.name;
            out.add(new Mark(VILLAGE, name, v.dim.location().toString(), v.bell.above()));
        }
        return out;
    }

    public static CompoundTag save(List<Mark> marks) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Mark m : marks) {
            CompoundTag c = new CompoundTag();
            c.putInt("kind", m.kind());
            c.putString("name", m.name());
            c.putString("dim", m.dim());
            c.putLong("pos", m.pos().asLong());
            list.add(c);
        }
        tag.put("marks", list);
        return tag;
    }

    public static List<Mark> load(CompoundTag tag) {
        List<Mark> out = new ArrayList<>();
        for (Tag t : tag.getList("marks", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            out.add(new Mark(c.getInt("kind"), c.getString("name"), c.getString("dim"), BlockPos.of(c.getLong("pos"))));
        }
        return out;
    }

    public static void send(ServerPlayer player) {
        if (!OfficeConfig.mapWaypoints()) return;
        List<Mark> marks = marksFor(player);
        LAST_SENT.put(player.getUUID(), marks.hashCode());
        com.middlemanagement.network.Net.send(player, new WaypointsPayload(save(marks)));
    }

    /** The chat list: one clickable line per place (click to put its coordinates in your chat box). */
    public static int list(ServerPlayer player) {
        List<Mark> marks = marksFor(player);
        if (marks.isEmpty()) {
            player.sendSystemMessage(Component.translatable("middlemanagement.waypoint.none"));
            return 0;
        }
        send(player);
        player.sendSystemMessage(Component.translatable("middlemanagement.waypoint.header", marks.size()).withStyle(ChatFormatting.GOLD));
        for (Mark m : marks) {
            BlockPos p = m.pos();
            // The bracket format most map mods recognize in chat, so clicking a shared line can add it there.
            String shared = "[name:\"" + m.name().replace("\"", "'") + "\", x:" + p.getX() + ", y:" + p.getY() + ", z:" + p.getZ()
                    + ", dim:" + m.dim() + "]";
            MutableComponent line = Component.literal(" - ").append(Component.literal(m.name()).withStyle(color(m.kind())))
                    .append(Component.literal(" " + p.getX() + " " + p.getY() + " " + p.getZ() + " (" + shortDim(m.dim()) + ")")
                            .withStyle(ChatFormatting.GRAY));
            line.withStyle(Style.EMPTY
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, shared))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("middlemanagement.waypoint.click"))));
            player.sendSystemMessage(line);
        }
        return marks.size();
    }

    private static ChatFormatting color(int kind) {
        return switch (kind) {
            case OFFICE -> ChatFormatting.WHITE;
            case TOWER -> ChatFormatting.YELLOW;
            case PAD -> ChatFormatting.AQUA;
            default -> ChatFormatting.GREEN;
        };
    }

    private static String shortDim(String dim) {
        int i = dim.indexOf(':');
        return i >= 0 ? dim.substring(i + 1) : dim;
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player);
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 2400 != 1200) return;
        if (!OfficeConfig.mapWaypoints()) return;
        Integer last = LAST_SENT.get(player.getUUID());
        if (last == null || last != marksFor(player).hashCode()) send(player);
    }
}
