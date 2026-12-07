package com.middlemanagement.client;

import com.middlemanagement.gear.GearItems;
import com.middlemanagement.npc.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The guard's body. A guard with a rifle or a crossbow holds it with both hands: at low ready (muzzle down, across the
 * body) while standing post, shouldered and aimed where it's looking while it has a target.
 */
public class GuardModel extends HumanoidModel<GuardEntity> {
    public GuardModel(ModelPart root) {
        super(root);
    }

    static boolean longGun(ItemStack stack) {
        return stack.is(GearItems.ALLOY_RIFLE.get()) || stack.is(Items.CROSSBOW);
    }

    @Override
    public void prepareMobModel(GuardEntity guard, float limbSwing, float limbSwingAmount, float partialTick) {
        // One model is shared by every guard, so the poses are set fresh for each one.
        boolean gun = longGun(guard.getMainHandItem());
        boolean right = guard.getMainArm() == HumanoidArm.RIGHT;
        ArmPose main = gun ? ArmPose.CROSSBOW_HOLD : (guard.getMainHandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM);
        ArmPose off = guard.getOffhandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM;
        rightArmPose = right ? main : off;
        leftArmPose = right ? off : main;
        super.prepareMobModel(guard, limbSwing, limbSwingAmount, partialTick);
    }

    @Override
    public void setupAnim(GuardEntity guard, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(guard, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (!longGun(guard.getMainHandItem()) || guard.isAggressive()) return;
        // Low ready: both hands on the gun, muzzle down and a little across the body, steady whatever the head does.
        boolean right = guard.getMainArm() == HumanoidArm.RIGHT;
        ModelPart main = right ? rightArm : leftArm;
        ModelPart off = right ? leftArm : rightArm;
        float side = right ? 1.0F : -1.0F;
        main.xRot = -0.78F;
        main.yRot = -0.42F * side;
        main.zRot = 0.0F;
        off.xRot = -0.98F;
        off.yRot = 0.62F * side;
        off.zRot = 0.0F;
        if (crouching) {
            main.xRot += 0.4F;
            off.xRot += 0.4F;
        }
    }
}
