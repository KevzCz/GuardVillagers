package dev.sterner.guardvillagers.client.renderer;

import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.client.render.BeamEmitterEntity;
import net.spell_engine.client.compatibility.ShaderCompatibility;
import net.spell_engine.client.render.BeamRenderer;
import net.spell_engine.client.util.Color;
import net.spell_engine.internals.delivery.LaunchGeometry;
import net.spell_engine.internals.delivery.Beam;
import net.spell_engine.utils.TargetHelper;

public class GuardBeamRenderer {

    public static void renderGuardBeams(PoseStack matrices,
                                        MultiBufferSource.BufferSource vertexConsumers,
                                        Camera camera, int light, float delta) {
        GuardsInWorld.drawEach(matrices, vertexConsumers, camera, delta,
                guard -> SpellEngineGuards.of(guard).getBeam() != null,
                guard -> renderSingleGuardBeam(matrices, vertexConsumers, guard, delta));
    }

    private static void renderSingleGuardBeam(PoseStack matrices,
                                              MultiBufferSource.BufferSource vertexConsumers,
                                              GuardEntity guard,
                                              float delta) {
        float launchHeight = LaunchGeometry.launchHeight(guard);
        Vec3 offset = new Vec3(0.0, launchHeight, LaunchGeometry.launchPointOffsetDefault);

        Vec3 from = guard.position().add(0.0, launchHeight, 0.0);

        Vec3 lookVector = Vec3.directionFromRotation(guard.xRotO, guard.yRotO)
                .lerp(Vec3.directionFromRotation(guard.getXRot(), guard.getYRot()), delta)
                .normalize();

        Beam.Position beamPosition = TargetHelper.castBeam(guard, lookVector, 32.0F);
        Vec3 to = from.add(lookVector.scale(beamPosition.length()));

        Spell.Target.Beam beamAppearance = SpellEngineGuards.of(guard).getBeam();

        renderBeamGeometry(matrices, vertexConsumers, beamAppearance, from, to, offset, guard.level().getGameTime(), delta);

        ((BeamEmitterEntity) guard).setLastRenderedBeam(new Beam.Rendered(beamPosition, beamAppearance));
    }

    private static void renderBeamGeometry(PoseStack matrices,
                                           MultiBufferSource vertexConsumers,
                                           Spell.Target.Beam beam,
                                           Vec3 from,
                                           Vec3 to,
                                           Vec3 offset,
                                           long time,
                                           float tickDelta) {
        float absoluteTime = (float) Math.floorMod(time, 40) + tickDelta;
        matrices.pushPose();
        matrices.translate(0.0, offset.y, 0.0);

        Vec3 beamVector = to.subtract(from);
        float length = (float) beamVector.length();
        beamVector = beamVector.normalize();

        float pitch = (float) Math.acos(beamVector.y);
        float yaw = (float) Math.atan2(beamVector.z, beamVector.x);

        matrices.mulPose(Axis.YP.rotationDegrees((1.5707964F - yaw) * 57.295776F));
        matrices.mulPose(Axis.XP.rotationDegrees(pitch * 57.295776F));
        matrices.translate(0.0, offset.z, 0.0);
        matrices.mulPose(Axis.YP.rotationDegrees(absoluteTime * 2.25F - 45.0F));

        ResourceLocation texture = ResourceLocation.parse(beam.texture_id);
        Color.IntFormat outerColor = Color.IntFormat.fromLongRGBA(beam.color_rgba);
        Color.IntFormat innerColor = Color.IntFormat.fromLongRGBA(beam.inner_color_rgba);

        BeamRenderer.LayerSet renderLayers;
        if (ShaderCompatibility.isVanillaRenderSystem()) {
            renderLayers = BeamRenderer.vanilla(texture);
        } else {
            Spell.Target.Beam.Luminance luminance = ShaderCompatibility.isShaderPackInUse()
                    ? (net.spell_engine.client.SpellEngineClient.config.renderBeamsHighLuminance
                    ? beam.luminance
                    : Spell.Target.Beam.Luminance.MEDIUM)
                    : Spell.Target.Beam.Luminance.LOW;
            renderLayers = BeamRenderer.layerSetFor(texture, luminance);
        }

        BeamRenderer.renderBeam(
                matrices,
                vertexConsumers,
                time,
                tickDelta,
                beam.flow,
                true,
                innerColor,
                outerColor,
                renderLayers,
                0.0F,
                length,
                beam.width
        );

        matrices.popPose();
    }
}