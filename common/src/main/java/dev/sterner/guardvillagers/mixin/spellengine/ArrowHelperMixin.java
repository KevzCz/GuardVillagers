package dev.sterner.guardvillagers.mixin.spellengine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuardBrain;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.delivery.arrow.ArrowHelper;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArrowHelper.class)
public abstract class ArrowHelperMixin {

    private static final String SHOOT_ARROW = "shootArrow(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/spell_engine/internals/SpellExecution$ImpactContext;I)V";

    @Inject(method = SHOOT_ARROW, at = @At("HEAD"))
    private static void guardvillagers$markSpellArrow(Level level, LivingEntity shooter, Holder<Spell> entry,
                                                      SpellExecution.ImpactContext context, int sequence,
                                                      CallbackInfo ci) {
        if (shooter instanceof GuardEntity guard) {
            SpellEngineGuardBrain brain = SpellEngineGuards.find(guard);
            if (brain != null) {
                brain.markArrowSpell(entry);
            }
        }
    }

    @ModifyExpressionValue(
            method = SHOOT_ARROW,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/spell_engine/api/spell/Spell$LaunchProperties;copy()Lnet/spell_engine/api/spell/Spell$LaunchProperties;",
                    remap = false
            )
    )
    private static Spell.LaunchProperties guardvillagers$modifyLaunch(Spell.LaunchProperties launch, Level level,
                                                                      LivingEntity shooter, Holder<Spell> entry) {
        return shooter instanceof GuardEntity guard
                ? SpellEngineGuards.modifyLaunch(guard, entry, launch)
                : launch;
    }

    @ModifyReturnValue(method = "effectiveArrowPerks", at = @At("RETURN"))
    @Nullable
    private static Spell.ArrowPerks guardvillagers$modifyPerks(@Nullable Spell.ArrowPerks perks, LivingEntity shooter,
                                                               Holder<Spell> entry) {
        return shooter instanceof GuardEntity guard
                ? SpellEngineGuards.modifyArrowPerks(guard, entry, perks)
                : perks;
    }
}
