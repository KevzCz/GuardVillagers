package dev.sterner.guardvillagers.common.entity.goal.spell;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.spell_engine.api.spell.Spell;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class GuardSpellEffectHelper {

    private GuardSpellEffectHelper() {}

    public static boolean alreadyAffected(@Nullable LivingEntity target, Spell spell) {
        if (target == null || !target.isAlive()) {
            return false;
        }
        List<Holder<MobEffect>> effects = extractStatusEffects(spell);
        if (effects.isEmpty()) {
            return false;
        }
        for (Holder<MobEffect> effect : effects) {
            if (!target.hasEffect(effect)) {
                return false;
            }
        }
        return true;
    }

    public static boolean allAlliesAlreadyAffected(List<LivingEntity> allies, Spell spell) {
        if (allies.isEmpty()) {
            return false;
        }
        List<Holder<MobEffect>> effects = extractStatusEffects(spell);
        if (effects.isEmpty()) {
            return false;
        }
        for (LivingEntity ally : allies) {
            if (!alreadyAffected(ally, spell)) {
                return false;
            }
        }
        return true;
    }

    private static List<Holder<MobEffect>> extractStatusEffects(Spell spell) {
        List<Holder<MobEffect>> effects = new ArrayList<>();
        if (spell.impacts == null) {
            return effects;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action == null || impact.action.type != Spell.Impact.Action.Type.STATUS_EFFECT) {
                continue;
            }
            Spell.Impact.Action.StatusEffect status = impact.action.status_effect;
            if (status == null || status.effect_id == null) {
                continue;
            }
            ResourceLocation effectId = ResourceLocation.tryParse(status.effect_id);
            if (effectId == null) {
                continue;
            }
            BuiltInRegistries.MOB_EFFECT.getHolder(effectId).ifPresent(effects::add);
        }
        return effects;
    }
}
