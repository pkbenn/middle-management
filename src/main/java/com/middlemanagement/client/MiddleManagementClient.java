package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Client-only setup: the guard's renderer and the on-screen task tracker. Never loaded on a dedicated server.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID, value = Dist.CLIENT)
public final class MiddleManagementClient {
    private MiddleManagementClient() {}

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // The speeder reads the local rider's movement keys through this hook (server code can't touch the keyboard).
        com.middlemanagement.vehicle.SpeederEntity.clientInput = () -> {
            net.minecraft.client.player.LocalPlayer p = net.minecraft.client.Minecraft.getInstance().player;
            if (p == null) return net.minecraft.world.phys.Vec3.ZERO;
            // Creative-flight controls: Space up, the sprint key (Ctrl) down. Shift is reserved by the game for getting off.
            boolean down = net.minecraft.client.Minecraft.getInstance().options.keySprint.isDown();
            return new net.minecraft.world.phys.Vec3(-p.input.leftImpulse, (p.input.jumping ? 1 : 0) - (down ? 1 : 0), p.input.forwardImpulse);
        };
        // The alloy shield raises like a vanilla shield (its model swaps on the "blocking" property).
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(
                com.middlemanagement.gear.GearItems.ALLOY_SHIELD.get(), ResourceLocation.withDefaultNamespace("blocking"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F));
        MiddleManagement.LOGGER.debug("Middle Management client setup complete.");
    }

    /** How Liquid Goop and Liquid Enriched Goop look in the world, in buckets and inside any mod's tanks. */
    @SubscribeEvent
    static void onClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerFluidType(liquid("liquid_goop"), com.middlemanagement.goop.GoopFluids.GOOP_TYPE.get());
        event.registerFluidType(liquid("liquid_enriched_goop"), com.middlemanagement.goop.GoopFluids.ENRICHED_TYPE.get());
        // The rifle is held like a loaded crossbow: both arms forward.
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
                                                                                net.minecraft.world.InteractionHand hand,
                                                                                net.minecraft.world.item.ItemStack stack) {
                return entity.swinging ? null : net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
        }, com.middlemanagement.gear.GearItems.ALLOY_RIFLE.get());
    }

    private static net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions liquid(String name) {
        ResourceLocation still = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "block/" + name + "_still");
        ResourceLocation flow = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "block/" + name + "_flow");
        return new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return still;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return flow;
            }
        };
    }

    @SubscribeEvent
    static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
                renderer.addLayer(new WornGearLayer(renderer, event.getEntityModels().bakeLayer(WornGearLayer.LAYER)));
            }
        }
    }

    @SubscribeEvent
    static void onAdditionalModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        event.register(CameraRenderer.HEAD);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.middlemanagement.registry.ModBlockEntities.COMPANY_CAMERA.get(), CameraRenderer::new);
        event.registerEntityRenderer(ModEntities.GUARD.get(), GuardRenderer::new);
        event.registerEntityRenderer(ModEntities.RESEARCHER.get(), ResearcherRenderer::new);
        event.registerEntityRenderer(ModEntities.EMPLOYEE.get(), EmployeeRenderer::new);
        event.registerEntityRenderer(ModEntities.FOUNDER.get(), FounderRenderer::new);
        event.registerEntityRenderer(ModEntities.BRIAN.get(), BrianRenderer::new);
        event.registerEntityRenderer(ModEntities.GOOPIFIED_ZOMBIE.get(), GoopifiedRenderers.Zombie::new);
        event.registerEntityRenderer(ModEntities.GOOPIFIED_SKELETON.get(), GoopifiedRenderers.Skeleton::new);
        event.registerEntityRenderer(ModEntities.GOOPIFIED_SPIDER.get(), GoopifiedRenderers.Spider::new);
        event.registerEntityRenderer(ModEntities.GOOPIFIED_CREEPER.get(), GoopifiedRenderers.Creeper::new);
        event.registerEntityRenderer(ModEntities.GOOPIFIED_ENDERMAN.get(), GoopifiedRenderers.Enderman::new);
        event.registerEntityRenderer(ModEntities.LIVING_GOOP.get(), LivingGoopRenderer::new);
        event.registerEntityRenderer(ModEntities.GOOP_COW.get(), GoopWildlifeRenderers.Cow::new);
        event.registerEntityRenderer(ModEntities.GOOP_PIG.get(), GoopWildlifeRenderers.Pig::new);
        event.registerEntityRenderer(ModEntities.GOOP_SHEEP.get(), GoopWildlifeRenderers.Sheep::new);
        event.registerEntityRenderer(ModEntities.GOOP_CHICKEN.get(), GoopWildlifeRenderers.Chicken::new);
        event.registerEntityRenderer(ModEntities.GOOP_DRIFTER.get(), GoopWildlifeRenderers.Drifter::new);
        event.registerEntityRenderer(ModEntities.AUDITOR.get(), AuditorRenderer::new);
        event.registerEntityRenderer(ModEntities.COWORKER.get(), CoworkerRenderer::new);
        event.registerEntityRenderer(ModEntities.GOOP_BOLT.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.GOOP_CORE.get(), GoopCoreRenderer::new);
        event.registerEntityRenderer(ModEntities.SPEEDER.get(), SpeederRenderer::new);
        event.registerEntityRenderer(ModEntities.CARRIER.get(), ctx -> new VehicleRenderer<>(ctx, VehicleModels.CARRIER, "carrier", 1.4F));
        event.registerEntityRenderer(ModEntities.SANDBITER.get(), WormModels.SandbiterRenderer::new);
        event.registerEntityRenderer(ModEntities.VEINWORM.get(), WormModels.SandbiterRenderer::veinworm);
        event.registerEntityRenderer(ModEntities.DUNE_STRIDER.get(), LifeModels.DuneStriderRenderer::new);
        event.registerEntityRenderer(ModEntities.GOOP_MOTH.get(), LifeModels.GoopMothRenderer::new);
        event.registerEntityRenderer(ModEntities.LOST_INTERN.get(), LostInternRenderer::new);
        event.registerEntityRenderer(ModEntities.COURIER_DRONE.get(), CourierDroneRenderer::new);
        event.registerEntityRenderer(ModEntities.NEST_QUEEN.get(), BossModels::queen);
        event.registerEntityRenderer(ModEntities.CHAIRMAN.get(), ctx -> new SuitedBossRenderer<>(ctx, "chairman"));
        event.registerEntityRenderer(ModEntities.AUDITOR_GENERAL.get(), ctx -> new SuitedBossRenderer<>(ctx, "auditor_general"));
        event.registerEntityRenderer(com.middlemanagement.places.Places.NIGHT_CUSTODIAN.get(), ctx -> new SuitedBossRenderer<>(ctx, "night_custodian"));
        event.registerEntityRenderer(com.middlemanagement.places.Places.LAST_SHAREHOLDER.get(), ctx -> new SuitedBossRenderer<>(ctx, "last_shareholder"));
        event.registerEntityRenderer(com.middlemanagement.places.Places.GOOP_VILLAGER.get(), GoopifiedRenderers.Villager::new);
        event.registerEntityRenderer(com.middlemanagement.places.AfterHours.GRINNER.get(), AfterHoursRenderers.Grinner::new);
        event.registerEntityRenderer(com.middlemanagement.places.AfterHours.STRAY.get(), AfterHoursRenderers.Stray::new);
        event.registerEntityRenderer(com.middlemanagement.places.AfterHours.TEAM_BUILDER.get(), ctx -> new SuitedBossRenderer<>(ctx, "team_builder"));
        event.registerEntityRenderer(ModEntities.EGG_SAC.get(), BossModels::sac);
        event.registerEntityRenderer(ModEntities.ELDER_WORM.get(), WormModels.ElderWormRenderer::new);
        event.registerEntityRenderer(ModEntities.ORNITHOPTER.get(), ctx -> new VehicleRenderer<>(ctx, VehicleModels.ORNITHOPTER, "ornithopter", 1.8F, 1.5F));
        event.registerEntityRenderer(ModEntities.TRANSIT_ORNITHOPTER.get(), ctx -> new VehicleRenderer<>(ctx, VehicleModels.ORNITHOPTER, "ornithopter", 1.8F, 1.5F));
        event.registerEntityRenderer(ModEntities.FREIGHTER.get(), ctx -> new VehicleRenderer<>(ctx, VehicleModels.FREIGHTER, "freighter", 1.5F));
        event.registerEntityRenderer(ModEntities.CARGO_SHIP.get(), CargoShipRenderer::new);
        event.registerEntityRenderer(ModEntities.CAMERA_EYE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.DRONE.get(), DroneRenderer::new);
        event.registerEntityRenderer(ModEntities.LASER_BOLT.get(), LaserRenderer::new);
        event.registerEntityRenderer(ModEntities.GUARD_BOLT.get(),
                ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 1.0F, true));
    }

    @SubscribeEvent
    static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SpeederModel.LAYER, SpeederModel::createLayer);
        event.registerLayerDefinition(VehicleModels.CARRIER, VehicleModels::carrier);
        event.registerLayerDefinition(VehicleModels.ORNITHOPTER, VehicleModels::ornithopter);
        event.registerLayerDefinition(WornGearLayer.LAYER, WornGearLayer::create);
        event.registerLayerDefinition(WormModels.SANDBITER, WormModels::sandbiter);
        event.registerLayerDefinition(LifeModels.DUNE_STRIDER, LifeModels::duneStrider);
        event.registerLayerDefinition(LifeModels.GOOP_MOTH, LifeModels::goopMoth);
        event.registerLayerDefinition(BossModels.NEST_QUEEN, BossModels::nestQueen);
        event.registerLayerDefinition(BossModels.EGG_SAC, BossModels::eggSac);
        event.registerLayerDefinition(WormModels.WORM_HEAD, WormModels::wormHead);
        event.registerLayerDefinition(WormModels.WORM_SEGMENT, WormModels::wormSegment);
        event.registerLayerDefinition(VehicleModels.FREIGHTER, VehicleModels::freighter);
        event.registerLayerDefinition(CargoShipModel.LAYER, CargoShipModel::createLayer);
        event.registerLayerDefinition(GoopWildlifeModels.COW, GoopWildlifeModels::cow);
        event.registerLayerDefinition(GoopWildlifeModels.PIG, GoopWildlifeModels::pig);
        event.registerLayerDefinition(GoopWildlifeModels.SHEEP, GoopWildlifeModels::sheep);
        event.registerLayerDefinition(GoopWildlifeModels.CHICKEN, GoopWildlifeModels::chicken);
    }

    @SubscribeEvent
    static void onRegisterMenuScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(com.middlemanagement.registry.ModMenus.ARMOR_STATION.get(), com.middlemanagement.client.screen.ArmorStationScreen::new);
    }

    @SubscribeEvent
    static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "task_tracker"), TaskTrackerHud::render);
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "remote_view"), RemoteViewHud::render);
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "fuel_gauge"), FuelGaugeHud::render);
    }
}
