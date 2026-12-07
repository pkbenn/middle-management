package com.middlemanagement.office;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Each tower's staff roster (round 18): the named coworkers who keep office hours at the lower-floor desks, what they
 * remember about each player, and which of them have stopped coming in. Kept per dimension, keyed by tower origin.
 */
public final class CoworkerData extends SavedData {
    private static final String NAME = "middlemanagement_coworkers";

    public static final int ACTIVE = 0;
    public static final int GONE = 1;
    public static final int RETURNED = 2;

    /** What one coworker remembers about one player. */
    public static final class Memory {
        public int met;
        public long lastDay = -1;
        public int lastLevel;
        public int hits;
        public int packages;
        public int gifts;
        public long greetedDay = -1;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("met", met);
            t.putLong("lastDay", lastDay);
            t.putInt("lastLevel", lastLevel);
            t.putInt("hits", hits);
            t.putInt("packages", packages);
            t.putInt("gifts", gifts);
            t.putLong("greeted", greetedDay);
            return t;
        }

        static Memory load(CompoundTag t) {
            Memory m = new Memory();
            m.met = t.getInt("met");
            m.lastDay = t.getLong("lastDay");
            m.lastLevel = t.getInt("lastLevel");
            m.hits = t.getInt("hits");
            m.packages = t.getInt("packages");
            m.gifts = t.getInt("gifts");
            m.greetedDay = t.getLong("greeted");
            return m;
        }
    }

    public static final class Coworker {
        public final int slot;
        public UUID id = UUID.randomUUID();
        public String first = "";
        public String last = "";
        /** Index into the job titles (middlemanagement.coworker.title.N). */
        public int title;
        /** Which of the coworker skins (textures/entity/coworker_N.png). */
        public int skin;
        /** Their desk computer, absolute. Null until they've been given one. */
        @Nullable
        public BlockPos desk;
        public int status = ACTIVE;
        public long goneDay = -1;
        public final Map<UUID, Memory> memory = new HashMap<>();

        public Coworker(int slot) {
            this.slot = slot;
        }

        public String fullName() {
            return first + " " + last;
        }

        public boolean in() {
            return status != GONE;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("slot", slot);
            t.putUUID("id", id);
            t.putString("first", first);
            t.putString("last", last);
            t.putInt("title", title);
            t.putInt("skin", skin);
            if (desk != null) t.put("desk", NbtUtils.writeBlockPos(desk));
            t.putInt("status", status);
            t.putLong("goneDay", goneDay);
            CompoundTag mem = new CompoundTag();
            memory.forEach((k, v) -> mem.put(k.toString(), v.save()));
            t.put("memory", mem);
            return t;
        }

        static Coworker load(CompoundTag t) {
            Coworker c = new Coworker(t.getInt("slot"));
            if (t.hasUUID("id")) c.id = t.getUUID("id");
            c.first = t.getString("first");
            c.last = t.getString("last");
            c.title = t.getInt("title");
            c.skin = t.getInt("skin");
            c.desk = NbtUtils.readBlockPos(t, "desk").orElse(null);
            c.status = t.getInt("status");
            c.goneDay = t.getLong("goneDay");
            CompoundTag mem = t.getCompound("memory");
            for (String k : mem.getAllKeys()) {
                try {
                    c.memory.put(UUID.fromString(k), Memory.load(mem.getCompound(k)));
                } catch (IllegalArgumentException ignored) {
                    // a mangled key: forget that one player
                }
            }
            return c;
        }
    }

    public static final class Roster {
        public final BlockPos origin;
        public final List<Coworker> staff = new ArrayList<>();
        /** The Minecraft day of the last disappearance here, and how many went that day. */
        public long vanishDay = -1;
        public int vanishedThatDay;
        /** Whether the stalemate's homecoming has happened here. */
        public boolean returnsDone;
        /** Whether the Staff Directory has been put up in this tower's lobby (once; a player can take it down). */
        public boolean boardPlaced;

        Roster(BlockPos origin) {
            this.origin = origin.immutable();
        }

        public int count(int status) {
            int n = 0;
            for (Coworker c : staff) if (c.status == status) n++;
            return n;
        }

        /** Everyone who has ever stopped coming in, whether or not they came back. */
        public int everGone() {
            return count(GONE) + count(RETURNED);
        }

        @Nullable
        public Coworker byId(UUID id) {
            for (Coworker c : staff) if (c.id.equals(id)) return c;
            return null;
        }
    }

    private final Map<BlockPos, Roster> rosters = new HashMap<>();

    public static CoworkerData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CoworkerData::new, CoworkerData::load, null), NAME);
    }

    @Nullable
    public Roster at(BlockPos origin) {
        return rosters.get(origin);
    }

    Roster create(BlockPos origin) {
        Roster r = new Roster(origin);
        rosters.put(r.origin, r);
        setDirty();
        return r;
    }

    public void remove(BlockPos origin) {
        if (rosters.remove(origin) != null) setDirty();
    }

    public Iterable<Roster> rosters() {
        return rosters.values();
    }

    @Nullable
    public Coworker find(UUID id) {
        for (Roster r : rosters.values()) {
            Coworker c = r.byId(id);
            if (c != null) return c;
        }
        return null;
    }

    @Nullable
    public Roster rosterOf(UUID id) {
        for (Roster r : rosters.values()) if (r.byId(id) != null) return r;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Roster r : rosters.values()) {
            CompoundTag t = new CompoundTag();
            t.put("origin", NbtUtils.writeBlockPos(r.origin));
            t.putLong("vanishDay", r.vanishDay);
            t.putInt("vanished", r.vanishedThatDay);
            t.putBoolean("returnsDone", r.returnsDone);
            t.putBoolean("board", r.boardPlaced);
            ListTag staff = new ListTag();
            for (Coworker c : r.staff) staff.add(c.save());
            t.put("staff", staff);
            list.add(t);
        }
        tag.put("rosters", list);
        return tag;
    }

    private static CoworkerData load(CompoundTag tag, HolderLookup.Provider registries) {
        CoworkerData data = new CoworkerData();
        ListTag list = tag.getList("rosters", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            BlockPos origin = NbtUtils.readBlockPos(t, "origin").orElse(null);
            if (origin == null) continue;
            Roster r = new Roster(origin);
            r.vanishDay = t.getLong("vanishDay");
            r.vanishedThatDay = t.getInt("vanished");
            r.returnsDone = t.getBoolean("returnsDone");
            r.boardPlaced = t.getBoolean("board");
            ListTag staff = t.getList("staff", Tag.TAG_COMPOUND);
            for (int j = 0; j < staff.size(); j++) r.staff.add(Coworker.load(staff.getCompound(j)));
            data.rosters.put(r.origin, r);
        }
        return data;
    }
}
