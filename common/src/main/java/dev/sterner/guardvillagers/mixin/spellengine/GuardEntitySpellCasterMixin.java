package dev.sterner.guardvillagers.mixin.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuardBrain;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.internals.casting.SpellCaster;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuardEntity.class)
public abstract class GuardEntitySpellCasterMixin implements SpellCaster.Entity {

    @Nullable
    @Override
    public SpellCast.Process getSpellCastProcess() {
        SpellEngineGuardBrain brain = SpellEngineGuards.find((GuardEntity) (Object) this);
        return brain == null ? null : brain.getSpellCastProcess();
    }

    @Nullable
    @Override
    public Spell.Target.Beam getBeam() {
        SpellEngineGuardBrain brain = SpellEngineGuards.find((GuardEntity) (Object) this);
        return brain == null ? null : brain.getBeam();
    }
}
