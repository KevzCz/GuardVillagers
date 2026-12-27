package dev.sterner.guardvillagers.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;

@FunctionalInterface
public interface GuardLevelRenderHook {
    void render(PoseStack poseStack, MultiBufferSource.BufferSource buffers, Camera camera, int light, float partialTick);
}
