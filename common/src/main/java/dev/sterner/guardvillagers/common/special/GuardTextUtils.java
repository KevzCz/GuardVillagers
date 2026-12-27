package dev.sterner.guardvillagers.common.special;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

public final class GuardTextUtils {

    private GuardTextUtils() {}

    @Nullable
    public static Component parseColorName(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        if (raw.indexOf('&') >= 0) {
            return Component.literal(raw.replace('&', '\u00A7'));
        }
        return Component.literal(raw);
    }

    public static Component translatableOrColored(String raw) {
        return Component.translatableWithFallback(raw, raw.replace('&', '\u00A7'));
    }

    public static MutableComponent coloredLiteral(String raw) {
        Component parsed = parseColorName(raw);
        return parsed != null ? parsed.copy() : Component.literal(raw);
    }
}
