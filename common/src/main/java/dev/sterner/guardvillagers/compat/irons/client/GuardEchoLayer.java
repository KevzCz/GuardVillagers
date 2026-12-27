package dev.sterner.guardvillagers.compat.irons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.redspace.ironsspellbooks.effect.EchoingStrikesData;
import io.redspace.ironsspellbooks.render.RenderHelper;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class GuardEchoLayer extends RenderLayer<GuardEntity, HumanoidModel<GuardEntity>> {

    private static final float FADE_TICKS = 20.0F;
    private static final float SWAY_SPEED = 2.0F;
    private static final float SWAY_WIDTH = 0.75F;
    private static final float GROWTH = 1.01F;
    private static final int COLOR = 0xFC50F7;

    GuardEchoLayer(RenderLayerParent<GuardEntity, HumanoidModel<GuardEntity>> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, GuardEntity guard, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float headYaw, float headPitch) {
        float strength = strength(guard);
        if (strength <= 0.0F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(Mth.sin(ageInTicks * SWAY_SPEED) * SWAY_WIDTH * strength, 0.0F, 0.0F);
        poseStack.scale(GROWTH, GROWTH, GROWTH);
        getParentModel().renderToBuffer(poseStack, buffers.getBuffer(RenderHelper.CustomerRenderType.magic(getTextureLocation(guard))),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, fade(strength));
        poseStack.popPose();
    }

    private static float strength(GuardEntity guard) {
        return EchoingStrikesData.has(guard)
                ? Mth.clamp((EchoingStrikesData.get(guard).vfxTimestamp - guard.tickCount) / FADE_TICKS, 0.0F, 1.0F)
                : 0.0F;
    }

    private static int fade(float strength) {
        int level = FastColor.as8BitChannel(strength);
        return FastColor.ARGB32.multiply(FastColor.ARGB32.opaque(COLOR), FastColor.ARGB32.color(level, level, level, level));
    }
}
