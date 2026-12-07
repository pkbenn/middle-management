package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.office.CoworkerEntity;
import com.middlemanagement.office.CoworkerService;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Coworkers: the player model in office clothes, eight looks, each with a returned version (after the stalemate)
 * whose eyes have gone pale. Sitting coworkers use the riding pose, so they sit on the chair.
 */
public class CoworkerRenderer extends HumanoidMobRenderer<CoworkerEntity, HumanoidModel<CoworkerEntity>> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[CoworkerService.SKINS];
    private static final ResourceLocation[] RETURNED = new ResourceLocation[CoworkerService.SKINS];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/coworker_" + i + ".png");
            RETURNED[i] = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/coworker_" + i + "_returned.png");
        }
    }

    public CoworkerRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)) {
            @Override
            public void setupAnim(CoworkerEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
                riding = entity.sitting();
                super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            }
        }, 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(CoworkerEntity entity) {
        return (entity.returned() ? RETURNED : TEXTURES)[entity.skin()];
    }
}
