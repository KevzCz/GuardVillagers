package dev.sterner.guardvillagers.mixin.spellengine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(SpellModifiers.class)
public abstract class SpellModifiersMixin {

    @ModifyExpressionValue(
            method = "of(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/spell_engine/api/spell/Spell$Modifier;)Ljava/util/List;",
            at = @At(value = "INVOKE", target = "Ljava/util/List;of()Ljava/util/List;", remap = false)
    )
    private static List<Spell.Modifier> guardvillagers$guardModifiers(List<Spell.Modifier> none, LivingEntity caster,
                                                                      Holder<Spell> entry) {
        return caster instanceof GuardEntity guard ? SpellEngineGuards.modifiersOf(guard, entry) : none;
    }

    @ModifyReturnValue(method = "extendedImpactsOf", at = @At("RETURN"))
    private static SpellModifiers.ExtendedImpacts guardvillagers$guardImpacts(SpellModifiers.ExtendedImpacts impacts,
                                                                              LivingEntity caster,
                                                                              Holder<Spell> entry) {
        return caster instanceof GuardEntity guard ? SpellEngineGuards.extendImpacts(guard, entry, impacts) : impacts;
    }
}
