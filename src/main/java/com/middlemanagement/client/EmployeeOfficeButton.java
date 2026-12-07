package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.network.AskOfficePayload;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Adds a "Where's your office?" button above a company employee's trade screen. The employee answers in chat with the
 * branch's coordinates, distance and direction. An employee's trade screen is recognised by its title, which is the
 * employee's name tag ("Dale, Surveying").
 */
@EventBusSubscriber(modid = MiddleManagement.MODID, value = Dist.CLIENT)
public final class EmployeeOfficeButton {
    private EmployeeOfficeButton() {}

    /** The merchant screen's size in vanilla. */
    private static final int IMAGE_WIDTH = 276;
    private static final int IMAGE_HEIGHT = 166;
    private static final int BUTTON_WIDTH = 120;

    @SubscribeEvent
    static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof MerchantScreen screen) || !isEmployee(screen.getTitle())) return;
        int left = (screen.width - IMAGE_WIDTH) / 2;
        int top = (screen.height - IMAGE_HEIGHT) / 2;
        int x = left + IMAGE_WIDTH - BUTTON_WIDTH;
        int y = top >= 24 ? top - 22 : top + IMAGE_HEIGHT + 2;
        event.addListener(Button.builder(Component.translatable("middlemanagement.employee.ask_office"),
                        b -> PacketDistributor.sendToServer(AskOfficePayload.INSTANCE))
                .bounds(x, y, BUTTON_WIDTH, 20)
                .build());
    }

    static boolean isEmployee(Component title) {
        return title.getContents() instanceof TranslatableContents tc && tc.getKey().equals("middlemanagement.employee.name");
    }
}
