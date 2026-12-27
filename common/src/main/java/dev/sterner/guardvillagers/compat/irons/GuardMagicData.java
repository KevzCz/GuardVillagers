package dev.sterner.guardvillagers.compat.irons;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;

final class GuardMagicData extends MagicData {

    private final GuardRecasts recasts;

    GuardMagicData(GuardRecasts recasts) {
        super(true);
        this.recasts = recasts;
    }

    @Override
    public PlayerRecasts getPlayerRecasts() {
        return recasts;
    }
}
