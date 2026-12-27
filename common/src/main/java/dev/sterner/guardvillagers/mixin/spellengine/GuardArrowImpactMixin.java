package dev.sterner.guardvillagers.mixin.spellengine;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.compat.spellengine.GuardTriggerEvent;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineGuards;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.spell_engine.internals.delivery.arrow.ArrowExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
public abstract class GuardArrowImpactMixin {

    @WrapOperation(
            method = "onHitEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"
            )
    )
    private boolean guardvillagers$triggerArrowImpact(Entity target, DamageSource source, float amount,
                                                      Operation<Boolean> original) {
        boolean hurt = original.call(target, source, amount);
        AbstractArrow self = (AbstractArrow) (Object) this;
        if (self.getOwner() instanceof GuardEntity guard) {
            SpellEngineGuards.fire(guard, () ->
                    GuardTriggerEvent.arrowImpact(guard, (ArrowExtension) self, target, source, amount));
        }
        return hurt;
    }
}
