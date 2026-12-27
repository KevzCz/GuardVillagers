package dev.sterner.guardvillagers.mixin.spellengine;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.spellengine.GuardImpactTriggers;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.impact.SpellImpacts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(SpellImpacts.class)
public abstract class SpellImpactsMixin {

    private static final String EXPRESSION = "MIXINEXTRAS:EXPRESSION";
    private static final String PLAYER_CHECK = "? instanceof Player";
    private static final String PERFORM_IMPACTS = "performImpacts(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Ljava/util/List;Lnet/spell_engine/internals/SpellExecution$ImpactContext;ZLnet/spell_engine/api/spell/Spell$Impact$Action$Type;)Z";

    @Definition(id = "Player", type = Player.class)
    @Expression(PLAYER_CHECK)
    @WrapOperation(method = PERFORM_IMPACTS, at = @At(value = EXPRESSION, ordinal = 0))
    private static boolean guardvillagers$triggerAreaImpact(Object tested, Operation<Boolean> original, Level level,
                                                            LivingEntity caster, Entity target, Entity aoeSource,
                                                            Holder<Spell> entry, List<Spell.Impact> impacts,
                                                            SpellExecution.ImpactContext context) {
        if (tested instanceof GuardEntity guard) {
            GuardImpactTriggers.areaImpact(guard, target, entry, context);
        }
        return original.call(tested);
    }

    @Definition(id = "Player", type = Player.class)
    @Expression(PLAYER_CHECK)
    @WrapOperation(method = PERFORM_IMPACTS, at = @At(value = EXPRESSION, ordinal = 1))
    private static boolean guardvillagers$triggerAnyImpact(Object tested, Operation<Boolean> original, Level level,
                                                           LivingEntity caster, Entity target, Entity aoeSource,
                                                           Holder<Spell> entry) {
        if (tested instanceof GuardEntity guard) {
            GuardImpactTriggers.anyImpact(guard, target, aoeSource, entry);
        }
        return original.call(tested);
    }

    @Definition(id = "Player", type = Player.class)
    @Expression(PLAYER_CHECK)
    @WrapOperation(method = "performImpact", at = @At(EXPRESSION))
    private static boolean guardvillagers$triggerSpecificImpact(Object tested, Operation<Boolean> original, Level level,
                                                                LivingEntity givenCaster, Entity target,
                                                                Holder<Spell> entry, Spell.Impact impact,
                                                                @Local(ordinal = 0) boolean success,
                                                                @Local(ordinal = 1) boolean critical) {
        if (tested instanceof GuardEntity guard) {
            GuardImpactTriggers.specificImpact(guard, target, entry, impact, critical, success);
        }
        return original.call(tested);
    }

    @Definition(id = "Player", type = Player.class)
    @Expression(PLAYER_CHECK)
    @WrapOperation(method = "performImpact", at = @At(value = EXPRESSION, ordinal = 7))
    private static boolean guardvillagers$modifyGuardCooldowns(Object tested, Operation<Boolean> original, Level level,
                                                               LivingEntity givenCaster, Entity target,
                                                               Holder<Spell> entry, Spell.Impact impact,
                                                               @Local(ordinal = 2) LivingEntity caster,
                                                               @Local(ordinal = 1) boolean critical,
                                                               @Local(ordinal = 4) LocalBooleanRef modified) {
        if (tested instanceof GuardEntity guard) {
            modified.set(GuardImpactTriggers.modifyCooldowns(guard, caster, entry, impact, critical));
        }
        return original.call(tested);
    }
}
