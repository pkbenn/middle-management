package com.middlemanagement.vehicle;

import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;

import java.util.function.Supplier;

/** Places a company vehicle (speeder, carrier or freighter) on the block you use it on. */
public class SpeederItem extends Item {
    private final Supplier<? extends EntityType<? extends SpeederEntity>> type;

    public SpeederItem(Properties properties) {
        this(properties, ModEntities.SPEEDER);
    }

    public SpeederItem(Properties properties, Supplier<? extends EntityType<? extends SpeederEntity>> type) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        SpeederEntity vehicle = type.get().spawn(level, pos, MobSpawnType.SPAWN_EGG);
        if (vehicle == null) return InteractionResult.FAIL;
        vehicle.setYRot(context.getRotation());
        CustomData data = context.getItemInHand().get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data != null ? data.copyTag() : new CompoundTag();
        // A picked-up vehicle keeps its fuel (and cargo); a new one comes with a starter tank.
        vehicle.setFuel(tag.contains("fuel") ? tag.getInt("fuel") : SpeederEntity.STARTER_FUEL);
        vehicle.loadPickup(tag);
        if (context.getPlayer() != null) vehicle.setOwner(context.getPlayer().getUUID());
        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
