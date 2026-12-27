package dev.sterner.guardvillagers.compat.irons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sterner.guardvillagers.GuardVillagersClient;
import dev.sterner.guardvillagers.client.renderer.GuardsInWorld;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import io.redspace.ironsspellbooks.render.ChargeSpellLayer;
import io.redspace.ironsspellbooks.render.EnergySwirlLayer;
import io.redspace.ironsspellbooks.render.SpellRenderingHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;

public final class IronsGuardVisuals {

    private IronsGuardVisuals() {}

    public static void register() {
        GuardVillagersClient.addLevelRenderHook(IronsGuardVisuals::drawCasts);
        GuardVillagersClient.addLayerFactory((renderer, models) -> new ChargeSpellLayer.Vanilla<>(renderer));
        GuardVillagersClient.addLayerFactory((renderer, models) ->
                new GuardEnergyLayer(renderer, models, EnergySwirlLayer.EVASION_TEXTURE, MobEffectRegistry.EVASION));
        GuardVillagersClient.addLayerFactory((renderer, models) ->
                new GuardEnergyLayer(renderer, models, EnergySwirlLayer.CHARGE_TEXTURE, MobEffectRegistry.CHARGED));
        GuardVillagersClient.addLayerFactory((renderer, models) -> new GuardEchoLayer(renderer));
        GuardVillagersClient.addLayerFactory(GuardGlowingEyesLayer::new);
        GuardVillagersClient.addLayerFactory((renderer, models) -> new GuardCapeLayer(renderer));
    }

    private static void drawCasts(PoseStack poseStack, MultiBufferSource.BufferSource buffers, Camera camera, int light, float partialTick) {
        GuardsInWorld.drawEach(poseStack, buffers, camera, partialTick,
                guard -> ClientMagicData.getSyncedSpellData(guard).isCasting(),
                guard -> SpellRenderingHelper.renderSpellHelper(ClientMagicData.getSyncedSpellData(guard), guard, poseStack, buffers, partialTick));
    }
}
