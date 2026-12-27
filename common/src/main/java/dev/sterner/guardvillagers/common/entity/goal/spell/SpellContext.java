package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.SpellModifiers;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.target.SpellIntents;
import net.spell_power.api.SpellPower;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record SpellContext(
        ResourceLocation spellId,
        Holder<Spell> entry,
        Spell spell,
        LivingEntity caster,
        LivingEntity target,
        SpellExecution.ImpactContext impactContext
) {
    private static final float FULL_CHARGE = 1.0F;

    public List<Spell.Impact> getImpacts() {
        return SpellModifiers.extendedImpactsOf(caster, entry).impacts();
    }

    public SpellContext with(@Nullable LivingEntity newTarget, SpellExecution.ImpactContext newImpactContext) {
        return new SpellContext(spellId, entry, spell, caster, newTarget, newImpactContext);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private ResourceLocation spellId;
        private Holder<Spell> entry;
        private Spell spell;
        private LivingEntity caster;
        private LivingEntity target;
        private SpellExecution.ImpactContext impactContext;

        public Builder spellId(ResourceLocation id) {
            this.spellId = id;
            return this;
        }

        public Builder entry(Holder<Spell> entry) {
            this.entry = entry;
            this.spell = entry.value();
            return this;
        }

        public Builder caster(LivingEntity caster) {
            this.caster = caster;
            return this;
        }

        public Builder target(LivingEntity target) {
            this.target = target;
            return this;
        }

        public Builder buildImpactContext() {
            if (spell == null || caster == null) {
                return this;
            }
            SpellPower.Result power = SpellPower.getSpellPower(spell.school, caster);
            if (caster instanceof GuardEntity guard && !guard.level().isClientSide()) {
                GuardDebugManager.broadcast(guard, () -> describePower(guard, power), ChatFormatting.YELLOW);
            }
            this.impactContext = charged(new SpellExecution.ImpactContext()
                    .power(power)
                    .position(caster.getEyePosition())
                    .target(SpellIntents.focusMode(spell)));
            return this;
        }

        private SpellExecution.ImpactContext charged(SpellExecution.ImpactContext context) {
            Spell.Active.Cast.Charge charge = SpellParameters.chargeConfigOf(spell);
            if (charge == null) {
                return context;
            }
            float ratio = charge.curve.apply(FULL_CHARGE);
            return context.chargeModifier(SpellModifiers.scaledBy(charge.bonus, ratio)).charge(ratio);
        }

        private String describePower(GuardEntity guard, SpellPower.Result power) {
            double rawAttribute = spell.school.attributeEntry != null
                    && guard.getAttributes().hasAttribute(spell.school.attributeEntry)
                    ? guard.getAttributeValue(spell.school.attributeEntry)
                    : 0.0;
            return "🔍 Power Debug - School: " + spell.school.id
                    + " | Raw Attribute: " + rawAttribute
                    + " | Calculated Power: " + power.baseValue()
                    + " | Item: " + guard.getMainHandItem().getItem().getDescription().getString();
        }

        public SpellContext build() {
            return new SpellContext(spellId, entry, spell, caster, target, impactContext);
        }
    }
}
