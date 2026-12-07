package com.middlemanagement.compat.jade;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.gear.ArmorStationBlock;
import com.middlemanagement.goop.GoopAppetite;
import com.middlemanagement.goop.GoopBlock;
import com.middlemanagement.gear.ArmorStationBlockEntity;
import com.middlemanagement.gear.SuitPower;
import com.middlemanagement.keycard.KeycardReaderBlock;
import com.middlemanagement.machine.GoopCanisterBlock;
import com.middlemanagement.machine.GoopCanisterBlockEntity;
import com.middlemanagement.machine.GoopEnricherBlock;
import com.middlemanagement.machine.GoopEnricherBlockEntity;
import com.middlemanagement.machine.ReclamationBlock;
import com.middlemanagement.machine.ReclamationBlockEntity;
import com.middlemanagement.machine.SynthesizerBlock;
import com.middlemanagement.machine.SynthesizerBlockEntity;
import com.middlemanagement.terminal.DeskComputerBlock;
import com.middlemanagement.terminal.DeskComputerBlockEntity;
import com.middlemanagement.tracking.SignalJammerBlock;
import com.middlemanagement.tracking.SignalJammerBlockEntity;
import com.middlemanagement.upkeep.DropBoxBlock;
import com.middlemanagement.upkeep.DropBoxBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Jade (the "what am I looking at" overlay): shows what's inside the company's machines without opening them.
 * Jade finds this class by its annotation and only when Jade is installed; nothing else in the mod refers to it.
 */
@WailaPlugin
public class MiddleManagementJadePlugin implements IWailaPlugin {
    public static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "machine");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Machines.INSTANCE, GoopCanisterBlockEntity.class);
        registration.registerBlockDataProvider(Machines.INSTANCE, GoopEnricherBlockEntity.class);
        registration.registerBlockDataProvider(Machines.INSTANCE, ReclamationBlockEntity.class);
        registration.registerBlockDataProvider(Machines.INSTANCE, SynthesizerBlockEntity.class);
        registration.registerBlockDataProvider(Machines.INSTANCE, DeskComputerBlockEntity.class);
        registration.registerBlockDataProvider(Machines.INSTANCE, SignalJammerBlockEntity.class);
        registration.registerBlockDataProvider(Machines.INSTANCE, DropBoxBlockEntity.class);
        registration.registerBlockDataProvider(Machines.INSTANCE, ArmorStationBlockEntity.class);
        // Goop blocks have no block entity: Jade asks by block class (its registration takes either).
        registration.registerBlockDataProvider(Machines.INSTANCE, GoopBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Machines.INSTANCE, GoopCanisterBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, GoopEnricherBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, ReclamationBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, SynthesizerBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, DeskComputerBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, SignalJammerBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, DropBoxBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, ArmorStationBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, KeycardReaderBlock.class);
        registration.registerBlockComponent(Machines.INSTANCE, GoopBlock.class);
    }

    /** One provider for every machine: the server packs a few numbers, the client turns them into lines. */
    public enum Machines implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlock() instanceof GoopBlock && accessor.getLevel() instanceof ServerLevel server) {
                MachineInfo.writeAppetite(data, GoopAppetite.appetite(server, accessor.getPosition()));
                return;
            }
            MachineInfo.write(data, accessor.getBlockEntity());
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlock() instanceof KeycardReaderBlock && accessor.getBlockState().hasProperty(KeycardReaderBlock.CLEARANCE)) {
                tooltip.add(Component.translatable("middlemanagement.jade.clearance", accessor.getBlockState().getValue(KeycardReaderBlock.CLEARANCE)));
                return;
            }
            for (Component line : MachineInfo.lines(accessor.getServerData())) tooltip.add(line);
        }
    }

    /** Kept free of Jade types so a game test can check the lines without Jade installed. */
    public static final class MachineInfo {
        private MachineInfo() {}

        public static void write(CompoundTag data, BlockEntity be) {
            if (be instanceof GoopCanisterBlockEntity canister) {
                data.putString("mm", "canister");
                data.putInt("goop", canister.goop());
                data.putInt("cap", GoopCanisterBlockEntity.CAPACITY);
            } else if (be instanceof GoopEnricherBlockEntity enricher) {
                data.putString("mm", "enricher");
                data.putInt("goop", enricher.goop());
                data.putInt("enriched", enricher.enriched());
                data.putInt("fe", enricher.stored());
                data.putInt("progress", enricher.progressPercent());
            } else if (be instanceof ReclamationBlockEntity reclaim) {
                data.putString("mm", "reclamation");
                data.putInt("queued", reclaim.queued());
                data.putInt("goop", reclaim.goopReady());
                data.putInt("progress", reclaim.progressPercent());
            } else if (be instanceof SynthesizerBlockEntity synth) {
                data.putString("mm", "synthesizer");
                data.putInt("fe", synth.stored());
                data.putInt("cap", SynthesizerBlockEntity.CAPACITY);
            } else if (be instanceof DeskComputerBlockEntity desk) {
                data.putString("mm", "desk");
                data.putString("owner", desk.ownerName());
            } else if (be instanceof SignalJammerBlockEntity jammer) {
                data.putString("mm", "jammer");
                data.putInt("fuel", jammer.fuel());
                data.putBoolean("running", jammer.running());
                data.putBoolean("detector", jammer.hasDetector());
            } else if (be instanceof DropBoxBlockEntity box) {
                data.putString("mm", "dropbox");
                data.putString("owner", box.ownerName());
            } else if (be instanceof ArmorStationBlockEntity station) {
                data.putString("mm", "station");
                data.putInt("tank", station.tank() / SuitPower.UNITS);
                data.putInt("cap", ArmorStationBlockEntity.TANK_CAPACITY_CHARGE);
            }
        }

        public static void writeAppetite(CompoundTag data, double appetite) {
            data.putString("mm", "appetite");
            data.putInt("pct", (int) Math.round(appetite * 100));
        }

        public static java.util.List<Component> lines(CompoundTag data) {
            java.util.List<Component> out = new java.util.ArrayList<>();
            switch (data.getString("mm")) {
                case "canister" -> out.add(Component.translatable("middlemanagement.jade.goop_of", n(data.getInt("goop")), n(data.getInt("cap"))));
                case "enricher" -> {
                    out.add(Component.translatable("middlemanagement.jade.goop", n(data.getInt("goop"))));
                    out.add(Component.translatable("middlemanagement.jade.enriched_ready", n(data.getInt("enriched"))));
                    out.add(Component.translatable("middlemanagement.jade.energy", n(data.getInt("fe")), n(GoopEnricherBlockEntity.CAPACITY)));
                    if (data.getInt("progress") > 0) out.add(Component.translatable("middlemanagement.jade.progress", data.getInt("progress")));
                }
                case "reclamation" -> {
                    out.add(Component.translatable("middlemanagement.jade.queued", n(data.getInt("queued"))));
                    out.add(Component.translatable("middlemanagement.jade.goop_ready", n(data.getInt("goop"))));
                    if (data.getInt("progress") > 0) out.add(Component.translatable("middlemanagement.jade.progress", data.getInt("progress")));
                }
                case "synthesizer" -> out.add(Component.translatable("middlemanagement.jade.energy", n(data.getInt("fe")), n(data.getInt("cap"))));
                case "desk", "dropbox" -> {
                    String owner = data.getString("owner");
                    out.add(owner.isEmpty()
                            ? Component.translatable("middlemanagement.jade.unassigned")
                            : Component.translatable("middlemanagement.jade.owner", owner));
                }
                case "jammer" -> {
                    int minutes = data.getInt("fuel") / 1200;
                    out.add(Component.translatable(data.getBoolean("running") ? "middlemanagement.jade.jamming" : "middlemanagement.jade.idle"));
                    out.add(Component.translatable("middlemanagement.jade.fuel_minutes", n(minutes)));
                    if (data.getBoolean("detector")) out.add(Component.translatable("middlemanagement.jade.detector"));
                }
                case "appetite" -> {
                    int pct = data.getInt("pct");
                    out.add(pct >= 100 ? Component.translatable("middlemanagement.jade.hungry")
                            : pct <= 0 ? Component.translatable("middlemanagement.jade.full")
                            : Component.translatable("middlemanagement.jade.appetite", pct));
                }
                case "station" -> out.add(Component.translatable("middlemanagement.jade.charge", n(data.getInt("tank")), n(data.getInt("cap"))));
                default -> {}
            }
            return out;
        }

        private static String n(int value) {
            return NumberFormat.getIntegerInstance(Locale.ROOT).format(value);
        }
    }
}
