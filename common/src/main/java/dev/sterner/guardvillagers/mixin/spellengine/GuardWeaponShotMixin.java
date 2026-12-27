package dev.sterner.guardvillagers.mixin.spellengine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProjectileWeaponItem.class)
public abstract class GuardWeaponShotMixin {

    @ModifyExpressionValue(
            method = "shoot",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ProjectileWeaponItem;createProjectile(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/projectile/Projectile;"
            )
    )
    private Projectile guardvillagers$applyArrowSpells(Projectile projectile,
                                                       @Local(argsOnly = true, ordinal = 0) LivingEntity shooter) {
        if (shooter instanceof GuardEntity guard && projectile instanceof AbstractArrow arrow) {
            guard.magic().onArrowShot(arrow);
        }
        return projectile;
    }
}
