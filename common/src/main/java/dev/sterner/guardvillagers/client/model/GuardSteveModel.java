package dev.sterner.guardvillagers.client.model;

import dev.sterner.guardvillagers.client.animation.GuardAnimationState;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;

public class GuardSteveModel extends PlayerModel<GuardEntity> {
    public GuardSteveModel(ModelPart root) {
        super(root, false);
    }

    @Override
    public void setupAnim(GuardEntity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netbipedHeadYaw, float bipedHeadPitch) {
        GuardAnimationState state = GuardAnimationState.getOrCreate(entityIn);

        if (entityIn.tickCount != state.lastAge) {
            state.updateFor(entityIn);
            state.lastAge = entityIn.tickCount;
        }

        boolean poseBlendActive = state.isDrivingPose(entityIn);

        state.clearEmoteSupplier(this);

        GuardAnimationState.resetModelDefaults(
                this.head, this.body,
                this.rightArm, this.leftArm,
                this.rightLeg, this.leftLeg,
                this.hat);

        if (poseBlendActive) {
            super.setupAnim(entityIn, limbSwing, limbSwingAmount, ageInTicks, 0.0F, 0.0F);
        } else {
            super.setupAnim(entityIn, limbSwing, limbSwingAmount, ageInTicks, netbipedHeadYaw, bipedHeadPitch);
        }
        if (entityIn.getKickTicks() > 0) {
            float f1 = 1.0F - (float) Mth.abs(10 - 2 * entityIn.getKickTicks()) / 10.0F;
            this.rightLeg.xRot = Mth.lerp(f1, this.rightLeg.xRot, -1.40F);
        }
        this.eatingAnimationRightHand(InteractionHand.MAIN_HAND, entityIn, ageInTicks);
        this.eatingAnimationLeftHand(InteractionHand.OFF_HAND, entityIn, ageInTicks);

        if (poseBlendActive) {
            state.applyToModel(this, ageInTicks - (float) entityIn.tickCount, entityIn);
        }

        this.leftSleeve.copyFrom(this.leftArm);
        this.rightSleeve.copyFrom(this.rightArm);
        this.leftPants.copyFrom(this.leftLeg);
        this.rightPants.copyFrom(this.rightLeg);
        this.jacket.copyFrom(this.body);
    }

    public static LayerDefinition createMesh() {
        MeshDefinition meshdefinition = PlayerModel.createMesh(CubeDeformation.NONE, false);
        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    public void eatingAnimationRightHand(InteractionHand hand, GuardEntity entity, float ageInTicks) {
        ItemStack itemstack = entity.getItemInHand(hand);
        boolean drinkingoreating = itemstack.getUseAnimation() == UseAnim.EAT
                || itemstack.getUseAnimation() == UseAnim.DRINK;
        if (entity.isEating() && drinkingoreating
                || entity.getUseItemRemainingTicks() > 0 && drinkingoreating && entity.getUsedItemHand() == hand) {
            this.rightArm.yRot = -0.5F;
            this.rightArm.xRot = -1.3F;
            this.rightArm.zRot = Mth.cos(ageInTicks) * 0.1F;
            this.head.xRot = Mth.cos(ageInTicks) * 0.2F;
            this.head.yRot = 0.0F;
            this.hat.copyFrom(head);
        }
    }

    public void eatingAnimationLeftHand(InteractionHand hand, GuardEntity entity, float ageInTicks) {
        ItemStack itemstack = entity.getItemInHand(hand);
        boolean drinkingoreating = itemstack.getUseAnimation() == UseAnim.EAT
                || itemstack.getUseAnimation() == UseAnim.DRINK;
        if (entity.isEating() && drinkingoreating
                || entity.getUseItemRemainingTicks() > 0 && drinkingoreating && entity.getUsedItemHand() == hand) {
            this.leftArm.yRot = 0.5F;
            this.leftArm.xRot = -1.3F;
            this.leftArm.zRot = Mth.cos(ageInTicks) * 0.1F;
            this.head.xRot = Mth.cos(ageInTicks) * 0.2F;
            this.head.yRot = 0.0F;
            this.hat.copyFrom(head);
        }
    }
}