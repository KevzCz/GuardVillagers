package dev.sterner.guardvillagers.compat.irons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sterner.guardvillagers.GuardVillagersConfig.BannerPosition;
import dev.sterner.guardvillagers.client.model.GuardBannerMountModel;
import dev.sterner.guardvillagers.client.model.GuardVillagerModel;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.redspace.ironsspellbooks.render.ArmorCapeLayer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

final class GuardCapeLayer extends RenderLayer<GuardEntity, HumanoidModel<GuardEntity>> {

    private final ArmorCapeLayer cape;

    @SuppressWarnings({"unchecked", "rawtypes"})
    GuardCapeLayer(RenderLayerParent<GuardEntity, HumanoidModel<GuardEntity>> renderer) {
        super(renderer);
        this.cape = new ArmorCapeLayer((RenderLayerParent) renderer);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, GuardEntity guard, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float headYaw, float headPitch) {
        if (!isBackTaken(guard)) {
            cape.render(poseStack, buffers, light, guard, limbSwing, limbSwingAmount, partialTick, ageInTicks, headYaw, headPitch);
        }
    }

    private boolean isBackTaken(GuardEntity guard) {
        return GuardBannerMountModel.isWorn(guard, BannerPosition.BACK)
                || getParentModel() instanceof GuardVillagerModel model && model.quiver.visible;
    }
}
