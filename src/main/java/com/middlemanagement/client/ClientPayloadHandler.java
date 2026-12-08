package com.middlemanagement.client;

import com.middlemanagement.client.screen.DeskScreen;
import com.middlemanagement.client.screen.HiringScreen;
import com.middlemanagement.network.CareerSyncPayload;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.network.ValuesSyncPayload;
import net.minecraft.client.Minecraft;

/** Client-side packet handling. Only ever loaded on the client. */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {}

    public static void careerSync(CareerSyncPayload payload) {
        ClientCareer.update(payload.data());
    }

    public static void valuesSync(ValuesSyncPayload payload) {
        ClientValues.update(payload.values(), payload.samples());
        com.middlemanagement.economy.Requisitions.load(payload.requisitions());
    }

    public static void openScreen(OpenScreenPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        switch (payload.screen()) {
            case OpenScreenPayload.HIRING -> mc.setScreen(new HiringScreen(payload.pos()));
            case OpenScreenPayload.DESK -> mc.setScreen(new DeskScreen(payload.pos(), false));
            case OpenScreenPayload.PAGER -> mc.setScreen(new DeskScreen(payload.pos(), true));
            case OpenScreenPayload.SYNTH -> mc.setScreen(new com.middlemanagement.client.screen.SynthScreen(payload.pos()));
            case OpenScreenPayload.POCKET -> mc.setScreen(new DeskScreen(payload.pos(), true, false, true));
            case OpenScreenPayload.CHUTE -> mc.setScreen(new DeskScreen(payload.pos(), true, true));
            case OpenScreenPayload.FUEL -> mc.setScreen(new com.middlemanagement.client.screen.FuelTankScreen(payload.pos().getX()));
            case OpenScreenPayload.MAYOR -> mc.setScreen(new com.middlemanagement.client.screen.MayorScreen(payload.pos().getX()));
            case OpenScreenPayload.TERRITORY -> mc.setScreen(new com.middlemanagement.client.screen.TerritoryScreen(payload.pos()));
            case OpenScreenPayload.VENDING -> mc.setScreen(new com.middlemanagement.client.screen.VendingScreen(payload.pos()));
            case OpenScreenPayload.TRANSIT -> mc.setScreen(new com.middlemanagement.client.screen.TransitScreen(payload.pos()));
            case OpenScreenPayload.REASSEMBLER -> mc.setScreen(new com.middlemanagement.client.screen.ReassemblerScreen());
            case OpenScreenPayload.ACCESS -> mc.setScreen(new com.middlemanagement.client.screen.AccessScreen(payload.pos()));
            case OpenScreenPayload.STATIC -> mc.setScreen(new com.middlemanagement.client.screen.StaticScreen(payload.pos().getX()));
            case OpenScreenPayload.HANDBOOK -> mc.setScreen(com.middlemanagement.client.screen.HandbookBook.screen());
            case OpenScreenPayload.RESEARCH -> mc.setScreen(new com.middlemanagement.client.screen.ResearchScreen(payload.pos().getX()));
            case OpenScreenPayload.REQUISITION -> mc.setScreen(new DeskScreen(payload.pos(), false).requisitions());
            case OpenScreenPayload.NOTICE_BOARD -> mc.setScreen(new com.middlemanagement.client.screen.NoticeBoardScreen(payload.pos()));
            default -> { }
        }
    }
}
