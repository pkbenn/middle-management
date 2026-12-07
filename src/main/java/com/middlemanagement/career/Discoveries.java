package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Round 16: which of the company's items each employee has ever had in hand, so the handbook can open an entry the
 * first time you get the thing it's about (the way some guidebooks unlock entries as you play). Kept in career data
 * (extras "seen", item paths in this mod's namespace) so it saves and reaches the client with everything else.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Discoveries {
    public static final String KEY = "seen";
    private static final int SCAN_TICKS = 40;

    private Discoveries() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % SCAN_TICKS == 7) scan(player);
    }

    /** Adds anything of ours in the player's inventory to what they've seen. Returns true if anything was new. */
    public static boolean scan(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        Set<String> seen = seen(data);
        Set<String> found = new HashSet<>();
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (MiddleManagement.MODID.equals(id.getNamespace()) && !seen.contains(id.getPath())) found.add(id.getPath());
        }
        if (found.isEmpty()) return false;
        ListTag list = data.extras.getList(KEY, Tag.TAG_STRING);
        for (String path : found) list.add(StringTag.valueOf(path));
        data.extras.put(KEY, list);
        CareerService.sync(player);
        return true;
    }

    public static Set<String> seen(CareerData data) {
        Set<String> out = new HashSet<>();
        for (Tag t : data.extras.getList(KEY, Tag.TAG_STRING)) out.add(t.getAsString());
        return out;
    }

    /** Whether this employee has ever held the item ({@code path} in this mod's namespace, or a full id). */
    public static boolean seen(CareerData data, String id) {
        String path = id.startsWith(MiddleManagement.MODID + ":") ? id.substring(MiddleManagement.MODID.length() + 1) : id;
        for (Tag t : data.extras.getList(KEY, Tag.TAG_STRING)) if (t.getAsString().equals(path)) return true;
        return false;
    }
}
