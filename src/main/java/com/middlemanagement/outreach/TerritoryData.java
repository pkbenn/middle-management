package com.middlemanagement.outreach;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Company territory: villages the company has taken on as "partner communities", and every Transit Pad players have
 * placed (so the lobby's Territory Terminal can send you to them). Stored with the overworld.
 */
public class TerritoryData extends SavedData {
    private static final String NAME = "middlemanagement_territory";
    private static final SavedData.Factory<TerritoryData> FACTORY = new SavedData.Factory<>(TerritoryData::new, TerritoryData::load, null);

    public static final class Village {
        public int id;
        public String name = "";
        public ResourceKey<Level> dim = Level.OVERWORLD;
        public BlockPos bell = BlockPos.ZERO;
        public UUID by;
        public String byName = "";
        public long day;
        public String mayorName = "";
        @Nullable
        public UUID mayor;
        @Nullable
        public BlockPos pad;
        /** Round 15: a rebel broke the company's terminal here. No mayor, and goop grass can't grow near the bell. */
        public boolean liberated;
        /** Players this village's company guards shoot on sight (the rebels who liberated it). */
        public final java.util.Set<UUID> hostile = new java.util.HashSet<>();

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            t.putString("name", name);
            t.putString("dim", dim.location().toString());
            t.putLong("bell", bell.asLong());
            if (by != null) t.putUUID("by", by);
            t.putString("byName", byName);
            t.putLong("day", day);
            t.putString("mayorName", mayorName);
            if (mayor != null) t.putUUID("mayor", mayor);
            if (pad != null) t.putLong("pad", pad.asLong());
            t.putBoolean("liberated", liberated);
            net.minecraft.nbt.ListTag h = new net.minecraft.nbt.ListTag();
            for (UUID id : hostile) h.add(net.minecraft.nbt.NbtUtils.createUUID(id));
            t.put("hostile", h);
            return t;
        }

        static Village load(CompoundTag t) {
            Village v = new Village();
            v.id = t.getInt("id");
            v.name = t.getString("name");
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            if (dim != null) v.dim = ResourceKey.create(Registries.DIMENSION, dim);
            v.bell = BlockPos.of(t.getLong("bell"));
            v.by = t.hasUUID("by") ? t.getUUID("by") : null;
            v.byName = t.getString("byName");
            v.day = t.getLong("day");
            v.mayorName = t.getString("mayorName");
            v.mayor = t.hasUUID("mayor") ? t.getUUID("mayor") : null;
            v.pad = t.contains("pad") ? BlockPos.of(t.getLong("pad")) : null;
            v.liberated = t.getBoolean("liberated");
            for (net.minecraft.nbt.Tag h : t.getList("hostile", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
                v.hostile.add(net.minecraft.nbt.NbtUtils.loadUUID(h));
            }
            return v;
        }
    }

    /**
     * A Transit Pad out in the world.
     * <ul>
     *   <li>owner null, free: company pad (village kiosks). Every employee sees it, trips from it are free.</li>
     *   <li>owner set, free: a branch office pad. Only its owner sees it; trips from it are free.</li>
     *   <li>not free, no code: a public pad anyone can see and use. Each trip from it burns 1 Goop from a canister.</li>
     *   <li>not free, code set: a private pad (Privacy Module). Only listed to someone who types its code.</li>
     * </ul>
     * code "" means a Privacy Module is fitted but no code has been set yet: nobody can use it.
     */
    public record Pad(@Nullable UUID owner, String label, ResourceKey<Level> dim, BlockPos pos, boolean free, @Nullable String code) {
        public boolean company() {
            return owner == null && free;
        }

        public boolean branch() {
            return owner != null && free;
        }

        public boolean isPrivate() {
            return code != null;
        }

        public boolean isPublic() {
            return !free && code == null;
        }

        public Pad withLabel(String l) {
            return new Pad(owner, l, dim, pos, free, code);
        }

        public Pad withCode(@Nullable String c) {
            return new Pad(owner, label, dim, pos, free, c);
        }
    }

    /**
     * A village an employee has put on file by placing a Company Access Terminal in it. Only the owner's outreach
     * work counts inside it (within {@link #CLAIM_RADIUS} blocks of the terminal), and nobody else can claim it.
     */
    public static final class Claim {
        public int id;
        public UUID owner;
        public String ownerName = "";
        public String name = "";
        public ResourceKey<Level> dim = Level.OVERWORLD;
        public BlockPos pos = BlockPos.ZERO;
        public long day;
        /** Game time of the last preparedness drill (raid) started from this terminal. */
        public long drill = Long.MIN_VALUE;

        public boolean covers(ResourceKey<Level> d, BlockPos p) {
            return dim.equals(d) && Math.abs(pos.getX() - p.getX()) <= CLAIM_RADIUS && Math.abs(pos.getZ() - p.getZ()) <= CLAIM_RADIUS;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("id", id);
            if (owner != null) t.putUUID("owner", owner);
            t.putString("ownerName", ownerName);
            t.putString("name", name);
            t.putString("dim", dim.location().toString());
            t.putLong("pos", pos.asLong());
            t.putLong("day", day);
            t.putLong("drill", drill);
            return t;
        }

        @Nullable
        static Claim load(CompoundTag t) {
            ResourceLocation d = ResourceLocation.tryParse(t.getString("dim"));
            if (d == null || !t.hasUUID("owner")) return null;
            Claim c = new Claim();
            c.id = t.getInt("id");
            c.owner = t.getUUID("owner");
            c.ownerName = t.getString("ownerName");
            c.name = t.getString("name");
            c.dim = ResourceKey.create(Registries.DIMENSION, d);
            c.pos = BlockPos.of(t.getLong("pos"));
            c.day = t.getLong("day");
            c.drill = t.contains("drill") ? t.getLong("drill") : Long.MIN_VALUE;
            return c;
        }
    }

    /**
     * A spot where a camera or company bookshelf counted toward an outreach task. A spot only ever counts once.
     * done = the task was handed in, so whatever stands there is company property.
     */
    public record Spot(UUID owner, String task, String block, boolean done) {
        Spot finished() {
            return new Spot(owner, task, block, true);
        }
    }

    /** How far a Company Access Terminal's claim reaches (x and z), in blocks. */
    public static final int CLAIM_RADIUS = 50;

    public final List<Village> villages = new ArrayList<>();
    public final List<Pad> pads = new ArrayList<>();
    public final List<Claim> claims = new ArrayList<>();
    /** Key: dimension|position. */
    public final java.util.Map<String, Spot> spots = new java.util.HashMap<>();
    private int nextId = 1;
    private int nextClaim = 1;

    public static String spotKey(ResourceKey<Level> dim, BlockPos pos) {
        return dim.location() + "|" + pos.asLong();
    }

    public Claim addClaim(Claim c) {
        c.id = nextClaim++;
        claims.add(c);
        setDirty();
        return c;
    }

    public void removeClaim(Claim c) {
        if (claims.remove(c)) setDirty();
    }

    @Nullable
    public Claim claimByTerminal(ResourceKey<Level> dim, BlockPos pos) {
        for (Claim c : claims) if (c.dim.equals(dim) && c.pos.equals(pos)) return c;
        return null;
    }

    /** The claim covering a spot; where two overlap, the one whose terminal is closest. */
    @Nullable
    public Claim claimAt(ResourceKey<Level> dim, BlockPos pos) {
        Claim best = null;
        double bestDist = Double.MAX_VALUE;
        for (Claim c : claims) {
            if (!c.covers(dim, pos)) continue;
            double d = c.pos.distSqr(pos);
            if (d < bestDist) {
                bestDist = d;
                best = c;
            }
        }
        return best;
    }

    public List<Claim> claimsOf(UUID owner) {
        List<Claim> list = new ArrayList<>();
        for (Claim c : claims) if (c.owner.equals(owner)) list.add(c);
        return list;
    }

    @Nullable
    public Claim claim(int id) {
        for (Claim c : claims) if (c.id == id) return c;
        return null;
    }

    public static TerritoryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public Village addVillage(Village v) {
        v.id = nextId++;
        villages.add(v);
        setDirty();
        return v;
    }

    /** The company village whose bell is within 48 blocks (x and z) of a spot, or null. */
    @Nullable
    public Village villageAt(ResourceKey<Level> dim, BlockPos pos) {
        for (Village v : villages) {
            if (v.dim.equals(dim) && Math.abs(v.bell.getX() - pos.getX()) <= Villages.RADIUS
                    && Math.abs(v.bell.getZ() - pos.getZ()) <= Villages.RADIUS) {
                return v;
            }
        }
        return null;
    }

    @Nullable
    public Village village(int id) {
        for (Village v : villages) if (v.id == id) return v;
        return null;
    }

    @Nullable
    public Village byMayor(UUID mayor) {
        for (Village v : villages) if (mayor.equals(v.mayor)) return v;
        return null;
    }

    /** A public pad (owner set, not free) or company pad (owner null, free). */
    public void addPad(@Nullable UUID owner, String label, ResourceKey<Level> dim, BlockPos pos) {
        addPad(new Pad(owner, label, dim, pos.immutable(), owner == null, null));
    }

    public void addPad(Pad pad) {
        removePad(pad.dim(), pad.pos());
        pads.add(pad);
        setDirty();
    }

    public void removePad(ResourceKey<Level> dim, BlockPos pos) {
        if (pads.removeIf(p -> p.dim.equals(dim) && p.pos.equals(pos))) setDirty();
    }

    @Nullable
    public Pad padAt(ResourceKey<Level> dim, BlockPos pos) {
        for (Pad p : pads) if (p.dim.equals(dim) && p.pos.equals(pos)) return p;
        return null;
    }

    public void replacePad(Pad old, Pad updated) {
        int i = pads.indexOf(old);
        if (i >= 0) {
            pads.set(i, updated);
            setDirty();
        }
    }

    /** Pads listed without a code: company pads for employees, public pads for everyone, a player's own branch pads. */
    public List<Pad> padsFor(UUID player, boolean employee) {
        List<Pad> list = new ArrayList<>();
        for (Pad p : pads) {
            if (p.company() && employee) list.add(p);
            else if (p.branch() && p.owner.equals(player)) list.add(p);
            else if (p.isPublic()) list.add(p);
        }
        return list;
    }

    /** Private pads on one code's network. */
    public List<Pad> network(String code) {
        List<Pad> list = new ArrayList<>();
        if (code == null || code.isEmpty()) return list;
        for (Pad p : pads) if (code.equals(p.code)) list.add(p);
        return list;
    }

    private static TerritoryData load(CompoundTag tag, HolderLookup.Provider registries) {
        TerritoryData data = new TerritoryData();
        for (Tag t : tag.getList("villages", Tag.TAG_COMPOUND)) data.villages.add(Village.load((CompoundTag) t));
        for (Tag t : tag.getList("pads", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
            if (dim == null) continue;
            UUID owner = c.hasUUID("owner") ? c.getUUID("owner") : null;
            // Saves from before Goop pads: company pads had no owner and were free; owned pads were all public.
            boolean free = c.contains("free") ? c.getBoolean("free") : owner == null;
            data.pads.add(new Pad(owner, c.getString("label"), ResourceKey.create(Registries.DIMENSION, dim),
                    BlockPos.of(c.getLong("pos")), free, c.contains("code") ? c.getString("code") : null));
        }
        data.nextId = Math.max(1, tag.getInt("nextId"));
        for (Village v : data.villages) data.nextId = Math.max(data.nextId, v.id + 1);
        for (Tag t : tag.getList("claims", Tag.TAG_COMPOUND)) {
            Claim c = Claim.load((CompoundTag) t);
            if (c != null) data.claims.add(c);
        }
        data.nextClaim = Math.max(1, tag.getInt("nextClaim"));
        for (Claim c : data.claims) data.nextClaim = Math.max(data.nextClaim, c.id + 1);
        for (Tag t : tag.getList("spots", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (!c.hasUUID("owner")) continue;
            data.spots.put(c.getString("key"), new Spot(c.getUUID("owner"), c.getString("task"), c.getString("block"), c.getBoolean("done")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag vs = new ListTag();
        for (Village v : villages) vs.add(v.save());
        tag.put("villages", vs);
        ListTag ps = new ListTag();
        for (Pad p : pads) {
            CompoundTag c = new CompoundTag();
            if (p.owner != null) c.putUUID("owner", p.owner);
            c.putString("label", p.label);
            c.putString("dim", p.dim.location().toString());
            c.putLong("pos", p.pos.asLong());
            c.putBoolean("free", p.free);
            if (p.code != null) c.putString("code", p.code);
            ps.add(c);
        }
        tag.put("pads", ps);
        tag.putInt("nextId", nextId);
        ListTag cs = new ListTag();
        for (Claim c : claims) cs.add(c.save());
        tag.put("claims", cs);
        tag.putInt("nextClaim", nextClaim);
        ListTag ss = new ListTag();
        spots.forEach((key, spot) -> {
            CompoundTag c = new CompoundTag();
            c.putString("key", key);
            c.putUUID("owner", spot.owner());
            c.putString("task", spot.task());
            c.putString("block", spot.block());
            c.putBoolean("done", spot.done());
            ss.add(c);
        });
        tag.put("spots", ss);

        return tag;
    }
}
