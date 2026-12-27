package dev.sterner.guardvillagers.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class GuardsInWorld {

    private static final int BLOCKS_PER_VIEW_CHUNK = 24;

    private GuardsInWorld() {}

    public static void drawEach(PoseStack poseStack, MultiBufferSource.BufferSource buffers, Camera camera, float partialTick,
                                Predicate<GuardEntity> filter, Consumer<GuardEntity> draw) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity viewer = camera.getEntity();
        ClientLevel level = minecraft.level;
        if (viewer == null || level == null) {
            return;
        }
        double range = minecraft.options.renderDistance().get() * BLOCKS_PER_VIEW_CHUNK;
        List<GuardEntity> guards = level.getEntitiesOfClass(GuardEntity.class, viewer.getBoundingBox().inflate(range),
                guard -> guard.distanceToSqr(viewer) < range * range && filter.test(guard));
        if (guards.isEmpty()) {
            return;
        }
        Vec3 eye = camera.getPosition();
        for (GuardEntity guard : guards) {
            Vec3 feet = guard.getPosition(partialTick).subtract(eye);
            poseStack.pushPose();
            poseStack.translate(feet.x, feet.y, feet.z);
            draw.accept(guard);
            poseStack.popPose();
        }
        buffers.endBatch();
    }
}
