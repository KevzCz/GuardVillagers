package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.cost.SpellCooldownManager;
import net.spell_engine.internals.impact.SpellImpacts;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public final class GuardImpactTriggers {

    private GuardImpactTriggers() {}

    public static void areaImpact(GuardEntity guard, @Nullable Entity target, Holder<Spell> entry,
                                  SpellExecution.ImpactContext context) {
        fireNext(guard, () -> {
            Vec3 location = target != null ? target.position() : context.position();
            return GuardTriggerEvent.spellAreaImpact(guard, target, location, entry);
        });
    }

    public static void anyImpact(GuardEntity guard, Entity target, @Nullable Entity aoeSource, Holder<Spell> entry) {
        fireNext(guard, () -> GuardTriggerEvent.spellImpactAny(guard, target, aoeSource, entry));
    }

    public static void specificImpact(GuardEntity guard, Entity target, Holder<Spell> entry, Spell.Impact impact,
                                      boolean critical, boolean success) {
        if (success) {
            fireNext(guard, () -> GuardTriggerEvent.spellImpactSpecific(guard, target, entry, impact, critical,
                    Spell.Trigger.Stage.POST));
        } else if (!checksTargetOnly(impact.action.type)) {
            SpellEngineGuards.fire(guard, () -> GuardTriggerEvent.spellImpactSpecific(guard, target, entry, impact,
                    critical, Spell.Trigger.Stage.PRE));
        }
    }

    public static boolean modifyCooldowns(GuardEntity target, LivingEntity caster, Holder<Spell> entry,
                                          Spell.Impact impact, boolean critical) {
        SpellEngineGuardBrain brain = SpellEngineGuards.find(target);
        Spell.Impact.Action.Cooldown cooldown = impact.action.cooldown;
        if (brain == null || cooldown == null) {
            return false;
        }
        if (caster instanceof GuardEntity guard) {
            SpellEngineGuards.fire(guard, () -> GuardTriggerEvent.spellImpactSpecific(guard, target, entry, impact,
                    critical, Spell.Trigger.Stage.PRE));
        }
        SpellCooldownManager manager = brain.getCooldownManager();
        boolean modified = cooldown.actives != null && SpellImpacts.modifyCooldowns(
                brain.getSpellManager().activeSpellEntries(), cooldown.actives, manager);
        modified |= cooldown.passives != null && SpellImpacts.modifyCooldowns(
                brain.getSpellManager().passiveSpellEntries(), cooldown.passives, manager);
        if (modified) {
            manager.update(false);
        }
        return modified;
    }

    private static boolean checksTargetOnly(Spell.Impact.Action.Type type) {
        return type == Spell.Impact.Action.Type.COOLDOWN || type == Spell.Impact.Action.Type.DISRUPT;
    }

    private static void fireNext(GuardEntity guard, Supplier<GuardTriggerEvent> event) {
        SpellEngineGuardBrain brain = SpellEngineGuards.find(guard);
        if (brain != null) {
            brain.triggers().schedule(0, () -> SpellEngineGuards.fire(guard, event));
        }
    }
}
