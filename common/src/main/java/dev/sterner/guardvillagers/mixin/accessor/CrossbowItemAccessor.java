package dev.sterner.guardvillagers.mixin.accessor;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

@Mixin(CrossbowItem.class)
public interface CrossbowItemAccessor {
    @Invoker("performShooting")
    void callShootAll(
            Level world,
            LivingEntity shooter,
            InteractionHand hand,
            ItemStack crossbow,
            float speed,
            float divergence,
            @Nullable LivingEntity target
    );
}


