package com.middlemanagement.places;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/** Builds the Unpaid Overtime column by column from {@link Overtime#column}, then leaves things behind in some rooms. */
public class OvertimeChunkGenerator extends ChunkGenerator {
    public static final MapCodec<OvertimeChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
    ).apply(i, OvertimeChunkGenerator::new));

    public OvertimeChunkGenerator(BiomeSource biomes) {
        super(biomes);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        BlockState[] col = new BlockState[Overtime.HEIGHT];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        int minY = chunk.getMinBuildHeight(), maxY = Math.min(chunk.getMaxBuildHeight(), Overtime.HEIGHT);
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                Overtime.column(x0 + dx, z0 + dz, col);
                for (int y = Math.max(0, minY); y < maxY; y++) {
                    if (!col[y].isAir()) chunk.setBlockState(pos.set(x0 + dx, y, z0 + dz), col[y], false);
                }
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    /** After the rooms: a barrel of lost property in some of them, and one in every house. */
    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int gx = Math.floorDiv(x0, Overtime.CELL); gx * Overtime.CELL < x0 + 16; gx++) {
            for (int gz = Math.floorDiv(z0, Overtime.CELL); gz * Overtime.CELL < z0 + 16; gz++) {
                BlockPos at = Overtime.roomBarrel(gx, gz);
                Overtime.Zone zone = Overtime.zone(at.getX(), at.getZ());
                if (zone == Overtime.Zone.HOUSING || !Overtime.lootCell(gx, gz)) continue;
                barrel(level, at, zone == Overtime.Zone.RECORDS ? Places.RECORDS_LOOT : Places.LOST_PROPERTY);
            }
        }
        labFittings(level, chunk);
        for (int cx = Math.floorDiv(x0, 24); cx * 24 < x0 + 16; cx++) {
            for (int cz = Math.floorDiv(z0, 24); cz * 24 < z0 + 16; cz++) {
                BlockPos at = Overtime.houseBarrel(cx, cz);
                if (at.getX() >> 4 != chunk.getPos().x || at.getZ() >> 4 != chunk.getPos().z) continue;
                if (Overtime.zone(at.getX(), at.getZ()) == Overtime.Zone.HOUSING) barrel(level, at, Places.HOUSING_LOOT);
            }
        }
    }

    /** The lab's chest and its signs, each placed by whichever chunk it falls in. */
    private static void labFittings(WorldGenLevel level, ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        for (int bx = Math.floorDiv(x0, Overtime.LAB); bx * Overtime.LAB < x0 + 16; bx++) {
            for (int bz = Math.floorDiv(z0, Overtime.LAB); bz * Overtime.LAB < z0 + 16; bz++) {
                if (!Overtime.lab(bx, bz)) continue;
                BlockPos corner = new BlockPos(bx * Overtime.LAB, Overtime.FLOOR + 1, bz * Overtime.LAB);
                BlockPos chest = Overtime.labChest(corner);
                if (mine(chunk, chest)) {
                    level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.WEST), 2);
                    RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), chest, AfterHours.LAB_LOOT);
                }
                sign(level, chunk, corner.offset(10, 1, 1), Direction.SOUTH, "INTERSTITIAL", "OBSERVATION", "STATION", "- staff only -");
                sign(level, chunk, corner.offset(12, 1, 7), Direction.NORTH, "SPECIMEN 0", "do not feed", "do not taste", "do not trade");
                sign(level, chunk, corner.offset(16, 1, 9), Direction.EAST, "CONTAINMENT", "BREACH", "east corridor", "see log, p.6");
                sign(level, chunk, corner.offset(10, 1, 7), Direction.NORTH, "WINDOW 7", "subject world:", "PLENTY", "observe only");
            }
        }
    }

    private static boolean mine(ChunkAccess chunk, BlockPos p) {
        return p.getX() >> 4 == chunk.getPos().x && p.getZ() >> 4 == chunk.getPos().z;
    }

    private static void sign(WorldGenLevel level, ChunkAccess chunk, BlockPos at, Direction facing, String... lines) {
        if (!mine(chunk, at) || !level.getBlockState(at).isAir()) return;
        level.setBlock(at, Blocks.BIRCH_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, facing), 2);
        HomeLandmarks.writeSign(level, at, lines);
    }

    private static void barrel(WorldGenLevel level, BlockPos at, ResourceKey<LootTable> loot) {
        if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).isSolid()) return;
        level.setBlock(at, Blocks.BARREL.defaultBlockState(), 2);
        RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), at, loot);
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes, StructureManager structures,
            ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
        var center = level.getCenter();
        Holder<Biome> biome = level.getBiome(center.getWorldPosition().atY(Overtime.FLOOR + 1));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(level.getSeed(), center.getMinBlockX(), center.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(level, biome, center, random);
    }

    @Override
    public int getGenDepth() {
        return Overtime.HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return Overtime.FLOOR;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        BlockState[] col = new BlockState[Overtime.HEIGHT];
        Overtime.column(x, z, col);
        for (int y = Overtime.HEIGHT - 1; y >= 0; y--) {
            if (type.isOpaque().test(col[y])) return y + 1;
        }
        return 0;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        BlockState[] col = new BlockState[Overtime.HEIGHT];
        Overtime.column(x, z, col);
        return new NoiseColumn(0, col);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Overtime zone: " + Overtime.zone(pos.getX(), pos.getZ()));
    }
}
