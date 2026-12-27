package dev.sterner.guardvillagers.client.model;

import dev.sterner.guardvillagers.client.model.GuardBannerMountModel.HeadShape;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public class GuardArmorModel extends HumanoidModel<GuardEntity> {
    private static final CubeDeformation OVERLAY_GAP = new CubeDeformation(0.5F);
    private static final CubeDeformation OVERLAY_HAT_GAP = OVERLAY_GAP.extend(0.5F);
    private static final int OVERLAY_TEXTURE_SIZE = 64;

    public GuardArmorModel(ModelPart part) {
        super(part);
    }

    public static LayerDefinition createOuterArmorLayer() {
        MeshDefinition modelData = HumanoidModel.createMesh(new CubeDeformation(1.0F), 0.0F);
        PartDefinition modelPartData = modelData.getRoot();
        modelPartData.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(1.0F)), PartPose.offset(0.0F, 1.0F, 0.0F));
        return LayerDefinition.create(modelData, 64, 32);
    }

    public static LayerDefinition createInnerArmorLayer() {
        MeshDefinition modelData = HumanoidModel.createMesh(new CubeDeformation(0.5F), 0.0F);
        return LayerDefinition.create(modelData, 64, 32);
    }

    public static LayerDefinition createOverlayLayer(HeadShape headShape) {
        MeshDefinition mesh = HumanoidModel.createMesh(OVERLAY_GAP, 0.0F);
        PartDefinition root = mesh.getRoot();
        float height = headShape.height();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -height, -4.0F, 8.0F, height, 8.0F, OVERLAY_GAP), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -height, -4.0F, 8.0F, height, 8.0F, OVERLAY_HAT_GAP), PartPose.ZERO);
        return LayerDefinition.create(mesh, OVERLAY_TEXTURE_SIZE, OVERLAY_TEXTURE_SIZE);
    }
}
