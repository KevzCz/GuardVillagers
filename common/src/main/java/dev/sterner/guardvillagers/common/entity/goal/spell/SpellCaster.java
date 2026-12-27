package dev.sterner.guardvillagers.common.entity.goal.spell;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.spell_engine.api.spell.Spell;

import java.util.Optional;

public interface SpellCaster {
    boolean isCastingSpell();
    void setCastingSpell(boolean casting);

    Optional<Holder.Reference<Spell>> getSpellEntry(ResourceLocation spellId);

    default void startCasting() {
        setCastingSpell(true);
    }

    default void stopCasting() {
        setCastingSpell(false);
    }
}