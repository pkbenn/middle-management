package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.life.LostInternEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Lost Interns wear the coworkers' office clothes. */
public class LostInternRenderer extends HumanoidMobRenderer<LostInternEntity, HumanoidModel<LostInternEntity>> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[LostInternEntity.VARIANTS];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/coworker_" + i + ".png");
        }
    }

    public LostInternRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(LostInternEntity entity) {
        return TEXTURES[Math.floorMod(entity.variant(), TEXTURES.length)];
    }
}
