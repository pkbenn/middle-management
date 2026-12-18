package com.middlemanagement.worldgen;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * The office tower as a world-generation structure. How often it appears and in which biomes is set by datapack
 * files in data/middlemanagement/worldgen/ (structure, structure_set, and the biome tag).
 */
public class OfficeTowerStructure extends Structure {
    public static final MapCodec<OfficeTowerStructure> CODEC = simpleCodec(OfficeTowerStructure::new);

    /** Most a footprint corner may sit above or below the center before we skip the spot. */
    private static final int MAX_SLOPE = 14;
    /** Inside this many blocks of 0,0 the slope check is skipped, so the guaranteed spawn tower (structure_set/office_tower_spawn) isn't lost to a hill. */
    private static final int SPAWN_RADIUS = 640;

    private static int height(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
    }

    public OfficeTowerStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int cx = context.chunkPos().getMiddleBlockX();
        int cz = context.chunkPos().getMiddleBlockZ();
        int y = height(context, cx, cz);
        int x0 = cx - TowerLayout.SIZE / 2;
        int z0 = cz - TowerLayout.SIZE / 2;
        // The whole footprint must sit on land: no hanging over the void (End islands) or off a cliff.
        int floor = context.heightAccessor().getMinBuildHeight() + 8;
        // Corners of the whole site (tower, dockyard, fire escape, canopy).
        int minX = x0 + TowerLayout.SITE_MIN_X, maxX = x0 + TowerLayout.SITE_MAX_X;
        int minZ = z0 + TowerLayout.SITE_MIN_Z, maxZ = z0 + TowerLayout.SITE_MAX_Z;
        int[][] corners = {{minX, minZ}, {maxX, minZ}, {minX, maxZ}, {maxX, maxZ},
                {x0 + TowerLayout.SIZE - 1, z0 + TowerLayout.SIZE - 1}};
        if (y <= floor) return Optional.empty();
        boolean nearSpawn = (long) cx * cx + (long) cz * cz <= (long) SPAWN_RADIUS * SPAWN_RADIUS;
        for (int[] c : corners) {
            int h = height(context, c[0], c[1]);
            if (h <= floor || (!nearSpawn && Math.abs(h - y) > MAX_SLOPE)) return Optional.empty();
        }
        BlockPos origin = new BlockPos(x0, y, z0);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new OfficeTowerPiece(origin, boundsFor(origin)))));
    }

    /**
     * The piece covers the site plus the land {@link TerrainBlend} eases around it, so every chunk it touches gets
     * its turn. Terrain adaptation is "none" in the structure file: the blend does that job (Minecraft's own
     * "beard" treated the bottom of the foundation as ground level and dug the whole site out).
     */
    static BoundingBox boundsFor(BlockPos origin) {
        return new BoundingBox(
                origin.getX() + TowerLayout.SITE_MIN_X - TerrainBlend.APRON, origin.getY() - TowerLayout.FOUNDATION_DEPTH,
                origin.getZ() + TowerLayout.SITE_MIN_Z - TerrainBlend.APRON,
                origin.getX() + TowerLayout.SITE_MAX_X + TerrainBlend.APRON, origin.getY() + TowerLayout.height(TowerLayout.START_FLOORS),
                origin.getZ() + TowerLayout.SITE_MAX_Z + TerrainBlend.APRON);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.OFFICE_TOWER.get();
    }
}
