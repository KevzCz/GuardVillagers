package dev.sterner.guardvillagers.platform.neoforge;

import net.neoforged.fml.loading.LoadingModList;

public final class GuardPlatformImpl {

    private GuardPlatformImpl() {}

    public static boolean isModPresentEarly(String modId) {
        return LoadingModList.get().getModFileById(modId) != null;
    }
}
