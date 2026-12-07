package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Data attached to game objects. "Attachments" are NeoForge's way to store extra data on a player. */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MiddleManagement.MODID);

    /** The player's career. copyOnDeath keeps it when they respawn. */
    public static final Supplier<AttachmentType<CareerData>> CAREER = ATTACHMENTS.register("career",
            () -> AttachmentType.serializable(CareerData::new).copyOnDeath().build());

    /** The player's filing drawer (see Office Filing Cabinet). Kept through death. */
    public static final Supplier<AttachmentType<com.middlemanagement.keycard.FilingCabinetData>> FILING_CABINET = ATTACHMENTS.register("filing_cabinet",
            () -> AttachmentType.serializable(com.middlemanagement.keycard.FilingCabinetData::new).copyOnDeath().build());

    private ModAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }
}
