package dev.sterner.guardvillagers.platform.fabric;

import net.fabricmc.loader.api.FabricLoader;

public final class GuardPlatformImpl {

    private GuardPlatformImpl() {}

    public static boolean isModPresentEarly(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }
}
