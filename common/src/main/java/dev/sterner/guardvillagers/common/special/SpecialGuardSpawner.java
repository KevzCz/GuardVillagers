package dev.sterner.guardvillagers.common.special;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import org.jetbrains.annotations.Nullable;

public final class SpecialGuardSpawner {

    private SpecialGuardSpawner() {}

    @Nullable
    public static GuardEntity spawn(
            ServerLevel world,
            SpecialGuardDefinition definition,
            BlockPos pos,
            float yaw,
            MobSpawnType spawnReason
    ) {
        GuardEntity guard = GuardVillagers.GUARD_VILLAGER.get().create(world);
        if (guard == null) {
            return null;
        }

        guard.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        guard.finalizeSpawn(world, world.getCurrentDifficultyAt(pos), spawnReason, null);
        guard.setPersistenceRequired();
        SpecialGuardApplicator.apply(guard, definition, world);

        if (!world.addFreshEntity(guard)) {
            return null;
        }
        return guard;
    }

    public static void configureNaturalSpawn(
            GuardEntity guard,
            ServerLevel world,
            @Nullable Villager sourceVillager
    ) {
        SpecialGuardDefinition definition = SpecialGuardRegistry.INSTANCE.pick(world, guard.blockPosition(), world.getRandom());
        if (definition != null) {
            SpecialGuardApplicator.apply(guard, definition, world);
            return;
        }

        if (sourceVillager != null) {
            guard.setCustomName(sourceVillager.getCustomName());
            guard.setCustomNameVisible(sourceVillager.isCustomNameVisible());
        }
    }
}
