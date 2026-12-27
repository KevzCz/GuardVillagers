package dev.sterner.guardvillagers.compat.irons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.redspace.ironsspellbooks.render.GlowingEyesLayer;
import io.redspace.ironsspellbooks.render.GlowingEyesLayer.EyeType;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;

final class GuardGlowingEyesLayer extends RenderLayer<GuardEntity, HumanoidModel<GuardEntity>> {

    private static final String HEAD = "head";
    private static final float ABOVE_SKIN = 1.005F;

    private final ModelPart face;

    GuardGlowingEyesLayer(RenderLayerParent<GuardEntity, HumanoidModel<GuardEntity>> renderer, EntityModelSet models) {
        super(renderer);
        this.face = models.bakeLayer(ModelLayers.PLAYER).getChild(HEAD);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, GuardEntity guard, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float headYaw, float headPitch) {
        EyeType eyes = GlowingEyesLayer.getEyeType(guard);
        if (eyes == EyeType.None) {
            return;
        }
        face.copyFrom(getParentModel().head);
        float scale = GlowingEyesLayer.getEyeScale(guard) * ABOVE_SKIN;
        face.xScale *= scale;
        face.yScale *= scale;
        face.zScale *= scale;
        face.render(poseStack, buffers.getBuffer(GlowingEyesLayer.EYES), LightTexture.FULL_BLOCK, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.colorFromFloat(1.0F, eyes.r, eyes.g, eyes.b));
    }
}
