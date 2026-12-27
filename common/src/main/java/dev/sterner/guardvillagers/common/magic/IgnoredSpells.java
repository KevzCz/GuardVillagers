package dev.sterner.guardvillagers.common.magic;

import dev.sterner.guardvillagers.GuardVillagersConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;

public final class IgnoredSpells {

    private IgnoredSpells() {}

    public static boolean contains(ResourceLocation spellId) {
        return contains(spellId.toString());
    }

    public static boolean contains(String spellId) {
        return GuardVillagersConfig.ignoredSpells.contains(spellId);
    }

    public static String fingerprint() {
        return Arrays.toString(GuardVillagersConfig.ignoredSpells.toArray());
    }
}
