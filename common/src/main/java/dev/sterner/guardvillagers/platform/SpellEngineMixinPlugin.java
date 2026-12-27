package dev.sterner.guardvillagers.platform;

import dev.sterner.guardvillagers.common.magic.GuardMagic;

import java.util.List;

public final class SpellEngineMixinPlugin extends ModGatedMixinPlugin {

    @Override
    protected List<String> requiredMods() {
        return List.of(GuardMagic.SPELL_ENGINE_MOD, GuardMagic.SPELL_POWER_MOD);
    }
}
