package com.middlemanagement.places;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/** One biome per Overtime zone, in {@link Overtime.Zone} order, so each zone has its own fog, sky and sounds. */
public class ZoneBiomeSource extends BiomeSource {
    public static final MapCodec<ZoneBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.listOf().fieldOf("biomes").forGetter(s -> s.biomes)
    ).apply(i, ZoneBiomeSource::new));

    private final List<Holder<Biome>> biomes;

    public ZoneBiomeSource(List<Holder<Biome>> biomes) {
        this.biomes = biomes;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return biomes.stream();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        int i = Overtime.zone(x << 2, z << 2).ordinal();
        return biomes.get(Math.min(i, biomes.size() - 1));
    }
}
