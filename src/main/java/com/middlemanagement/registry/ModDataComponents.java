package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.keycard.KeycardInfo;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Extra data stored on item stacks. */
public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MiddleManagement.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<KeycardInfo>> KEYCARD =
            COMPONENTS.registerComponentType("keycard",
                    b -> b.persistent(KeycardInfo.CODEC).networkSynchronized(KeycardInfo.STREAM_CODEC));

    /** Synergy Suit modules fitted to a piece, by id. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.List<String>>> MODULES =
            COMPONENTS.registerComponentType("modules",
                    b -> b.persistent(com.mojang.serialization.Codec.STRING.listOf())
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8.apply(net.minecraft.network.codec.ByteBufCodecs.list())));

    /** Armor infused into a Synergy piece at an Armor Station (the donor's protection). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.middlemanagement.gear.Infusion>> INFUSION =
            COMPONENTS.registerComponentType("infusion",
                    b -> b.persistent(com.middlemanagement.gear.Infusion.CODEC).networkSynchronized(com.middlemanagement.gear.Infusion.STREAM_CODEC));

    /** A Synergy piece's charge, in sixtieths of a module-minute (see SuitPower). */
    /** FE stored in a Deflector Belt. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BELT_ENERGY =
            COMPONENTS.registerComponentType("belt_energy",
                    b -> b.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SUIT_CHARGE =
            COMPONENTS.registerComponentType("suit_charge",
                    b -> b.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Whether a Synergy piece has a Battery Pack installed (double charge). */
    /** Company Alloy Rifle: shots left in its cell (new rifles come full, see gear/RifleDefaults). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RIFLE_CELL =
            COMPONENTS.registerComponentType("rifle_cell",
                    b -> b.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Synergy Battery Packs installed past the first (the first is {@link #SUIT_BATTERY}, kept for old saves). No cap. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SUIT_BATTERIES =
            COMPONENTS.registerComponentType("suit_batteries",
                    b -> b.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SUIT_BATTERY =
            COMPONENTS.registerComponentType("suit_battery",
                    b -> b.persistent(com.mojang.serialization.Codec.BOOL).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.BOOL));

    private ModDataComponents() {}

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
