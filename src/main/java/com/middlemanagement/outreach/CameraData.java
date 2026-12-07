package com.middlemanagement.outreach;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Every Company Camera in the world and who it reports to. Stored with the overworld. */
public class CameraData extends SavedData {
    private static final String NAME = "middlemanagement_cameras";
    private static final SavedData.Factory<CameraData> FACTORY = new SavedData.Factory<>(CameraData::new, CameraData::load, null);

    public record Cam(UUID owner, String ownerName, ResourceKey<Level> dim, BlockPos pos, Direction facing, int number, boolean village) {
        public String label() {
            return String.format("CAM-%02d", number);
        }
    }

    public final List<Cam> cams = new ArrayList<>();

    public static CameraData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public Cam add(UUID owner, String ownerName, ResourceKey<Level> dim, BlockPos pos, Direction facing, boolean village) {
        remove(dim, pos);
        int number = 1;
        while (find(owner, number) != null) number++;
        Cam cam = new Cam(owner, ownerName, dim, pos.immutable(), facing, number, village);
        cams.add(cam);
        setDirty();
        return cam;
    }

    @Nullable
    public Cam remove(ResourceKey<Level> dim, BlockPos pos) {
        for (int i = 0; i < cams.size(); i++) {
            Cam c = cams.get(i);
            if (c.dim.equals(dim) && c.pos.equals(pos)) {
                cams.remove(i);
                setDirty();
                return c;
            }
        }
        return null;
    }

    @Nullable
    public Cam find(UUID owner, int number) {
        for (Cam c : cams) if (c.owner.equals(owner) && c.number == number) return c;
        return null;
    }

    @Nullable
    public Cam at(ResourceKey<Level> dim, BlockPos pos) {
        for (Cam c : cams) if (c.dim.equals(dim) && c.pos.equals(pos)) return c;
        return null;
    }

    public List<Cam> owned(UUID owner) {
        List<Cam> list = new ArrayList<>();
        for (Cam c : cams) if (c.owner.equals(owner)) list.add(c);
        list.sort(java.util.Comparator.comparingInt(Cam::number));
        return list;
    }

    /** Cameras of any owner within {@code radius} blocks (x and z) of a spot. */
    public int countNear(ResourceKey<Level> dim, BlockPos centre, int radius) {
        int n = 0;
        for (Cam c : cams) {
            if (c.dim.equals(dim) && Math.abs(c.pos.getX() - centre.getX()) <= radius && Math.abs(c.pos.getZ() - centre.getZ()) <= radius) n++;
        }
        return n;
    }

    private static CameraData load(CompoundTag tag, HolderLookup.Provider registries) {
        CameraData data = new CameraData();
        for (Tag t : tag.getList("cams", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (!c.hasUUID("owner")) continue;
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
            if (dim == null) continue;
            data.cams.add(new Cam(c.getUUID("owner"), c.getString("ownerName"), ResourceKey.create(Registries.DIMENSION, dim),
                    BlockPos.of(c.getLong("pos")), Direction.from2DDataValue(c.getInt("facing")), c.getInt("number"), c.getBoolean("village")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Cam c : cams) {
            CompoundTag t = new CompoundTag();
            t.putUUID("owner", c.owner);
            t.putString("ownerName", c.ownerName);
            t.putString("dim", c.dim.location().toString());
            t.putLong("pos", c.pos.asLong());
            t.putInt("facing", c.facing.get2DDataValue());
            t.putInt("number", c.number);
            t.putBoolean("village", c.village);
            list.add(t);
        }
        tag.put("cams", list);
        return tag;
    }
}
