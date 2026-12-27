package dev.sterner.guardvillagers.mixin;

import dev.sterner.guardvillagers.common.entity.GuardTargeting;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySummonSidesMixin {

    @Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void guardvillagers$summonsKeepTheirGuardsSide(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (GuardTargeting.areOnOneSideThroughSummons((LivingEntity) (Object) this, target)) {
            cir.setReturnValue(false);
        }
    }
}
