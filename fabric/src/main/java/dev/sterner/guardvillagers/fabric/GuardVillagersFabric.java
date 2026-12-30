package dev.sterner.guardvillagers.fabric;

import dev.sterner.guardvillagers.GuardVillagers;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;

public final class GuardVillagersFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        GuardVillagers.init();
        ServerEntityEvents.ENTITY_LOAD.register(GuardVillagers::rollVillageGuard);
    }
}
