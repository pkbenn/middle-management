package com.middlemanagement.client;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.gear.Badge;
import com.middlemanagement.gear.GearItems;
import com.middlemanagement.gear.Wearables;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Shows what a player wears in curio slots on their body: the Deflector Belt round the waist (the Pedometer clipped to
 * it) and badge pins on the chest (ID Badge, Community Liaison Pin, Dosimeter, Hazmat). Follows the body's pose.
 */
public class WornGearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "worn_gear"), "main");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "textures/entity/worn_gear.png");

    private final ModelPart belt, buckle, pedometer, idBadge, liaison, dosimeter, hazmat;

    public WornGearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, ModelPart root) {
        super(parent);
        belt = root.getChild("belt");
        buckle = root.getChild("buckle");
        pedometer = root.getChild("pedometer");
        idBadge = root.getChild("id_badge");
        liaison = root.getChild("liaison");
        dosimeter = root.getChild("dosimeter");
        hazmat = root.getChild("hazmat");
    }

    /** Body space: the torso is the box (-4, 0, -2) to (4, 12, 2); the front is -z. */
    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p = mesh.getRoot();
        p.addOrReplaceChild("belt", CubeListBuilder.create().texOffs(0, 0).addBox(-4, 9.5F, -2, 8, 2, 4, new CubeDeformation(0.35F)), PartPose.ZERO);
        p.addOrReplaceChild("buckle", CubeListBuilder.create().texOffs(0, 8).addBox(-1.5F, 9.25F, -2.75F, 3, 2.5F, 1), PartPose.ZERO);
        p.addOrReplaceChild("pedometer", CubeListBuilder.create().texOffs(10, 8).addBox(2.5F, 9.25F, -2.75F, 1.5F, 2, 1), PartPose.ZERO);
        p.addOrReplaceChild("id_badge", CubeListBuilder.create().texOffs(0, 12).addBox(-3.5F, 2.5F, -2.4F, 2, 2.5F, 0.4F), PartPose.ZERO);
        p.addOrReplaceChild("liaison", CubeListBuilder.create().texOffs(6, 12).addBox(1.75F, 2.25F, -2.4F, 1.25F, 1.25F, 0.4F), PartPose.ZERO);
        p.addOrReplaceChild("dosimeter", CubeListBuilder.create().texOffs(12, 12).addBox(1.75F, 4.25F, -2.4F, 1.5F, 1.5F, 0.4F), PartPose.ZERO);
        p.addOrReplaceChild("hazmat", CubeListBuilder.create().texOffs(18, 12).addBox(-3.5F, 5.5F, -2.4F, 1.5F, 1.5F, 0.4F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isInvisible()) return;
        List<ItemStack> worn = Wearables.curios(player);
        if (worn.isEmpty()) return;
        boolean deflector = has(worn, GearItems.DEFLECTOR_BELT.get()), pedo = has(worn, GearItems.badge(Badge.PEDOMETER));
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        if (deflector || pedo) belt.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        if (deflector) buckle.render(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY);   // the emitter glows
        if (pedo) pedometer.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        if (has(worn, GearItems.badge(Badge.ID_BADGE))) idBadge.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        if (has(worn, GearItems.badge(Badge.COMMUNITY_LIAISON_PIN))) liaison.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        if (has(worn, GearItems.badge(Badge.DOSIMETER_BADGE))) dosimeter.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        if (has(worn, GearItems.badge(Badge.HAZMAT_BADGE))) hazmat.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static boolean has(List<ItemStack> worn, net.minecraft.world.item.Item item) {
        for (ItemStack s : worn) if (s.is(item)) return true;
        return false;
    }
}
