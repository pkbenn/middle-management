package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.npc.GuardEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MiddleManagement.MODID);

    public static final Supplier<EntityType<GuardEntity>> GUARD = ENTITIES.register("guard",
            () -> EntityType.Builder.of(GuardEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("middlemanagement:guard"));

    public static final Supplier<EntityType<com.middlemanagement.transit.CargoShipEntity>> CARGO_SHIP = ENTITIES.register("cargo_ship",
            () -> EntityType.Builder.<com.middlemanagement.transit.CargoShipEntity>of(com.middlemanagement.transit.CargoShipEntity::new, MobCategory.MISC)
                    .sized(4.0F, 2.0F)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .fireImmune()
                    .build("middlemanagement:cargo_ship"));

    /** Company ornithopter traffic between towers: a cargo ship in every way but its looks. */
    public static final Supplier<EntityType<com.middlemanagement.transit.CargoShipEntity>> TRANSIT_ORNITHOPTER = ENTITIES.register("transit_ornithopter",
            () -> EntityType.Builder.<com.middlemanagement.transit.CargoShipEntity>of(com.middlemanagement.transit.CargoShipEntity::new, MobCategory.MISC)
                    .sized(3.5F, 2.2F)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .fireImmune()
                    .build("middlemanagement:transit_ornithopter"));

    public static final Supplier<EntityType<com.middlemanagement.npc.GuardBolt>> GUARD_BOLT = ENTITIES.register("guard_bolt",
            () -> EntityType.Builder.<com.middlemanagement.npc.GuardBolt>of(com.middlemanagement.npc.GuardBolt::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("middlemanagement:guard_bolt"));

    /** Company Alloy Rifle lasers (players and guards). */
    public static final Supplier<EntityType<com.middlemanagement.gear.LaserBolt>> LASER_BOLT = ENTITIES.register("laser_bolt",
            () -> EntityType.Builder.<com.middlemanagement.gear.LaserBolt>of(com.middlemanagement.gear.LaserBolt::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
                    .build("middlemanagement:laser_bolt"));

    public static final Supplier<EntityType<com.middlemanagement.vehicle.SpeederEntity>> SPEEDER = ENTITIES.register("speeder",
            () -> EntityType.Builder.of(com.middlemanagement.vehicle.SpeederEntity::new, MobCategory.MISC)
                    .sized(1.6F, 0.9F)
                    .clientTrackingRange(10)
                    .build("middlemanagement:speeder"));

    public static final Supplier<EntityType<com.middlemanagement.vehicle.CarrierEntity>> CARRIER = ENTITIES.register("carrier",
            () -> EntityType.Builder.of(com.middlemanagement.vehicle.CarrierEntity::new, MobCategory.MISC)
                    .sized(2.6F, 1.0F)
                    .clientTrackingRange(10)
                    .build("middlemanagement:carrier"));

    public static final Supplier<EntityType<com.middlemanagement.vehicle.OrnithopterEntity>> ORNITHOPTER = ENTITIES.register("ornithopter",
            () -> EntityType.Builder.of(com.middlemanagement.vehicle.OrnithopterEntity::new, MobCategory.MISC)
                    .sized(3.5F, 2.2F)
                    .clientTrackingRange(12)
                    .build("middlemanagement:ornithopter"));

    public static final Supplier<EntityType<com.middlemanagement.vehicle.FreighterEntity>> FREIGHTER = ENTITIES.register("freighter",
            () -> EntityType.Builder.of(com.middlemanagement.vehicle.FreighterEntity::new, MobCategory.MISC)
                    .sized(2.8F, 1.6F)
                    .clientTrackingRange(10)
                    .build("middlemanagement:freighter"));

    public static final Supplier<EntityType<com.middlemanagement.tracking.CameraEyeEntity>> CAMERA_EYE = ENTITIES.register("camera_eye",
            () -> EntityType.Builder.<com.middlemanagement.tracking.CameraEyeEntity>of(com.middlemanagement.tracking.CameraEyeEntity::new, MobCategory.MISC)
                    .sized(0.2F, 0.2F)
                    .eyeHeight(0.1F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(8)
                    .updateInterval(20)
                    .build("middlemanagement:camera_eye"));

    public static final Supplier<EntityType<com.middlemanagement.company.DroneEntity>> DRONE = ENTITIES.register("field_drone",
            () -> EntityType.Builder.<com.middlemanagement.company.DroneEntity>of(com.middlemanagement.company.DroneEntity::new, MobCategory.MISC)
                    .sized(0.7F, 0.4F)
                    .eyeHeight(0.2F)
                    .fireImmune()
                    .noSummon()
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build("middlemanagement:field_drone"));

    public static final Supplier<EntityType<com.middlemanagement.research.ResearcherEntity>> RESEARCHER = ENTITIES.register("researcher",
            () -> EntityType.Builder.<com.middlemanagement.research.ResearcherEntity>of(com.middlemanagement.research.ResearcherEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("middlemanagement:researcher"));

    public static final Supplier<EntityType<com.middlemanagement.npc.EmployeeEntity>> EMPLOYEE = ENTITIES.register("company_employee",
            () -> EntityType.Builder.<com.middlemanagement.npc.EmployeeEntity>of(com.middlemanagement.npc.EmployeeEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("middlemanagement:company_employee"));

    public static final Supplier<EntityType<com.middlemanagement.ending.FounderEntity>> FOUNDER = ENTITIES.register("the_founder",
            () -> EntityType.Builder.<com.middlemanagement.ending.FounderEntity>of(com.middlemanagement.ending.FounderEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(12)
                    .build("middlemanagement:the_founder"));

    /** Round 15: Brian in person and his goop bolts. */
    public static final Supplier<EntityType<com.middlemanagement.ending.BrianEntity>> BRIAN = ENTITIES.register("brian",
            () -> EntityType.Builder.<com.middlemanagement.ending.BrianEntity>of(com.middlemanagement.ending.BrianEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .build("middlemanagement:brian"));

    /** Herobrine's goop cores: while one stands, his shell grows back. */
    public static final Supplier<EntityType<com.middlemanagement.ending.GoopCoreEntity>> GOOP_CORE = ENTITIES.register("goop_core",
            () -> EntityType.Builder.<com.middlemanagement.ending.GoopCoreEntity>of(com.middlemanagement.ending.GoopCoreEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .build("middlemanagement:goop_core"));
    public static final Supplier<EntityType<com.middlemanagement.ending.GoopBoltEntity>> GOOP_BOLT = ENTITIES.register("goop_bolt",
            () -> EntityType.Builder.<com.middlemanagement.ending.GoopBoltEntity>of(com.middlemanagement.ending.GoopBoltEntity::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("middlemanagement:goop_bolt"));

    /**
     * Round 19: goopified monsters, risen on goop grass or raised by Herobrine in the final fight. The zombie was the
     * round 15 "goop_thrall"; the alias keeps any already in a world (and their spawn eggs).
     */
    public static final Supplier<EntityType<com.middlemanagement.goopified.GoopifiedZombieEntity>> GOOPIFIED_ZOMBIE = ENTITIES.register("goopified_zombie",
            () -> EntityType.Builder.<com.middlemanagement.goopified.GoopifiedZombieEntity>of(com.middlemanagement.goopified.GoopifiedZombieEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build("middlemanagement:goopified_zombie"));
    public static final Supplier<EntityType<com.middlemanagement.goopified.GoopifiedSkeletonEntity>> GOOPIFIED_SKELETON = ENTITIES.register("goopified_skeleton",
            () -> EntityType.Builder.<com.middlemanagement.goopified.GoopifiedSkeletonEntity>of(com.middlemanagement.goopified.GoopifiedSkeletonEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.99F)
                    .clientTrackingRange(8)
                    .build("middlemanagement:goopified_skeleton"));
    public static final Supplier<EntityType<com.middlemanagement.goopified.GoopifiedSpiderEntity>> GOOPIFIED_SPIDER = ENTITIES.register("goopified_spider",
            () -> EntityType.Builder.<com.middlemanagement.goopified.GoopifiedSpiderEntity>of(com.middlemanagement.goopified.GoopifiedSpiderEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 0.9F)
                    .clientTrackingRange(8)
                    .build("middlemanagement:goopified_spider"));
    public static final Supplier<EntityType<com.middlemanagement.goopified.GoopifiedCreeperEntity>> GOOPIFIED_CREEPER = ENTITIES.register("goopified_creeper",
            () -> EntityType.Builder.<com.middlemanagement.goopified.GoopifiedCreeperEntity>of(com.middlemanagement.goopified.GoopifiedCreeperEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.7F)
                    .clientTrackingRange(8)
                    .build("middlemanagement:goopified_creeper"));
    public static final Supplier<EntityType<com.middlemanagement.goopified.GoopifiedEndermanEntity>> GOOPIFIED_ENDERMAN = ENTITIES.register("goopified_enderman",
            () -> EntityType.Builder.<com.middlemanagement.goopified.GoopifiedEndermanEntity>of(com.middlemanagement.goopified.GoopifiedEndermanEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 2.9F)
                    .clientTrackingRange(8)
                    .build("middlemanagement:goopified_enderman"));

    static {
        ENTITIES.addAlias(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "goop_thrall"),
                ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "goopified_zombie"));
    }

    /** Round 15: goop grass getting up and moving about. A slime underneath: it sizes itself from these 0.52 blocks. */
    public static final Supplier<EntityType<com.middlemanagement.ending.LivingGoopEntity>> LIVING_GOOP = ENTITIES.register("living_goop",
            () -> EntityType.Builder.<com.middlemanagement.ending.LivingGoopEntity>of(com.middlemanagement.ending.LivingGoopEntity::new, MobCategory.MONSTER)
                    .sized(0.52F, 0.52F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("middlemanagement:living_goop"));

    // Round 18: what the goop keeps (wildlife package). Goop animals use their animal's size.
    public static final Supplier<EntityType<com.middlemanagement.wildlife.GoopCowEntity>> GOOP_COW = ENTITIES.register("goop_cow",
            () -> EntityType.Builder.<com.middlemanagement.wildlife.GoopCowEntity>of(com.middlemanagement.wildlife.GoopCowEntity::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.4F).eyeHeight(1.3F).clientTrackingRange(10).build("middlemanagement:goop_cow"));
    public static final Supplier<EntityType<com.middlemanagement.wildlife.GoopPigEntity>> GOOP_PIG = ENTITIES.register("goop_pig",
            () -> EntityType.Builder.<com.middlemanagement.wildlife.GoopPigEntity>of(com.middlemanagement.wildlife.GoopPigEntity::new, MobCategory.CREATURE)
                    .sized(0.9F, 0.9F).clientTrackingRange(10).build("middlemanagement:goop_pig"));
    public static final Supplier<EntityType<com.middlemanagement.wildlife.GoopSheepEntity>> GOOP_SHEEP = ENTITIES.register("goop_sheep",
            () -> EntityType.Builder.<com.middlemanagement.wildlife.GoopSheepEntity>of(com.middlemanagement.wildlife.GoopSheepEntity::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.3F).eyeHeight(1.235F).clientTrackingRange(10).build("middlemanagement:goop_sheep"));
    public static final Supplier<EntityType<com.middlemanagement.wildlife.GoopChickenEntity>> GOOP_CHICKEN = ENTITIES.register("goop_chicken",
            () -> EntityType.Builder.<com.middlemanagement.wildlife.GoopChickenEntity>of(com.middlemanagement.wildlife.GoopChickenEntity::new, MobCategory.CREATURE)
                    .sized(0.4F, 0.7F).eyeHeight(0.644F).clientTrackingRange(10).build("middlemanagement:goop_chicken"));
    public static final Supplier<EntityType<com.middlemanagement.wildlife.GoopDrifterEntity>> GOOP_DRIFTER = ENTITIES.register("goop_drifter",
            () -> EntityType.Builder.<com.middlemanagement.wildlife.GoopDrifterEntity>of(com.middlemanagement.wildlife.GoopDrifterEntity::new, MobCategory.AMBIENT)
                    .sized(0.5F, 0.5F).eyeHeight(0.3F).clientTrackingRange(8).build("middlemanagement:goop_drifter"));

    /** Round 25: life in the world. */
    public static final Supplier<EntityType<com.middlemanagement.life.DuneStriderEntity>> DUNE_STRIDER = ENTITIES.register("dune_strider",
            () -> EntityType.Builder.<com.middlemanagement.life.DuneStriderEntity>of(com.middlemanagement.life.DuneStriderEntity::new, MobCategory.CREATURE)
                    .sized(1.4F, 2.4F).eyeHeight(2.2F).clientTrackingRange(10).build("middlemanagement:dune_strider"));

    public static final Supplier<EntityType<com.middlemanagement.life.GoopMothEntity>> GOOP_MOTH = ENTITIES.register("goop_moth",
            () -> EntityType.Builder.<com.middlemanagement.life.GoopMothEntity>of(com.middlemanagement.life.GoopMothEntity::new, MobCategory.AMBIENT)
                    .sized(0.4F, 0.3F).eyeHeight(0.15F).clientTrackingRange(6).build("middlemanagement:goop_moth"));

    public static final Supplier<EntityType<com.middlemanagement.life.LostInternEntity>> LOST_INTERN = ENTITIES.register("lost_intern",
            () -> EntityType.Builder.<com.middlemanagement.life.LostInternEntity>of(com.middlemanagement.life.LostInternEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).build("middlemanagement:lost_intern"));

    public static final Supplier<EntityType<com.middlemanagement.life.CourierDroneEntity>> COURIER_DRONE = ENTITIES.register("courier_drone",
            () -> EntityType.Builder.<com.middlemanagement.life.CourierDroneEntity>of(com.middlemanagement.life.CourierDroneEntity::new, MobCategory.MISC)
                    .sized(1.0F, 0.9F).eyeHeight(0.5F).clientTrackingRange(16).build("middlemanagement:courier_drone"));

    /** Round 25: the Nest Queen and her egg sacs. */
    public static final Supplier<EntityType<com.middlemanagement.boss.NestQueenEntity>> NEST_QUEEN = ENTITIES.register("nest_queen",
            () -> EntityType.Builder.<com.middlemanagement.boss.NestQueenEntity>of(com.middlemanagement.boss.NestQueenEntity::new, MobCategory.MONSTER)
                    .sized(2.6F, 2.0F).eyeHeight(1.4F).clientTrackingRange(12).build("middlemanagement:nest_queen"));
    public static final Supplier<EntityType<com.middlemanagement.boss.EggSacEntity>> EGG_SAC = ENTITIES.register("egg_sac",
            () -> EntityType.Builder.<com.middlemanagement.boss.EggSacEntity>of(com.middlemanagement.boss.EggSacEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 0.9F).eyeHeight(0.5F).clientTrackingRange(10).build("middlemanagement:egg_sac"));

    public static final Supplier<EntityType<com.middlemanagement.boss.ChairmanEntity>> CHAIRMAN = ENTITIES.register("chairman",
            () -> EntityType.Builder.<com.middlemanagement.boss.ChairmanEntity>of(com.middlemanagement.boss.ChairmanEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(12).build("middlemanagement:chairman"));

    public static final Supplier<EntityType<com.middlemanagement.boss.AuditorGeneralEntity>> AUDITOR_GENERAL = ENTITIES.register("auditor_general",
            () -> EntityType.Builder.<com.middlemanagement.boss.AuditorGeneralEntity>of(com.middlemanagement.boss.AuditorGeneralEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(12).build("middlemanagement:auditor_general"));

    /** Round 24: the desert's little worms and the Elder Worm boss. */
    public static final Supplier<EntityType<com.middlemanagement.desert.SandbiterEntity>> SANDBITER = ENTITIES.register("sandbiter",
            () -> EntityType.Builder.<com.middlemanagement.desert.SandbiterEntity>of(com.middlemanagement.desert.SandbiterEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 0.7F).eyeHeight(0.45F).clientTrackingRange(8).build("middlemanagement:sandbiter"));
    public static final Supplier<EntityType<com.middlemanagement.desert.VeinwormEntity>> VEINWORM = ENTITIES.register("veinworm",
            () -> EntityType.Builder.<com.middlemanagement.desert.VeinwormEntity>of(com.middlemanagement.desert.VeinwormEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 1.4F).eyeHeight(1.0F).clientTrackingRange(10).build("middlemanagement:veinworm"));
    public static final Supplier<EntityType<com.middlemanagement.desert.ElderWormEntity>> ELDER_WORM = ENTITIES.register("elder_worm",
            () -> EntityType.Builder.<com.middlemanagement.desert.ElderWormEntity>of(com.middlemanagement.desert.ElderWormEntity::new, MobCategory.MONSTER)
                    .sized(com.middlemanagement.desert.ElderWormEntity.HEAD_SIZE, com.middlemanagement.desert.ElderWormEntity.HEAD_SIZE)
                    .eyeHeight(4.0F).fireImmune().clientTrackingRange(16).updateInterval(1).build("middlemanagement:elder_worm"));

    /** Round 18: the surprise audit's auditor, at reception for five minutes. */
    public static final Supplier<EntityType<com.middlemanagement.office.AuditorEntity>> AUDITOR = ENTITIES.register("auditor",
            () -> EntityType.Builder.<com.middlemanagement.office.AuditorEntity>of(com.middlemanagement.office.AuditorEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build("middlemanagement:auditor"));

    /** Round 18: the named staff on a tower's roster. */
    public static final Supplier<EntityType<com.middlemanagement.office.CoworkerEntity>> COWORKER = ENTITIES.register("coworker",
            () -> EntityType.Builder.<com.middlemanagement.office.CoworkerEntity>of(com.middlemanagement.office.CoworkerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build("middlemanagement:coworker"));

    private ModEntities() {}

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
    }

    @SubscribeEvent
    static void onSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        event.register(DUNE_STRIDER.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.middlemanagement.life.DuneStriderEntity::canSpawn, net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    @SubscribeEvent
    static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(GUARD.get(), GuardEntity.createAttributes().build());
        event.put(RESEARCHER.get(), com.middlemanagement.research.ResearcherEntity.createAttributes().build());
        event.put(EMPLOYEE.get(), com.middlemanagement.npc.EmployeeEntity.createAttributes().build());
        event.put(FOUNDER.get(), com.middlemanagement.ending.FounderEntity.createAttributes().build());
        event.put(BRIAN.get(), com.middlemanagement.ending.BrianEntity.createAttributes().build());
        event.put(GOOPIFIED_ZOMBIE.get(), com.middlemanagement.goopified.GoopifiedZombieEntity.createAttributes().build());
        event.put(GOOPIFIED_SKELETON.get(), com.middlemanagement.goopified.GoopifiedSkeletonEntity.createAttributes().build());
        event.put(GOOPIFIED_SPIDER.get(), com.middlemanagement.goopified.GoopifiedSpiderEntity.createAttributes().build());
        event.put(GOOPIFIED_CREEPER.get(), com.middlemanagement.goopified.GoopifiedCreeperEntity.createAttributes().build());
        event.put(GOOPIFIED_ENDERMAN.get(), com.middlemanagement.goopified.GoopifiedEndermanEntity.createAttributes().build());
        event.put(LIVING_GOOP.get(), net.minecraft.world.entity.monster.Monster.createMonsterAttributes().build());
        event.put(GOOP_COW.get(), com.middlemanagement.wildlife.GoopCowEntity.createAttributes().build());
        event.put(GOOP_PIG.get(), com.middlemanagement.wildlife.GoopPigEntity.createAttributes().build());
        event.put(GOOP_SHEEP.get(), com.middlemanagement.wildlife.GoopSheepEntity.createAttributes().build());
        event.put(GOOP_CHICKEN.get(), com.middlemanagement.wildlife.GoopChickenEntity.createAttributes().build());
        event.put(GOOP_DRIFTER.get(), com.middlemanagement.wildlife.GoopDrifterEntity.createAttributes().build());
        event.put(AUDITOR.get(), com.middlemanagement.office.AuditorEntity.createAttributes().build());
        event.put(SANDBITER.get(), com.middlemanagement.desert.SandbiterEntity.createAttributes().build());
        event.put(CHAIRMAN.get(), com.middlemanagement.boss.ChairmanEntity.createAttributes().build());
        event.put(AUDITOR_GENERAL.get(), com.middlemanagement.boss.AuditorGeneralEntity.createAttributes().build());
        event.put(NEST_QUEEN.get(), com.middlemanagement.boss.NestQueenEntity.createAttributes().build());
        event.put(EGG_SAC.get(), com.middlemanagement.boss.EggSacEntity.createAttributes().build());
        event.put(COURIER_DRONE.get(), com.middlemanagement.life.CourierDroneEntity.createAttributes().build());
        event.put(LOST_INTERN.get(), com.middlemanagement.life.LostInternEntity.createAttributes().build());
        event.put(GOOP_MOTH.get(), com.middlemanagement.life.GoopMothEntity.createAttributes().build());
        event.put(DUNE_STRIDER.get(), com.middlemanagement.life.DuneStriderEntity.createAttributes().build());
        event.put(VEINWORM.get(), com.middlemanagement.desert.VeinwormEntity.createAttributes().build());
        event.put(ELDER_WORM.get(), com.middlemanagement.desert.ElderWormEntity.createAttributes().build());
        event.put(COWORKER.get(), com.middlemanagement.office.CoworkerEntity.createAttributes().build());
    }
}
