package dev.sterner.guardvillagers.common.magic;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public interface SummonLookup {

    boolean isSummon(Entity entity);

    @Nullable
    LivingEntity summonerOf(Entity entity);
}
