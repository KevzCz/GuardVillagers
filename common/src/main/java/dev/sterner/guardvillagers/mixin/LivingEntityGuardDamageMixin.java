package dev.sterner.guardvillagers.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntity.class)
public abstract class LivingEntityGuardDamageMixin {

    @WrapMethod(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z")
    private boolean guardvillagers$guardDamageIsNotASwing(DamageSource source, float amount, Operation<Boolean> original) {
        if (source.getEntity() instanceof GuardEntity guard && source.getDirectEntity() == guard) {
            return guard.outsideMeleeSwings(() -> original.call(source, amount));
        }
        return original.call(source, amount);
    }
}
