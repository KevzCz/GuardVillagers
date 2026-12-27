package dev.sterner.guardvillagers.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersClient;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.client.animation.GuardAnimationState;
import dev.sterner.guardvillagers.client.model.GuardArmorModel;
import dev.sterner.guardvillagers.client.model.GuardBannerMountModel;
import dev.sterner.guardvillagers.client.model.GuardBannerMountModel.HeadShape;
import dev.sterner.guardvillagers.client.model.GuardSteveModel;
import dev.sterner.guardvillagers.client.model.GuardVillagerModel;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import org.jetbrains.annotations.Nullable;

public class GuardRenderer extends HumanoidMobRenderer<GuardEntity, HumanoidModel<GuardEntity>> {

    private final HumanoidModel<GuardEntity> steve;
    private final HumanoidModel<GuardEntity> normal = this.getModel();

    public GuardRenderer(EntityRendererProvider.Context context) {
        super(context, new GuardVillagerModel(context.bakeLayer(GuardVillagersClient.GUARD)), 0.5F);
        this.steve = new GuardSteveModel(context.bakeLayer(GuardVillagersClient.GUARD_STEVE));
        if (GuardVillagersConfig.useSteveModel)
            this.model = steve;
        else
            this.model = normal;
        this.layers.replaceAll(feature -> feature instanceof ItemInHandLayer<?, ?>
                ? new GuardHeldItemFeatureRenderer(this, context.getItemInHandRenderer())
                : feature);
        this.addLayer(new HumanoidArmorLayer<>(this, !GuardVillagersConfig.useSteveModel ?
                new GuardArmorModel(context.bakeLayer(GuardVillagersClient.GUARD_ARMOR_INNER)) : new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), !GuardVillagersConfig.useSteveModel ?
                new GuardArmorModel(context.bakeLayer(GuardVillagersClient.GUARD_ARMOR_OUTER)) : new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        GuardBannerMountModel bannerMount = GuardVillagersConfig.useSteveModel
                ? new GuardBannerMountModel(context.bakeLayer(GuardVillagersClient.GUARD_STEVE_BANNER_MOUNT), HeadShape.PLAYER)
                : new GuardBannerMountModel(context.bakeLayer(GuardVillagersClient.GUARD_BANNER_MOUNT), HeadShape.GUARD);
        this.addLayer(new GuardBannerLayer(this, bannerMount, context.getItemInHandRenderer()));
        GuardVillagersClient.layerFactories().forEach(factory -> this.addLayer(factory.create(this, context.getModelSet())));
    }

    @Override
    protected boolean shouldShowName(GuardEntity entity) {
        return !entity.isRenderingGuiPreview && super.shouldShowName(entity);
    }

    @Override
    public void render(GuardEntity entityIn, float entityYaw, float partialTicks, PoseStack matrixStackIn, MultiBufferSource bufferIn, int packedLightIn) {
        if (entityIn.isBeingViewedInGui && !entityIn.isRenderingGuiPreview) return;
        this.setModelVisibilities(entityIn);

        
        float spin = entityIn.getCastAnimationSpin();
        if (spin != 0f && entityIn.isCastingSpell()) {
            long worldTime = entityIn.level().getGameTime();
            int ticks = (int) Math.max(worldTime - entityIn.getCastStartedAt(), 0L);
            float channelInterval = entityIn.getCastChannelInterval();

            if (channelInterval > 0) {
                float turn = spin / (channelInterval / 20f);
                float degrees = turn * ticks + partialTicks * turn;
                matrixStackIn.mulPose(Axis.YP.rotationDegrees(degrees));
            }
        }

        super.render(entityIn, entityYaw, partialTicks, matrixStackIn, bufferIn, packedLightIn);
    }

    private void setModelVisibilities(GuardEntity entityIn) {
        HumanoidModel<GuardEntity> guardmodel = this.getModel();
        ItemStack itemstack = entityIn.getMainHandItem();
        ItemStack itemstack1 = entityIn.getOffhandItem();
        guardmodel.setAllVisible(true);
        HumanoidModel.ArmPose bipedmodel$armpose = this.getArmPose(entityIn, itemstack, itemstack1,
                InteractionHand.MAIN_HAND);
        HumanoidModel.ArmPose bipedmodel$armpose1 = this.getArmPose(entityIn, itemstack, itemstack1,
                InteractionHand.OFF_HAND);
        guardmodel.crouching = entityIn.isShiftKeyDown();

        
        guardmodel.rightArmPose = bipedmodel$armpose;
        guardmodel.leftArmPose = bipedmodel$armpose1;

        GuardAnimationState animState = GuardAnimationState.getOrCreate(entityIn);
        if (animState.isDrivingPose(entityIn) && !isDrawingBow(entityIn)) {
            guardmodel.rightArmPose = HumanoidModel.ArmPose.ITEM;
            guardmodel.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        }
    }

    private static boolean isDrawingBow(GuardEntity entity) {
        if (entity.getUseItemRemainingTicks() <= 0) {
            return false;
        }
        return entity.getMainHandItem().getUseAnimation() == UseAnim.BOW;
    }

    private HumanoidModel.ArmPose getArmPose(GuardEntity entityIn, ItemStack itemStackMain, ItemStack itemStackOff, InteractionHand handIn) {
        HumanoidModel.ArmPose bipedmodel$armpose = HumanoidModel.ArmPose.EMPTY;
        ItemStack itemstack = handIn == InteractionHand.MAIN_HAND ? itemStackMain : itemStackOff;
        if (!itemstack.isEmpty()) {
            bipedmodel$armpose = HumanoidModel.ArmPose.ITEM;
            if (entityIn.getUseItemRemainingTicks() > 0) {
                UseAnim useaction = itemstack.getUseAnimation();
                switch (useaction) {
                    case BLOCK:
                        bipedmodel$armpose = HumanoidModel.ArmPose.BLOCK;
                        break;
                    case BOW:
                        bipedmodel$armpose = HumanoidModel.ArmPose.BOW_AND_ARROW;
                        break;
                    case SPEAR:
                        bipedmodel$armpose = HumanoidModel.ArmPose.THROW_SPEAR;
                        break;
                    case CROSSBOW:
                        if (handIn == entityIn.getUsedItemHand()) {
                            bipedmodel$armpose = HumanoidModel.ArmPose.CROSSBOW_CHARGE;
                        }
                        break;
                    default:
                        bipedmodel$armpose = entityIn.isCastingSpell() && handIn == InteractionHand.MAIN_HAND
                                ? HumanoidModel.ArmPose.EMPTY
                                : HumanoidModel.ArmPose.ITEM;
                        break;
                }
            } else if (entityIn.isCastingSpell() && handIn == InteractionHand.MAIN_HAND) {
                bipedmodel$armpose = HumanoidModel.ArmPose.EMPTY;
            } else {
                boolean flag1 = GuardItemTags.isCrossbowLikeWeapon(itemStackMain);
                boolean flag2 = GuardItemTags.isCrossbowLikeWeapon(itemStackOff);
                if (flag1 && entityIn.isAggressive()) {
                    bipedmodel$armpose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
                }

                if (flag2 && itemStackMain.getItem().getUseAnimation(itemStackMain) == UseAnim.NONE
                        && entityIn.isAggressive()) {
                    bipedmodel$armpose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
                }
            }
        }
        return bipedmodel$armpose;
    }

    @Override
    protected void scale(GuardEntity entitylivingbaseIn, PoseStack matrixStackIn, float partialTickTime) {
        matrixStackIn.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    protected void setupRotations(GuardEntity entity, PoseStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
        super.setupRotations(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
        GuardAnimationState state = GuardAnimationState.getOrCreate(entity);
        if (state.isDrivingPose(entity)) {
            state.applier.setTickDelta(tickDelta);
            GuardAnimationState.applyBodyTransforms(matrices, state.applier);
        }
    }

    @Nullable
    @Override
    public ResourceLocation getTextureLocation(GuardEntity entity) {
        return !GuardVillagersConfig.useSteveModel
                ? GuardVillagers.id(
                "textures/entity/guard/guard_" + entity.getGuardVariant() + ".png")
                : GuardVillagers.id(
                "textures/entity/guard/guard_steve_" + entity.getGuardVariant() + ".png");
    }
}