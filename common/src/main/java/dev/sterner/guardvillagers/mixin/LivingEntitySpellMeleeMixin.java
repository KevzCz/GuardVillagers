package dev.sterner.guardvillagers.mixin;

import dev.sterner.guardvillagers.mixin.accessor.EntityAccessor;
import net.minecraft.world.entity.LivingEntity;
import dev.sterner.guardvillagers.common.entity.LivingEntitySpellMeleeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySpellMeleeMixin implements LivingEntitySpellMeleeAccess {

    @Shadow
    public int hurtTime;

    @Shadow
    private long lastDamageStamp;

    @Override
    public void guardvillagers$clearMeleeDamageInvulnerability() {
        this.hurtTime = 0;
        this.lastDamageStamp = 0L;
        ((EntityAccessor) this).guardvillagers$setTimeUntilRegen(0);
    }
}
