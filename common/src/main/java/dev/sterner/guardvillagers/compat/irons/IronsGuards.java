package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import org.jetbrains.annotations.Nullable;

public final class IronsGuards {

    private IronsGuards() {}

    @Nullable
    public static IronsGuardBrain find(GuardEntity guard) {
        return guard.magic() instanceof IronsGuardBrain brain ? brain : null;
    }
}
