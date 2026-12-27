package dev.sterner.guardvillagers.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.GuardVillagersConfig.BannerPosition;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class GuardBannerMountModel {
    public static final ResourceLocation TEXTURE = GuardVillagers.id("textures/entity/guard/banner_mount.png");

    private static final int TEXTURE_SIZE = 64;
    private static final float PIXEL = 1.0F / 16.0F;
    private static final String BACK = "back";
    private static final String ARMORED_BACK = "armored_back";
    private static final String HEAD = "head";
    private static final String ARMORED_HEAD = "armored_head";
    private static final float STRAP_GAP = 0.6F;
    private static final float ARMORED_STRAP_GAP = 1.1F;
    private static final float BACK_SURFACE = 2.0F;
    private static final float POLE_FOOT_Y = 10.5F;
    private static final float POLE_FOOT_DEPTH = 1.5F;
    private static final float POLE_TILT = -18.0F;
    private static final float HEAD_SOCKET_LIFT = 2.8F;
    private static final float HEAD_POLE_LIFT = 0.5F;
    private static final float HALF_TURN = 180.0F;

    public enum HeadShape {
        GUARD(10.0F, 16),
        PLAYER(8.0F, 34);

        private final float height;
        private final int strapTextureY;

        HeadShape(float height, int strapTextureY) {
            this.height = height;
            this.strapTextureY = strapTextureY;
        }

        public float height() {
            return this.height;
        }
    }

    private final HeadShape headShape;
    private final ModelPart back;
    private final ModelPart armoredBack;
    private final ModelPart head;
    private final ModelPart armoredHead;

    public GuardBannerMountModel(ModelPart root, HeadShape headShape) {
        this.headShape = headShape;
        this.back = root.getChild(BACK);
        this.armoredBack = root.getChild(ARMORED_BACK);
        this.head = root.getChild(HEAD);
        this.armoredHead = root.getChild(ARMORED_HEAD);
    }

    public static LayerDefinition createLayer(HeadShape headShape) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild(BACK, backMount(STRAP_GAP), PartPose.ZERO);
        root.addOrReplaceChild(ARMORED_BACK, backMount(ARMORED_STRAP_GAP), PartPose.ZERO);
        root.addOrReplaceChild(HEAD, headMount(headShape, STRAP_GAP), PartPose.ZERO);
        root.addOrReplaceChild(ARMORED_HEAD, headMount(headShape, ARMORED_STRAP_GAP), PartPose.ZERO);
        return LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE);
    }

    private static CubeListBuilder backMount(float gap) {
        float surface = BACK_SURFACE + gap;
        return CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(gap))
                .texOffs(24, 0).addBox(-1.5F, 7.5F, surface, 3.0F, 4.0F, 3.0F)
                .texOffs(36, 0).addBox(-1.0F, 1.0F, surface, 2.0F, 2.0F, 4.0F);
    }

    private static CubeListBuilder headMount(HeadShape headShape, float gap) {
        float height = headShape.height;
        return CubeListBuilder.create()
                .texOffs(0, headShape.strapTextureY).addBox(-4.0F, -height, -4.0F, 8.0F, height, 8.0F, new CubeDeformation(gap))
                .texOffs(24, 8).addBox(-1.5F, -height - gap - HEAD_SOCKET_LIFT, -1.5F, 3.0F, 3.0F, 3.0F);
    }

    public static boolean isWorn(GuardEntity guard, BannerPosition position) {
        return GuardVillagersConfig.bannerPosition == position && GuardEntity.isBanner(guard.getWornBanner());
    }

    public void render(PoseStack matrices, VertexConsumer vertices, int light, BannerPosition position, boolean armored) {
        ModelPart mount = position == BannerPosition.HEAD
                ? armored ? this.armoredHead : this.head
                : armored ? this.armoredBack : this.back;
        mount.render(matrices, vertices, light, OverlayTexture.NO_OVERLAY);
    }

    public void moveToPoleFoot(PoseStack matrices, BannerPosition position, boolean armored) {
        float gap = armored ? ARMORED_STRAP_GAP : STRAP_GAP;
        if (position == BannerPosition.HEAD) {
            matrices.translate(0.0F, -(this.headShape.height + gap + HEAD_POLE_LIFT) * PIXEL, 0.0F);
            matrices.mulPose(Axis.XP.rotationDegrees(HALF_TURN));
            return;
        }
        matrices.translate(0.0F, POLE_FOOT_Y * PIXEL, (BACK_SURFACE + gap + POLE_FOOT_DEPTH) * PIXEL);
        matrices.mulPose(Axis.XP.rotationDegrees(POLE_TILT));
        matrices.mulPose(Axis.ZP.rotationDegrees(HALF_TURN));
    }
}
