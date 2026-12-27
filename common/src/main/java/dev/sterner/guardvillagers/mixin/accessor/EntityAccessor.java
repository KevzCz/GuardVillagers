package dev.sterner.guardvillagers.mixin.accessor;

import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityAccessor {
    @Accessor("invulnerableTime")
    void guardvillagers$setTimeUntilRegen(int timeUntilRegen);

    @Nullable
    @Invoker("getEncodeId")
    String guardvillagers$getEncodeId();
}
