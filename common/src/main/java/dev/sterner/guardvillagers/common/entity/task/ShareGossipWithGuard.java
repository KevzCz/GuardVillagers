package dev.sterner.guardvillagers.common.entity.task;

import com.google.common.collect.ImmutableMap;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.npc.Villager;

public class ShareGossipWithGuard extends Behavior<Villager> {
    public ShareGossipWithGuard() {
        super(ImmutableMap.of(MemoryModuleType.INTERACTION_TARGET, MemoryStatus.VALUE_PRESENT, MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES, MemoryStatus.VALUE_PRESENT));
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel serverWorld, Villager villagerEntity) {
        return BehaviorUtils.targetIsValid(villagerEntity.getBrain(), MemoryModuleType.INTERACTION_TARGET, GuardVillagers.GUARD_VILLAGER.get());
    }

    @Override
    protected boolean canStillUse(ServerLevel serverWorld, Villager villagerEntity, long time) {
        return this.checkExtraStartConditions(serverWorld, villagerEntity);
    }

    @Override
    protected void start(ServerLevel serverWorld, Villager villagerEntity, long time) {
        GuardEntity guard = (GuardEntity) villagerEntity.getBrain().getMemory(MemoryModuleType.INTERACTION_TARGET).get();
        BehaviorUtils.lockGazeAndWalkToEachOther(villagerEntity, guard, 0.5F, 2);
    }

    @Override
    protected void tick(ServerLevel serverWorld, Villager villagerEntity, long time) {
        GuardEntity guard = (GuardEntity) villagerEntity.getBrain().getMemory(MemoryModuleType.INTERACTION_TARGET).get();
        if (villagerEntity.distanceToSqr(guard) < 5.0D) {
            BehaviorUtils.lockGazeAndWalkToEachOther(villagerEntity, guard, 0.5F, 2);
            guard.gossip(villagerEntity, time);
        }
    }

    @Override
    protected void stop(ServerLevel pLevel, Villager villagerEntity, long time) {
        villagerEntity.getBrain().eraseMemory(MemoryModuleType.INTERACTION_TARGET);
    }
}