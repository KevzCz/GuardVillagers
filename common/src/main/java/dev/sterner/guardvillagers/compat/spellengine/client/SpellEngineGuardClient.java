package dev.sterner.guardvillagers.compat.spellengine.client;

import dev.sterner.guardvillagers.GuardVillagersClient;
import dev.sterner.guardvillagers.client.renderer.GuardBeamRenderer;
import dev.sterner.guardvillagers.client.sound.GuardSpellCastSoundClient;

public final class SpellEngineGuardClient {

    private SpellEngineGuardClient() {}

    public static void init() {
        GuardSpellCastSoundClient.register();
        GuardVillagersClient.addLevelRenderHook(GuardBeamRenderer::renderGuardBeams);
    }
}
