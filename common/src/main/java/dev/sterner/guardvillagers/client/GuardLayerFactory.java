package dev.sterner.guardvillagers.client;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

@FunctionalInterface
public interface GuardLayerFactory {
    RenderLayer<GuardEntity, HumanoidModel<GuardEntity>> create(RenderLayerParent<GuardEntity, HumanoidModel<GuardEntity>> renderer,
                                                              EntityModelSet models);
}
