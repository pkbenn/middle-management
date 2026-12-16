package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * The Deflector Belt's flash, after the shields in Dune: for a moment after it stops something, the wearer is wrapped
 * in a flickering blue shell of horizontal bands, and if it's you, the edges of your screen shimmer blue.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID, value = Dist.CLIENT)
public final class ShieldEffects {
    public static final int TICKS = 12;
    private static final Map<Integer, Long> HITS = new HashMap<>();

    private ShieldEffects() {}

    public static void hit(int entityId) {
        var level = Minecraft.getInstance().level;
        if (level != null) HITS.put(entityId, level.getGameTime());
    }

    /** 1 just after a hit, fading to 0; 0 when there's no recent hit. */
    private static float strength(int entityId, float partialTick) {
        var level = Minecraft.getInstance().level;
        Long at = HITS.get(entityId);
        if (level == null || at == null) return 0;
        float age = level.getGameTime() - at + partialTick;
        if (age > TICKS || age < 0) {
            if (age > TICKS) HITS.remove(entityId);
            return 0;
        }
        return 1 - age / TICKS;
    }

    @SubscribeEvent
    static void onRenderLiving(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        float s = strength(entity.getId(), event.getPartialTick());
        if (s <= 0) return;
        PoseStack pose = event.getPoseStack();
        VertexConsumer buf = event.getMultiBufferSource().getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        float w = entity.getBbWidth() * 0.5F + 0.25F;
        float h = entity.getBbHeight() + 0.2F;
        int bands = 10;
        long seed = entity.level().getGameTime() * 31 + entity.getId();
        for (int i = 0; i < bands; i++) {
            float y0 = -0.1F + h * i / bands, y1 = -0.1F + h * (i + 1) / bands;
            // Every other band brighter, with a random flicker, so it reads as a shimmering field rather than a box.
            float flicker = 0.55F + 0.45F * (float) Math.abs(Math.sin(seed * 0.7 + i * 1.9));
            int a = (int) (s * flicker * (i % 2 == 0 ? 110 : 55));
            quadRing(buf, m, w, y0, y1, 90, 170, 255, a);
        }
    }

    private static void quadRing(VertexConsumer buf, Matrix4f m, float w, float y0, float y1, int r, int g, int b, int a) {
        float[][] corners = {{-w, -w}, {w, -w}, {w, w}, {-w, w}};
        for (int i = 0; i < 4; i++) {
            float[] p = corners[i], q = corners[(i + 1) % 4];
            buf.addVertex(m, p[0], y0, p[1]).setColor(r, g, b, a);
            buf.addVertex(m, q[0], y0, q[1]).setColor(r, g, b, a);
            buf.addVertex(m, q[0], y1, q[1]).setColor(r, g, b, a);
            buf.addVertex(m, p[0], y1, p[1]).setColor(r, g, b, a);
        }
    }

    @SubscribeEvent
    static void onRenderGui(RenderGuiEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        float s = strength(player.getId(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (s <= 0) return;
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        int edge = Math.max(12, w / 8);
        int a = (int) (s * 120);
        int blue = (a << 24) | 0x5AAAFF;
        int clear = 0x005AAAFF;
        g.fillGradient(0, 0, w, edge, blue, clear);
        g.fillGradient(0, h - edge, w, h, clear, blue);
        for (int x = 0; x < edge; x += 2) {
            int col = ((int) (a * (1 - (float) x / edge)) << 24) | 0x5AAAFF;
            g.fill(x, 0, x + 2, h, col);
            g.fill(w - x - 2, 0, w - x, h, col);
        }
        long t = player.level().getGameTime();
        for (int y = (int) (t * 7 % 6); y < h; y += 6) {
            g.fill(0, y, w, y + 1, ((int) (s * 28) << 24) | 0x9FD4FF);   // shimmering scan bands
        }
    }
}
