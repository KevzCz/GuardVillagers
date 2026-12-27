package dev.sterner.guardvillagers.platform;

import dev.sterner.guardvillagers.common.magic.GuardMagic;

import java.util.List;

public final class IronsMixinPlugin extends ModGatedMixinPlugin {

    @Override
    protected List<String> requiredMods() {
        return List.of(GuardMagic.IRONS_SPELLBOOKS_MOD);
    }
}
