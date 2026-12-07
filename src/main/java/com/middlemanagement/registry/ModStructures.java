package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.worldgen.OfficeTowerPiece;
import com.middlemanagement.worldgen.OfficeTowerStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, MiddleManagement.MODID);
    public static final DeferredRegister<StructurePieceType> PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, MiddleManagement.MODID);

    public static final Supplier<StructureType<OfficeTowerStructure>> OFFICE_TOWER =
            STRUCTURE_TYPES.register("office_tower", () -> () -> OfficeTowerStructure.CODEC);

    public static final Supplier<StructurePieceType> OFFICE_TOWER_PIECE =
            PIECE_TYPES.register("office_tower", () -> (StructurePieceType) OfficeTowerPiece::new);

    private ModStructures() {}

    public static void register(IEventBus modEventBus) {
        STRUCTURE_TYPES.register(modEventBus);
        PIECE_TYPES.register(modEventBus);
    }
}
