package com.middlemanagement.worldgen;

import com.middlemanagement.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Places the starting 5 floors of a tower. Minecraft generates the world one chunk at a time, so postProcess is
 * called once per chunk the tower touches and only places the blocks inside that chunk.
 */
public class OfficeTowerPiece extends StructurePiece {
    private final BlockPos origin;

    public OfficeTowerPiece(BlockPos origin, BoundingBox box) {
        super(ModStructures.OFFICE_TOWER_PIECE.get(), 0, box);
        this.origin = origin;
    }

    public OfficeTowerPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.OFFICE_TOWER_PIECE.get(), tag);
        this.origin = NbtUtils.readBlockPos(tag, "origin").orElse(BlockPos.ZERO);
    }

    public BlockPos origin() {
        return origin;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.put("origin", NbtUtils.writeBlockPos(origin));
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        // Level the site and ease the land around it first, so the tower's own blocks land on top.
        TerrainBlend.apply(level, origin, chunkBox, true);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = TowerLayout.SITE_MIN_X; x <= TowerLayout.SITE_MAX_X; x++) {
            for (int z = TowerLayout.SITE_MIN_Z; z <= TowerLayout.SITE_MAX_Z; z++) {
                int wx = origin.getX() + x;
                int wz = origin.getZ() + z;
                if (wx < chunkBox.minX() || wx > chunkBox.maxX() || wz < chunkBox.minZ() || wz > chunkBox.maxZ()) continue;
                if (!TowerLayout.hasFoundation(x, z)) continue;
                // Foundation: stone bricks down to solid ground so the tower never floats.
                for (int d = 1; d <= TowerLayout.FOUNDATION_DEPTH; d++) {
                    pos.set(wx, origin.getY() - d, wz);
                    BlockState current = level.getBlockState(pos);
                    if (!current.canBeReplaced() && current.isSolid()) break;
                    level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                for (int floor = 1; floor <= TowerLayout.START_FLOORS; floor++) {
                    int base = origin.getY() + TowerLayout.floorBaseY(floor);
                    for (int dy = 0; dy < TowerLayout.FLOOR_HEIGHT; dy++) {
                        BlockState state = TowerLayout.siteBlock(floor, x, dy, z);
                        if (state == null) continue;
                        pos.set(wx, base + dy, wz);
                        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                    }
                }
                int roofBase = origin.getY() + TowerLayout.floorBaseY(TowerLayout.START_FLOORS + 1);
                for (int dy = 0; dy < 3; dy++) {
                    BlockState state = TowerLayout.siteRoofBlock(x, dy, z);
                    if (state == null) continue;
                    pos.set(wx, roofBase + dy, wz);
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Former employees' notes on the lecterns this chunk placed.
        for (int floor = 1; floor <= TowerLayout.START_FLOORS; floor++) {
            EmployeeNotes.fill(level, origin, floor, chunkBox);
        }
    }
}
