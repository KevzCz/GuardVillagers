package dev.sterner.guardvillagers.common.special;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public final class SpecialGuardVillageTracker {

    public static final int VILLAGE_GUARD_RADIUS = 96;

    private SpecialGuardVillageTracker() {}

    public static int countSpecialGuardsNear(ServerLevel world, BlockPos pos, @Nullable ResourceLocation typeFilter) {
        AABB box = new AABB(pos).inflate(VILLAGE_GUARD_RADIUS);
        return world.getEntitiesOfClass(GuardEntity.class, box, guard -> {
            if (guard.getSpecialGuardType() == null) {
                return false;
            }
            return typeFilter == null || typeFilter.equals(guard.getSpecialGuardType());
        }).size();
    }
}
