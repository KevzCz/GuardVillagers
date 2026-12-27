package dev.sterner.guardvillagers.mixin;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CrossbowItem.class)
public abstract class CrossbowItemMixin {
    @Inject(
            method = "createProjectile",
            at = @At("RETURN"),
            cancellable = true
    )
    private void applyCustomCrossbowDamage(
            Level world,
            LivingEntity shooter,
            ItemStack weaponStack,
            ItemStack projectileStack,
            boolean critical,
            CallbackInfoReturnable<Projectile> cir
    ) {
        Projectile projectile = cir.getReturnValue();

        // Only apply scaling if it's your custom mob (not player)
        if (shooter instanceof GuardEntity && projectile instanceof AbstractArrow arrow) {
            ResourceLocation rangedDamageId = ResourceLocation.fromNamespaceAndPath("ranged_weapon", "damage");

            BuiltInRegistries.ATTRIBUTE.getHolder(rangedDamageId).ifPresent(attr -> {
                if (shooter.getAttributes().hasAttribute(attr)) {
                    double value = shooter.getAttributeValue(attr);
                    arrow.setBaseDamage(arrow.getBaseDamage() + value / 3);
                }
            });
        }
    }
}

