package dev.sterner.guardvillagers.fabric;

import dev.sterner.guardvillagers.GuardVillagers;
import net.fabricmc.api.ModInitializer;

public final class GuardVillagersFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        GuardVillagers.init();
    }
}
