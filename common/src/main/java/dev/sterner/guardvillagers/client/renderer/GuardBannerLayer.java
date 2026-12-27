package dev.sterner.guardvillagers.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.GuardVillagersConfig.BannerPosition;
import dev.sterner.guardvillagers.client.animation.GuardAnimationState;
import dev.sterner.guardvillagers.client.model.GuardBannerMountModel;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;

public class GuardBannerLayer extends RenderLayer<GuardEntity, HumanoidModel<GuardEntity>> {
    private static final float BANNER_SCALE = 0.75F;
    private static final float POLE_FOOT_OFFSET = 0.5F;

    private final GuardBannerMountModel mount;
    private final ItemInHandRenderer itemRenderer;

    public GuardBannerLayer(RenderLayerParent<GuardEntity, HumanoidModel<GuardEntity>> parent, GuardBannerMountModel mount, ItemInHandRenderer itemRenderer) {
        super(parent);
        this.mount = mount;
        this.itemRenderer = itemRenderer;
    }

    @Override
    public void render(PoseStack matrices, MultiBufferSource buffers, int light, GuardEntity guard, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float headYaw, float headPitch) {
        BannerPosition position = GuardVillagersConfig.bannerPosition;
        if (!GuardBannerMountModel.isWorn(guard, position)) {
            return;
        }
        boolean onHead = position == BannerPosition.HEAD;
        boolean armored = !guard.getItemBySlot(onHead ? EquipmentSlot.HEAD : EquipmentSlot.CHEST).isEmpty();
        GuardAnimationState state = GuardAnimationState.getOrCreate(guard);
        matrices.pushPose();
        if (onHead) {
            if (state.isDrivingPose(guard)) {
                GuardAnimationState.applyBodyBend(matrices, state.applier);
            }
            this.getParentModel().head.translateAndRotate(matrices);
        } else {
            this.getParentModel().body.translateAndRotate(matrices);
            if (state.isDrivingPose(guard)) {
                GuardAnimationState.applyTorsoBend(matrices, state.applier);
            }
        }
        this.mount.render(matrices, buffers.getBuffer(RenderType.entityCutoutNoCull(GuardBannerMountModel.TEXTURE)), light, position, armored);
        this.mount.moveToPoleFoot(matrices, position, armored);
        matrices.scale(BANNER_SCALE, BANNER_SCALE, BANNER_SCALE);
        matrices.translate(0.0F, POLE_FOOT_OFFSET, 0.0F);
        this.itemRenderer.renderItem(guard, guard.getWornBanner(), ItemDisplayContext.NONE, false, matrices, buffers, light);
        matrices.popPose();
    }
}
