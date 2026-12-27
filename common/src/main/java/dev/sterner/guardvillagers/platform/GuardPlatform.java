package dev.sterner.guardvillagers.platform;

import dev.architectury.injectables.annotations.ExpectPlatform;

public final class GuardPlatform {

    private GuardPlatform() {}

    @ExpectPlatform
    public static boolean isModPresentEarly(String modId) {
        throw new AssertionError();
    }
}
