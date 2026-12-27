package dev.sterner.guardvillagers.compat.irons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sterner.guardvillagers.GuardVillagersClient;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;

final class GuardEnergyLayer extends RenderLayer<GuardEntity, HumanoidModel<GuardEntity>> {

    private static final float SCROLL_SPEED_X = 0.02F;
    private static final float SCROLL_SPEED_Y = 0.01F;
    private static final float BRIGHTNESS = 0.8F;
    private static final int COLOR = FastColor.ARGB32.colorFromFloat(1.0F, BRIGHTNESS, BRIGHTNESS, BRIGHTNESS);

    private final HumanoidModel<GuardEntity> shell;
    private final ResourceLocation texture;
    private final Holder<MobEffect> effect;

    GuardEnergyLayer(RenderLayerParent<GuardEntity, HumanoidModel<GuardEntity>> renderer, EntityModelSet models,
                     ResourceLocation texture, Holder<MobEffect> effect) {
        super(renderer);
        this.shell = new HumanoidModel<>(models.bakeLayer(GuardVillagersConfig.useSteveModel
                ? GuardVillagersClient.GUARD_STEVE_OVERLAY : GuardVillagersClient.GUARD_OVERLAY));
        this.texture = texture;
        this.effect = effect;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, GuardEntity guard, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float headYaw, float headPitch) {
        if (!guard.hasEffect(effect)) {
            return;
        }
        getParentModel().copyPropertiesTo(shell);
        shell.renderToBuffer(poseStack, buffers.getBuffer(RenderType.energySwirl(texture,
                Mth.frac(ageInTicks * SCROLL_SPEED_X), Mth.frac(ageInTicks * SCROLL_SPEED_Y))), light, OverlayTexture.NO_OVERLAY, COLOR);
    }
}
