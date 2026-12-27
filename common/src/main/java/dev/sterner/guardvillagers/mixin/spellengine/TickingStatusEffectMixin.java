package dev.sterner.guardvillagers.mixin.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.spellengine.GuardTriggerEvent;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.spell_engine.api.effect.TickingStatusEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TickingStatusEffect.class)
public abstract class TickingStatusEffectMixin {

    @Inject(method = "applyEffectTick", at = @At("HEAD"))
    private void guardvillagers$triggerEffectTick(LivingEntity entity, int amplifier,
                                                  CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof GuardEntity guard) {
            SpellEngineGuards.fire(guard, () -> GuardTriggerEvent.effectTick(guard,
                    BuiltInRegistries.MOB_EFFECT.wrapAsHolder((MobEffect) (Object) this)));
        }
    }
}
