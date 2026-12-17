package com.middlemanagement.transit;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.machine.GoopCanisterBlockEntity;
import com.middlemanagement.machine.TransitPadBlock;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.worldgen.TowerData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Where a Transit Pad (or the lobby's Territory Terminal) can send you, what the trip costs, and the codes for private
 * pads.
 * <ul>
 *   <li>Company pads (village kiosks, tower lobbies), branch pads and the Territory Terminal: free.</li>
 *   <li>Public pads anyone placed: 1 Goop a trip from a Goop Canister touching the pad, however far you go.</li>
 *   <li>Private pads (Privacy Module fitted): the same Goop, but only open to someone who typed the pad's code, and
 *   they list that code's network.</li>
 * </ul>
 * Arriving is always free.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class PadService {
    public static final int GOOP_PER_TRIP = 1;
    public static final int CODE_MIN = 6;
    public static final int CODE_MAX = 12;
    public static final int LABEL_MAX = 24;
    /** Code tries (right or wrong) allowed per minute, so codes can't be guessed by brute force. */
    public static final int TRIES_PER_MINUTE = 5;

    /** The pad or terminal each player last opened. */
    private static final Map<UUID, Source> SOURCE = new HashMap<>();
    /** The private code each player last typed correctly, until they log out. */
    private static final Map<UUID, String> CODE = new HashMap<>();
    private static final Map<UUID, long[]> TRIES = new HashMap<>();

    private record Source(ResourceKey<Level> dim, BlockPos pos) {}

    /** What kind of place a trip leaves from. */
    public enum Kind { TERMINAL, LOBBY, COMPANY, BRANCH, PUBLIC, PRIVATE }

    /** A destination on the list: a registered pad, the player's tower lobby, or "back where I came from". */
    public record Dest(String id, String label, ResourceKey<Level> dim, BlockPos pos, String kind) {}

    private PadService() {}

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        SOURCE.remove(id);
        CODE.remove(id);
        TRIES.remove(id);
    }

    // ---- opening ----

    /** Right-click on a pad: remember it, send the list, open the screen. */
    public static void open(ServerPlayer player, BlockPos pad) {
        select(player, pad);
        Net.send(player, new OpenScreenPayload(OpenScreenPayload.TRANSIT, pad));
    }

    /** Makes this pad the one the player's screen shows, without opening it. */
    public static void select(ServerPlayer player, BlockPos pad) {
        SOURCE.put(player.getUUID(), new Source(player.level().dimension(), pad.immutable()));
        CareerService.sync(player);
    }

    /** The Territory Terminal remembers itself as the player's source too, so codes typed there work. */
    public static void openTerminal(ServerPlayer player, BlockPos terminal) {
        SOURCE.put(player.getUUID(), new Source(player.level().dimension(), terminal.immutable()));
    }

    public static Kind kind(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(ModBlocks.TERRITORY_TERMINAL.get())) return Kind.TERMINAL;
        if (TowerData.get(level).containing(pos) != null) return Kind.LOBBY;
        TerritoryData.Pad p = TerritoryData.get(level.getServer()).padAt(level.dimension(), pos);
        if (p == null) return Kind.PUBLIC;
        if (p.company()) return Kind.COMPANY;
        if (p.branch()) return Kind.BRANCH;
        return p.isPrivate() ? Kind.PRIVATE : Kind.PUBLIC;
    }

    public static boolean costsGoop(Kind kind) {
        return kind == Kind.PUBLIC || kind == Kind.PRIVATE;
    }

    /** True when the player may see this private pad's list (they typed its code, or they own it). */
    private static boolean unlocked(ServerPlayer player, TerritoryData.Pad pad) {
        if (pad.code() == null) return true;
        if (pad.code().isEmpty()) return false;
        if (player.getUUID().equals(pad.owner())) return true;
        return pad.code().equals(CODE.get(player.getUUID()));
    }

    /** Company pads are for employees, a branch pad for its owner. Public and private pads are open to anyone. */
    public static boolean denied(ServerPlayer player, Kind kind, @Nullable TerritoryData.Pad here) {
        boolean employee = CareerService.get(player).hired;
        return switch (kind) {
            case TERMINAL, LOBBY, COMPANY -> !employee;
            case BRANCH -> here == null || !player.getUUID().equals(here.owner());
            default -> false;
        };
    }

    // ---- destinations ----

    /** Everything a trip from this pad or terminal can reach, in the order the screen lists it. */
    public static List<Dest> destinations(ServerPlayer player, ServerLevel level, BlockPos from) {
        List<Dest> out = new ArrayList<>();
        CareerData data = CareerService.get(player);
        TerritoryData territory = TerritoryData.get(player.server);
        Kind kind = kind(level, from);
        boolean employee = data.hired;
        TerritoryData.Pad here = territory.padAt(level.dimension(), from);
        String code = CODE.get(player.getUUID());
        if (denied(player, kind, here)) return out;

        if (kind == Kind.TERMINAL) return terminalList(player);
        if (kind == Kind.PRIVATE) {
            if (here == null || !unlocked(player, here)) return out;
            if (employee && data.tower != null) out.add(lobby(data));
            for (TerritoryData.Pad p : territory.network(here.code())) if (!same(p, level, from)) out.add(of(p));
            return out;
        }
        if (kind == Kind.LOBBY && employee && data.transitReturn != null) {
            out.add(new Dest("return", Component.translatable("middlemanagement.transit.return").getString(),
                    data.transitReturnDim, data.transitReturn, "return"));
        }
        if (kind != Kind.LOBBY && kind != Kind.TERMINAL && employee && data.tower != null) out.add(lobby(data));
        for (TerritoryData.Pad p : territory.padsFor(player.getUUID(), employee)) {
            if (!same(p, level, from)) out.add(of(p));
        }
        if (code != null) {
            for (TerritoryData.Pad p : territory.network(code)) if (!same(p, level, from)) out.add(of(p));
        }
        return out;
    }

    /** The lobby's Territory Terminal: every pad you may use (company, your branch, public) plus a typed code's network. */
    public static List<Dest> terminalList(ServerPlayer player) {
        List<Dest> out = new ArrayList<>();
        TerritoryData territory = TerritoryData.get(player.server);
        CareerData data = CareerService.get(player);
        if (!data.hired) return out;
        for (TerritoryData.Pad p : territory.padsFor(player.getUUID(), true)) out.add(of(p));
        String code = CODE.get(player.getUUID());
        if (code != null) for (TerritoryData.Pad p : territory.network(code)) out.add(of(p));
        return out;
    }

    private static boolean same(TerritoryData.Pad p, ServerLevel level, BlockPos pos) {
        return p.dim().equals(level.dimension()) && p.pos().equals(pos);
    }

    private static Dest lobby(CareerData data) {
        return new Dest("lobby", Component.translatable("middlemanagement.transit.lobby").getString(), data.towerDim,
                data.tower.offset(TransitPadBlock.LOBBY_PAD), "lobby");
    }

    private static Dest of(TerritoryData.Pad p) {
        String kind = p.company() ? "company" : p.branch() ? "branch" : p.isPrivate() ? "private" : "public";
        return new Dest(id(p.dim(), p.pos()), p.label(), p.dim(), p.pos(), kind);
    }

    public static String id(ResourceKey<Level> dim, BlockPos pos) {
        return dim.location() + "|" + pos.asLong();
    }

    public static ListTag save(List<Dest> dests) {
        ListTag list = new ListTag();
        for (Dest d : dests) {
            CompoundTag c = new CompoundTag();
            c.putString("id", d.id());
            c.putString("label", d.label());
            c.putString("dim", d.dim().location().toString());
            c.putLong("pos", d.pos().asLong());
            c.putString("kind", d.kind());
            // The Territory Terminal's older screen reads this flag.
            c.putBoolean("company", !d.kind().equals("public") && !d.kind().equals("private"));
            list.add(c);
        }
        return list;
    }

    /** The pad screen's data, rebuilt on every sync. Empty when the player hasn't opened a pad. */
    public static CompoundTag view(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        Source src = SOURCE.get(player.getUUID());
        if (src == null) return tag;
        ServerLevel level = player.server.getLevel(src.dim());
        if (level == null || !level.getBlockState(src.pos()).is(ModBlocks.TRANSIT_PAD.get())) return tag;
        Kind kind = kind(level, src.pos());
        TerritoryData.Pad here = TerritoryData.get(player.server).padAt(src.dim(), src.pos());
        tag.putLong("source", src.pos().asLong());
        tag.putString("kind", kind.name().toLowerCase(Locale.ROOT));
        tag.putString("label", here != null ? here.label()
                : Component.translatable("middlemanagement.territory.pad_label", src.pos().getX(), src.pos().getZ()).getString());
        tag.putBoolean("owner", here != null && player.getUUID().equals(here.owner()));
        tag.putInt("cost", costsGoop(kind) && !com.middlemanagement.department.DepartmentService.freePads(player) ? GOOP_PER_TRIP : 0);
        tag.putInt("goop", costsGoop(kind) ? GoopCanisterBlockEntity.around(level, src.pos()) : 0);
        tag.putBoolean("pending", here != null && "".equals(here.code()));
        tag.putBoolean("locked", here != null && here.isPrivate() && !unlocked(player, here));
        tag.putBoolean("network", CODE.containsKey(player.getUUID()));
        tag.putBoolean("employee", CareerService.get(player).hired);
        tag.putBoolean("denied", denied(player, kind, here));
        tag.put("dests", save(destinations(player, level, src.pos())));
        return tag;
    }

    // ---- actions from the screen ----

    /** GO: arg is the destination id the screen showed ("lobby", "return", or dim|pos). */
    public static void go(ServerPlayer player, BlockPos from, String id) {
        ServerLevel here = player.serverLevel();
        if (com.middlemanagement.places.Places.OVERTIME.equals(here.dimension())) {
            player.displayClientMessage(Component.translatable("middlemanagement.overtime.no_signal").withStyle(ChatFormatting.RED), true);
            return;
        }
        Kind kind = kind(here, from);
        if (denied(player, kind, TerritoryData.get(player.server).padAt(here.dimension(), from))) {
            player.displayClientMessage(Component.translatable("middlemanagement.transit.denied").withStyle(ChatFormatting.RED), true);
            return;
        }
        Dest dest = null;
        for (Dest d : destinations(player, here, from)) if (d.id().equals(id) && !com.middlemanagement.places.Places.OVERTIME.equals(d.dim())) dest = d;
        if (dest == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.territory.pad_gone").withStyle(ChatFormatting.RED), true);
            CareerService.sync(player);
            return;
        }
        ServerLevel destLevel = player.server.getLevel(dest.dim());
        if (destLevel == null) return;
        if (!dest.kind().equals("lobby")) {
            destLevel.getChunk(dest.pos());
            if (!destLevel.getBlockState(dest.pos()).is(ModBlocks.TRANSIT_PAD.get())) {
                if (!dest.kind().equals("return")) TerritoryData.get(player.server).removePad(dest.dim(), dest.pos());
                player.displayClientMessage(Component.translatable("middlemanagement.territory.pad_gone").withStyle(ChatFormatting.RED), true);
                CareerService.sync(player);
                return;
            }
        }
        if (costsGoop(kind) && !player.getAbilities().instabuild && !com.middlemanagement.department.DepartmentService.freePads(player)) {
            if (!GoopCanisterBlockEntity.burn(here, from, GOOP_PER_TRIP)) {
                player.displayClientMessage(Component.translatable("middlemanagement.transit.no_goop").withStyle(ChatFormatting.RED), true);
                return;
            }
        }
        CareerData data = CareerService.get(player);
        if (kind != Kind.LOBBY && kind != Kind.TERMINAL) {
            data.transitReturn = from.immutable();
            data.transitReturnDim = here.dimension();
        }
        teleport(player, destLevel, dest.pos());
        CareerService.sync(player);
    }

    public static void teleport(ServerPlayer player, ServerLevel dest, BlockPos pad) {
        player.serverLevel().playSound(null, player.blockPosition(), com.middlemanagement.registry.ModSounds.TRANSIT_WHOOSH.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
        player.teleportTo(dest, pad.getX() + 0.5, pad.getY() + 0.25, pad.getZ() + 0.5, player.getYRot(), player.getXRot());
        dest.playSound(null, pad, com.middlemanagement.registry.ModSounds.TRANSIT_WHOOSH.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
    }

    /** Six to twelve letters or digits, upper-cased; null if it isn't a valid code. */
    @Nullable
    public static String clean(String code) {
        String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (c.length() < CODE_MIN || c.length() > CODE_MAX) return null;
        for (int i = 0; i < c.length(); i++) {
            char ch = c.charAt(i);
            if (!((ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9'))) return null;
        }
        return c;
    }

    private static boolean allowTry(ServerPlayer player) {
        long now = System.currentTimeMillis();
        long[] t = TRIES.computeIfAbsent(player.getUUID(), k -> new long[]{now, 0});
        if (now - t[0] > 60_000L) {
            t[0] = now;
            t[1] = 0;
        }
        if (t[1] >= TRIES_PER_MINUTE) {
            player.displayClientMessage(Component.translatable("middlemanagement.transit.code_wait").withStyle(ChatFormatting.RED), true);
            return false;
        }
        t[1]++;
        return true;
    }

    /** ENTER CODE: unlocks a private pad, or adds that code's network to the list anywhere else. */
    public static void enterCode(ServerPlayer player, BlockPos from, String raw) {
        if (!allowTry(player)) return;
        String code = clean(raw);
        TerritoryData territory = TerritoryData.get(player.server);
        ServerLevel level = player.serverLevel();
        TerritoryData.Pad here = territory.padAt(level.dimension(), from);
        boolean ok;
        if (here != null && here.isPrivate()) ok = code != null && code.equals(here.code());
        else ok = code != null && !territory.network(code).isEmpty();
        if (ok) {
            CODE.put(player.getUUID(), code);
            player.displayClientMessage(Component.translatable("middlemanagement.transit.code_ok", territory.network(code).size())
                    .withStyle(ChatFormatting.AQUA), true);
        } else {
            player.displayClientMessage(Component.translatable("middlemanagement.transit.code_bad").withStyle(ChatFormatting.RED), true);
        }
        CareerService.sync(player);
    }

    /** Owner of a private pad sets or changes its code. Anyone already on that code's network shares it. */
    public static void setCode(ServerPlayer player, BlockPos from, String raw) {
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Pad here = territory.padAt(player.level().dimension(), from);
        if (here == null || !here.isPrivate() || !player.getUUID().equals(here.owner())) return;
        if (!allowTry(player)) return;
        String code = clean(raw);
        if (code == null) {
            player.displayClientMessage(Component.translatable("middlemanagement.transit.code_rules", CODE_MIN, CODE_MAX)
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        territory.replacePad(here, here.withCode(code));
        CODE.put(player.getUUID(), code);
        player.displayClientMessage(Component.translatable("middlemanagement.transit.code_set", territory.network(code).size())
                .withStyle(ChatFormatting.AQUA), true);
        CareerService.sync(player);
    }

    /** Owner renames their pad (branch, public or private). */
    public static void rename(ServerPlayer player, BlockPos from, String raw) {
        TerritoryData territory = TerritoryData.get(player.server);
        TerritoryData.Pad here = territory.padAt(player.level().dimension(), from);
        if (here == null || !player.getUUID().equals(here.owner())) return;
        String label = ChatFormatting.stripFormatting(raw == null ? "" : raw).trim();
        if (label.isEmpty()) return;
        if (label.length() > LABEL_MAX) label = label.substring(0, LABEL_MAX);
        territory.replacePad(here, here.withLabel(label));
        CareerService.sync(player);
    }

    /** Parses a destination's dimension from its id (used by tests). */
    @Nullable
    public static ResourceKey<Level> dimOf(String id) {
        int bar = id.indexOf('|');
        if (bar < 0) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id.substring(0, bar));
        return rl == null ? null : ResourceKey.create(Registries.DIMENSION, rl);
    }
}
