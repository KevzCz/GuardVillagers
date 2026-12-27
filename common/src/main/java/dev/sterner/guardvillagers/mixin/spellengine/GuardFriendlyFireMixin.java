package dev.sterner.guardvillagers.mixin.spellengine;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.spell_engine.entity.SpellProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpellProjectile.class)
public abstract class GuardFriendlyFireMixin {

    @Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
    private void preventGuardFriendlyFire(EntityHitResult hitResult, CallbackInfo ci) {
        Entity hitEntity = hitResult.getEntity();
        Entity shooter = ((Projectile) (Object) this).getOwner();

        if (shooter instanceof GuardEntity
                && (hitEntity instanceof GuardEntity || hitEntity instanceof Villager)) {
            ci.cancel();
        }
    }
}
