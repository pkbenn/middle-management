package com.middlemanagement.places;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

/**
 * Adds other mods' treasure to the Pale's best chests, but only what the pack actually has: an entry whose item isn't
 * installed is skipped, so the list can name the whole of a big pack without depending on any of it. The list lives
 * in data/middlemanagement/loot_modifiers, so a server can change it.
 */
public class PackLootModifier extends LootModifier {
    public record Entry(ResourceLocation item, int min, int max, float chance) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Entry::item),
                Codec.INT.optionalFieldOf("min", 1).forGetter(Entry::min),
                Codec.INT.optionalFieldOf("max", 1).forGetter(Entry::max),
                Codec.FLOAT.optionalFieldOf("chance", 1.0F).forGetter(Entry::chance)).apply(i, Entry::new));
    }

    public static final MapCodec<PackLootModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).and(i.group(
            Codec.INT.optionalFieldOf("picks", 2).forGetter(m -> m.picks),
            Entry.CODEC.listOf().fieldOf("entries").forGetter(m -> m.entries))).apply(i, PackLootModifier::new));

    private final int picks;
    private final List<Entry> entries;

    public PackLootModifier(LootItemCondition[] conditions, int picks, List<Entry> entries) {
        super(conditions);
        this.picks = picks;
        this.entries = entries;
    }

    /** The entries whose items are installed. */
    public static List<Entry> available(List<Entry> entries) {
        return entries.stream().filter(e -> BuiltInRegistries.ITEM.containsKey(e.item())).toList();
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        List<Entry> here = available(entries);
        if (here.isEmpty()) return loot;
        var r = context.getRandom();
        for (int n = 0; n < picks; n++) {
            Entry e = here.get(r.nextInt(here.size()));
            if (r.nextFloat() > e.chance()) continue;
            int count = e.min() + (e.max() > e.min() ? r.nextInt(e.max() - e.min() + 1) : 0);
            loot.add(new ItemStack(BuiltInRegistries.ITEM.get(e.item()), count));
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
