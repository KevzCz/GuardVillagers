package dev.sterner.guardvillagers.mixin.accessor;

import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Villager.class)
public interface VillagerAccessor {
    @Accessor("lastGossipTime")
    long guardvillagers$getLastGossipTime();

    @Accessor("lastGossipTime")
    void guardvillagers$setLastGossipTime(long time);
}
