package com.middlemanagement.goop;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Goop and Enriched Goop as liquids, so they go in buckets, any mod's tanks and pipes, and a pump can lift a pool.
 * One item is {@link #MB_PER_ITEM} millibuckets: a bucket is 8 Goop.
 *
 * <p>The liquid is thick (slow to flow, slow to wade, soft to land in, like the block) and never makes more of
 * itself: two sources side by side don't fill a gap, so a bucket can't be turned into two.
 */
public final class GoopFluids {
    private GoopFluids() {}

    public static final int MB_PER_ITEM = 125;

    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, MiddleManagement.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, MiddleManagement.MODID);

    private static FluidType.Properties thick() {
        return FluidType.Properties.create()
                .density(3000)
                .viscosity(6000)
                .temperature(300)
                .motionScale(0.004)
                .fallDistanceModifier(0.0F)
                .canSwim(true)
                .canDrown(true)
                .canExtinguish(true)
                .canConvertToSource(false)
                .supportsBoating(false)
                .canHydrate(false)
                .pathType(PathType.STICKY_HONEY)
                .adjacentPathType(null)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
    }

    public static final DeferredHolder<FluidType, FluidType> GOOP_TYPE = TYPES.register("liquid_goop", () -> new FluidType(thick()));
    public static final DeferredHolder<FluidType, FluidType> ENRICHED_TYPE = TYPES.register("liquid_enriched_goop", () -> new FluidType(thick()));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> GOOP = FLUIDS.register("liquid_goop",
            () -> new BaseFlowingFluid.Source(goopProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_GOOP = FLUIDS.register("flowing_liquid_goop",
            () -> new BaseFlowingFluid.Flowing(goopProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> ENRICHED = FLUIDS.register("liquid_enriched_goop",
            () -> new BaseFlowingFluid.Source(enrichedProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_ENRICHED = FLUIDS.register("flowing_liquid_enriched_goop",
            () -> new BaseFlowingFluid.Flowing(enrichedProperties()));

    private static BaseFlowingFluid.Properties goopProperties() {
        return new BaseFlowingFluid.Properties(GOOP_TYPE, GOOP, FLOWING_GOOP)
                .bucket(ModItems.GOOP_BUCKET).block(ModBlocks.LIQUID_GOOP)
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(20).explosionResistance(100.0F);
    }

    private static BaseFlowingFluid.Properties enrichedProperties() {
        return new BaseFlowingFluid.Properties(ENRICHED_TYPE, ENRICHED, FLOWING_ENRICHED)
                .bucket(ModItems.ENRICHED_GOOP_BUCKET).block(ModBlocks.LIQUID_ENRICHED_GOOP)
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(20).explosionResistance(100.0F);
    }

    /** Liquid Goop worth this many items. */
    public static FluidStack goop(int items) {
        return new FluidStack(GOOP.get(), items * MB_PER_ITEM);
    }

    public static FluidStack enriched(int items) {
        return new FluidStack(ENRICHED.get(), items * MB_PER_ITEM);
    }

    /** The item a liquid is made of, or empty for any other liquid. */
    public static ItemStack itemFor(FluidStack fluid) {
        if (fluid.is(GOOP.get())) return new ItemStack(ModItems.COMPANY_GOOP.get());
        if (fluid.is(ENRICHED.get())) return new ItemStack(ModItems.ENRICHED_GOOP.get());
        return ItemStack.EMPTY;
    }

    public static Item.Properties bucketProperties() {
        return new Item.Properties().craftRemainder(net.minecraft.world.item.Items.BUCKET).stacksTo(1);
    }

    /**
     * A bucket (or any mod's portable tank) used on a block that holds {@code fluid}: fills or empties it through the
     * block's liquid handler. Returns null when the held item isn't empty and holds some other liquid, so the click
     * falls through to the block's normal use.
     */
    @org.jetbrains.annotations.Nullable
    public static net.minecraft.world.ItemInteractionResult useContainer(ItemStack stack, Fluid fluid, net.minecraft.world.level.Level level,
                                                                          net.minecraft.core.BlockPos pos, net.minecraft.world.entity.player.Player player,
                                                                          net.minecraft.world.InteractionHand hand, net.minecraft.core.Direction side) {
        if (net.neoforged.neoforge.fluids.FluidUtil.getFluidHandler(stack).isEmpty()) return null;
        java.util.Optional<FluidStack> held = net.neoforged.neoforge.fluids.FluidUtil.getFluidContained(stack);
        if (held.isPresent() && !held.get().is(fluid)) return null;
        if (!level.isClientSide()) net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, level, pos, side);
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
    }
}
