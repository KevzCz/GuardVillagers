package dev.sterner.guardvillagers.neoforge.client;

import dev.sterner.guardvillagers.GuardVillagersClient;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class GuardVillagersNeoForgeClient {

    private GuardVillagersNeoForgeClient() {}

    public static void init() {
        GuardVillagersClient.init();
        NeoForge.EVENT_BUS.addListener(GuardVillagersNeoForgeClient::onRenderLevelStage);
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        GuardVillagersClient.renderLevel(
                event.getPoseStack(),
                event.getCamera(),
                event.getPartialTick().getGameTimeDeltaPartialTick(true));
    }
}
