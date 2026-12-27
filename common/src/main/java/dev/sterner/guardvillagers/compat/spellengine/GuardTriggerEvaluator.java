package dev.sterner.guardvillagers.compat.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.internals.casting.SpellBatcher;
import net.spell_engine.internals.target.SpellTarget;
import net.spell_engine.utils.PatternMatching;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

final class GuardTriggerEvaluator {

    private static final float CERTAIN = 1.0F;

    private GuardTriggerEvaluator() {}

    static boolean matches(Holder<Spell> entry, Spell.Trigger trigger, GuardTriggerEvent event, SpellBatcher batcher) {
        if (trigger.type != event.type() || trigger.stage != event.stage()) {
            return false;
        }
        ResourceLocation spellId = SpellEngineGuards.idOf(entry);
        int count = batcher.getBatchTriggerCount(spellId);
        if (trigger.cap_per_tick > 0 && count >= trigger.cap_per_tick) {
            return false;
        }
        if (!passesChance(spellId, trigger, event.guard(), batcher)
                || !passesConditions(event.guard(), event.target(), trigger.caster_conditions)
                || (event.target() != null
                        && !passesConditions(event.target(), event.guard(), trigger.target_conditions))
                || !passesEquipment(spellId, trigger, event.guard())
                || !passesWeapon(trigger, event)
                || !passesTypeConditions(trigger, event)) {
            return false;
        }
        if (trigger.cap_per_tick > 0) {
            batcher.batchTriggerCount(spellId, count + 1);
        }
        return true;
    }

    private static boolean passesChance(ResourceLocation spellId, Spell.Trigger trigger, GuardEntity guard,
                                        SpellBatcher batcher) {
        if (trigger.chance >= CERTAIN) {
            return true;
        }
        Float roll = trigger.chance_batching ? batcher.getBatchTriggerChance(spellId) : null;
        if (roll == null) {
            roll = guard.getRandom().nextFloat();
            if (trigger.chance_batching) {
                batcher.batchTriggerChance(spellId, roll);
            }
        }
        return roll <= trigger.chance;
    }

    private static boolean passesConditions(Entity subject, @Nullable Entity other,
                                            @Nullable List<Spell.TargetCondition> conditions) {
        if (conditions == null) {
            return true;
        }
        for (Spell.TargetCondition condition : conditions) {
            if (!SpellTarget.evaluate(subject, other, condition)) {
                return false;
            }
        }
        return true;
    }

    private static boolean passesEquipment(ResourceLocation spellId, Spell.Trigger trigger, GuardEntity guard) {
        if (trigger.equipment_condition == null) {
            return true;
        }
        SpellContainer container =
                SpellContainerHelper.containerFromItemStack(guard.getItemBySlot(trigger.equipment_condition));
        return container != null && container.contains(spellId);
    }

    private static boolean passesWeapon(Spell.Trigger trigger, GuardTriggerEvent event) {
        if (trigger.weapon_condition == null) {
            return true;
        }
        ItemStack weapon = weaponOf(event);
        return weapon != null && !weapon.isEmpty()
                && PatternMatching.matches(weapon.getItemHolder(), Registries.ITEM, trigger.weapon_condition);
    }

    @Nullable
    private static ItemStack weaponOf(GuardTriggerEvent event) {
        return switch (event.type()) {
            case ARROW_SHOT, ARROW_IMPACT ->
                    event.arrow() instanceof AbstractArrow arrow ? arrow.getWeaponItem() : null;
            case MELEE_IMPACT ->
                    event.offhand() ? event.guard().getOffhandItem() : event.guard().getMainHandItem();
            default -> event.guard().getMainHandItem();
        };
    }

    private static boolean passesTypeConditions(Spell.Trigger trigger, GuardTriggerEvent event) {
        return switch (trigger.type) {
            case SPELL_CAST, SPELL_IMPACT_ANY, SPELL_AREA_IMPACT ->
                    matchesSpell(trigger.spell, event) && matchesDamage(trigger.damage, event);
            case SPELL_IMPACT_SPECIFIC ->
                    matchesSpell(trigger.spell, event) && matchesImpact(trigger.impact, event)
                            && matchesDamage(trigger.damage, event);
            case ARROW_IMPACT -> matchesDamage(trigger.damage, event);
            case MELEE_IMPACT ->
                    matchesSpell(trigger.spell, event) && matchesMelee(trigger.melee, event)
                            && matchesDamage(trigger.damage, event);
            case EFFECT_TICK -> matchesEffect(trigger.effect, event);
            case DAMAGE_TAKEN -> matchesImpact(trigger.impact, event) && matchesDamage(trigger.damage, event);
            case ARROW_SHOT -> matchesArrowShot(trigger.arrow_shot, event);
            case SHIELD_BLOCK -> true;
            case EVASION, ROLL -> false;
        };
    }

    private static boolean matchesSpell(@Nullable Spell.Trigger.SpellCondition condition, GuardTriggerEvent event) {
        if (condition == null) {
            return true;
        }
        Holder<Spell> entry = event.spell();
        if (entry == null) {
            return false;
        }
        Spell spell = entry.value();
        if (condition.school != null && (spell.school == null
                || !PatternMatching.regexMatches(spell.school.id.toString(), condition.school.toLowerCase(Locale.ROOT)))) {
            return false;
        }
        if (condition.id != null && !PatternMatching.matches(entry, SpellRegistry.KEY, condition.id)) {
            return false;
        }
        if (condition.archetype != null && (spell.school == null || condition.archetype != spell.school.archetype)) {
            return false;
        }
        if (condition.type != null && condition.type != spell.type) {
            return false;
        }
        return condition.cooldown_min <= 0
                || (spell.cost != null && spell.cost.cooldown != null
                        && spell.cost.cooldown.duration >= condition.cooldown_min);
    }

    private static boolean matchesImpact(@Nullable Spell.Trigger.ImpactCondition condition, GuardTriggerEvent event) {
        if (condition == null) {
            return true;
        }
        Spell.Impact impact = event.impact();
        if (impact == null) {
            return false;
        }
        if (condition.impact_type != null && !PatternMatching.regexMatches(
                condition.impact_type.toLowerCase(Locale.ROOT), impact.action.type.toString().toLowerCase(Locale.ROOT))) {
            return false;
        }
        return condition.critical == null || condition.critical == event.critical();
    }

    private static boolean matchesDamage(@Nullable Spell.Trigger.DamageCondition condition, GuardTriggerEvent event) {
        if (condition == null) {
            return true;
        }
        if (condition.damage_type != null && event.damageSource() != null && !PatternMatching.matches(
                event.damageSource().typeHolder(), Registries.DAMAGE_TYPE, condition.damage_type)) {
            return false;
        }
        return (condition.amount_min == null || event.damageAmount() >= condition.amount_min)
                && (condition.amount_max == null || event.damageAmount() <= condition.amount_max)
                && (condition.fatal == null || condition.fatal == event.damageFatal());
    }

    private static boolean matchesMelee(@Nullable Spell.Trigger.MeleeCondition condition, GuardTriggerEvent event) {
        return condition == null
                || ((condition.critical == null || condition.critical == event.critical())
                        && (condition.is_combo == null || condition.is_combo == event.combo())
                        && (condition.is_offhand == null || condition.is_offhand == event.offhand()));
    }

    private static boolean matchesEffect(@Nullable Spell.Trigger.EffectCondition condition, GuardTriggerEvent event) {
        if (condition == null || condition.id == null) {
            return true;
        }
        return event.effect() != null
                && event.effect().unwrapKey().map(key -> key.location().toString().equals(condition.id)).orElse(true);
    }

    private static boolean matchesArrowShot(@Nullable Spell.Trigger.ArrowShotCondition condition,
                                            GuardTriggerEvent event) {
        return condition == null || condition.from_spell == null
                || condition.from_spell == event.arrowFiredBySpell();
    }
}
