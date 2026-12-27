package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardSpellManager;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuardBrain;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.LivingEntity;

public class MeleeSpellHandler {

    private static final String ON_HIT_MESSAGE = "⚔️ %s cast on hit";

    private final GuardEntity guard;

    public MeleeSpellHandler(GuardEntity guard) {
        this.guard = guard;
    }

    public void triggerOnHitSpells(LivingEntity target) {
        if (guard.level().isClientSide()) {
            return;
        }
        SpellEngineGuardBrain brain = SpellEngineGuards.of(guard);
        for (GuardSpellManager.CategorizedSpell spell : brain.getSpellManager().getMeleeOnHitSpells()) {
            if (!brain.isSpellOnCooldown(spell.spellId())) {
                cast(brain, spell, target);
            }
        }
    }

    private void cast(SpellEngineGuardBrain brain, GuardSpellManager.CategorizedSpell spell, LivingEntity target) {
        GuardDebugManager.broadcast(guard, () -> ON_HIT_MESSAGE.formatted(spell.spellId().getPath()), ChatFormatting.RED);
        boolean delivered = SpellDelivery.deliverSpell(SpellContext.builder()
                .spellId(spell.spellId())
                .entry(spell.entry())
                .caster(guard)
                .target(target)
                .buildImpactContext()
                .build(), 0);
        if (!delivered) {
            return;
        }
        brain.setSpellCooldown(spell.spellId(), BaseSpellGoal.resolveCooldownTicks(guard, spell.entry()));
        brain.triggers().completeCast(spell.entry(), target);
    }
}
