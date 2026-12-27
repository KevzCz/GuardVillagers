package dev.sterner.guardvillagers.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.sterner.guardvillagers.client.animation.GuardAnimationState;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class GuardHeldItemFeatureRenderer extends ItemInHandLayer<GuardEntity, HumanoidModel<GuardEntity>> {
    private static final float ITEM_PITCH = -90.0F;
    private static final float ITEM_YAW = 180.0F;
    private static final float ITEM_SIDE = 1.0F / 16.0F;
    private static final float ITEM_LIFT = 0.125F;
    private static final float ITEM_FORWARD = -0.625F;

    private final ItemInHandRenderer heldItemRenderer;

    public GuardHeldItemFeatureRenderer(RenderLayerParent<GuardEntity, HumanoidModel<GuardEntity>> context, ItemInHandRenderer heldItemRenderer) {
        super(context, heldItemRenderer);
        this.heldItemRenderer = heldItemRenderer;
    }

    @Override
    protected void renderArmWithItem(LivingEntity entity, ItemStack stack, ItemDisplayContext transformationMode, HumanoidArm arm, PoseStack matrices, MultiBufferSource vertexConsumers, int light) {
        if (stack.isEmpty() || !(entity instanceof GuardEntity guard)) {
            super.renderArmWithItem(entity, stack, transformationMode, arm, matrices, vertexConsumers, light);
            return;
        }
        GuardAnimationState state = GuardAnimationState.getOrCreate(guard);
        if (!state.isDrivingPose(guard)) {
            super.renderArmWithItem(entity, stack, transformationMode, arm, matrices, vertexConsumers, light);
            return;
        }
        boolean left = arm == HumanoidArm.LEFT;
        matrices.pushPose();
        this.getParentModel().translateToHand(arm, matrices);
        GuardAnimationState.applyHeldItemBend(matrices, state.applier, arm);
        matrices.mulPose(Axis.XP.rotationDegrees(ITEM_PITCH));
        matrices.mulPose(Axis.YP.rotationDegrees(ITEM_YAW));
        matrices.translate(left ? -ITEM_SIDE : ITEM_SIDE, ITEM_LIFT, ITEM_FORWARD);
        GuardAnimationState.applyHeldItemTransform(matrices, state.applier, arm);
        this.heldItemRenderer.renderItem(entity, stack, transformationMode, left, matrices, vertexConsumers, light);
        matrices.popPose();
    }
}
