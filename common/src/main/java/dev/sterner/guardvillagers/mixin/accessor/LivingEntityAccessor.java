package dev.sterner.guardvillagers.mixin.accessor;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("attackStrengthTicker")
    void guardvillagers$setLastAttackedTicks(int ticks);

    @Accessor("hurtTime")
    void guardvillagers$setHurtTime(int hurtTime);

    @Accessor("lastDamageStamp")
    void guardvillagers$setLastDamageTime(long lastDamageTime);
}
