package dev.sterner.guardvillagers.fabric.client;

import dev.sterner.guardvillagers.GuardVillagersClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public final class GuardVillagersFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        GuardVillagersClient.init();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> GuardVillagersClient.renderLevel(
                context.matrixStack(),
                context.camera(),
                context.tickCounter().getGameTimeDeltaPartialTick(true)));
    }
}
