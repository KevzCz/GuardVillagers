package dev.sterner.guardvillagers.mixin.spellengine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellParameters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpellParameters.class)
public abstract class SpellParametersMixin {

    @ModifyExpressionValue(method = "getRangeCurved", at = @At(value = "CONSTANT", args = "floatValue=0.0", ordinal = 0))
    private static float guardvillagers$rangeBonus(float none, LivingEntity caster, Holder<Spell> entry) {
        if (!(caster instanceof GuardEntity guard)) {
            return none;
        }
        float bonus = none;
        for (Spell.Modifier modifier : SpellEngineGuards.modifiersOf(guard, entry)) {
            bonus += modifier.range_add;
        }
        return bonus;
    }

    @ModifyReturnValue(method = "channelTicks", at = @At("RETURN"))
    private static int guardvillagers$channelTicks(int ticks, LivingEntity caster, Holder<Spell> entry) {
        if (!(caster instanceof GuardEntity guard)) {
            return ticks;
        }
        int total = ticks;
        for (Spell.Modifier modifier : SpellEngineGuards.modifiersOf(guard, entry)) {
            total += modifier.channel_ticks_add;
        }
        return total;
    }

    @ModifyExpressionValue(
            method = "getCooldownDuration(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/world/item/ItemStack;)F",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/spell_engine/api/spell/Spell$Cost$Cooldown;duration:F",
                    remap = false
            )
    )
    private static float guardvillagers$cooldownDeduction(float duration, LivingEntity caster, Holder<Spell> entry) {
        if (!(caster instanceof GuardEntity guard)) {
            return duration;
        }
        float remaining = duration;
        for (Spell.Modifier modifier : SpellEngineGuards.modifiersOf(guard, entry)) {
            remaining -= modifier.cooldown_duration_deduct;
        }
        return remaining;
    }
}
