package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.terminal.DeskComputerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MiddleManagement.MODID);

    @SuppressWarnings("DataFlowIssue") // Mojang's builder takes null for the (unused) datafixer type.
    public static final Supplier<BlockEntityType<DeskComputerBlockEntity>> DESK_COMPUTER = BLOCK_ENTITIES.register("desk_computer",
            () -> BlockEntityType.Builder.of(DeskComputerBlockEntity::new, ModBlocks.DESK_COMPUTER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.middlemanagement.machine.ReclamationBlockEntity>> RECLAMATION = BLOCK_ENTITIES.register("reclamation_unit",
            () -> BlockEntityType.Builder.of(com.middlemanagement.machine.ReclamationBlockEntity::new, ModBlocks.RECLAMATION_UNIT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.middlemanagement.machine.SynthesizerBlockEntity>> SYNTHESIZER = BLOCK_ENTITIES.register("synthesizer",
            () -> BlockEntityType.Builder.of(com.middlemanagement.machine.SynthesizerBlockEntity::new, ModBlocks.SYNTHESIZER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.middlemanagement.tracking.SignalJammerBlockEntity>> SIGNAL_JAMMER = BLOCK_ENTITIES.register("signal_jammer",
            () -> BlockEntityType.Builder.of(com.middlemanagement.tracking.SignalJammerBlockEntity::new, ModBlocks.SIGNAL_JAMMER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.middlemanagement.machine.GoopEnricherBlockEntity>> GOOP_ENRICHER = BLOCK_ENTITIES.register("goop_enricher",
            () -> BlockEntityType.Builder.of(com.middlemanagement.machine.GoopEnricherBlockEntity::new, ModBlocks.GOOP_ENRICHER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.middlemanagement.company.GuardPostBlockEntity>> GUARD_POST = BLOCK_ENTITIES.register("guard_post",
            () -> BlockEntityType.Builder.of(com.middlemanagement.company.GuardPostBlockEntity::new, ModBlocks.GUARD_POST.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.middlemanagement.gear.ArmorStationBlockEntity>> ARMOR_STATION = BLOCK_ENTITIES.register("armor_station",
            () -> BlockEntityType.Builder.of(com.middlemanagement.gear.ArmorStationBlockEntity::new, ModBlocks.ARMOR_STATION.get()).build(null));
    public static final Supplier<BlockEntityType<com.middlemanagement.machine.GoopPortalBlockEntity>> GOOP_PORTAL = BLOCK_ENTITIES.register("goop_portal",
            () -> BlockEntityType.Builder.of(com.middlemanagement.machine.GoopPortalBlockEntity::new, ModBlocks.GOOP_PORTAL.get()).build(null));
    public static final Supplier<BlockEntityType<com.middlemanagement.machine.GoopCanisterBlockEntity>> GOOP_CANISTER = BLOCK_ENTITIES.register("goop_canister",
            () -> BlockEntityType.Builder.of(com.middlemanagement.machine.GoopCanisterBlockEntity::new, ModBlocks.GOOP_CANISTER.get()).build(null));

    public static final Supplier<BlockEntityType<com.middlemanagement.upkeep.DropBoxBlockEntity>> DROP_BOX = BLOCK_ENTITIES.register("drop_box",
            () -> BlockEntityType.Builder.of(com.middlemanagement.upkeep.DropBoxBlockEntity::new, ModBlocks.DROP_BOX.get()).build(null));

    private ModBlockEntities() {}

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<com.middlemanagement.desert.ThumperBlockEntity>> THUMPER = BLOCK_ENTITIES.register("thumper",
            () -> BlockEntityType.Builder.of(com.middlemanagement.desert.ThumperBlockEntity::new, ModBlocks.THUMPER.get()).build(null));

    public static final Supplier<BlockEntityType<com.middlemanagement.outreach.CameraBlockEntity>> COMPANY_CAMERA = BLOCK_ENTITIES.register("company_camera",
            () -> BlockEntityType.Builder.of(com.middlemanagement.outreach.CameraBlockEntity::new, ModBlocks.COMPANY_CAMERA.get()).build(null));

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.register(modEventBus);
    }
}
