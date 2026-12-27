package dev.sterner.guardvillagers.common.ai;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.api.spell.Spell;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class SupportAreaOptimizer {

    public static final double DEFAULT_MAX_MOVE = 4.0D;

    private SupportAreaOptimizer() {}

    public static Optional<Vec3> bestPosition(
            GuardEntity guard,
            List<LivingEntity> allies,
            float effectRadius,
            double maxMoveBlocks
    ) {
        if (allies.isEmpty()) {
            return Optional.empty();
        }

        Vec3 origin = guard.position();
        Level world = guard.level();
        Vec3 best = origin;
        double bestScore = scoreAt(origin, allies, effectRadius);

        int range = (int) Math.ceil(maxMoveBlocks);
        for (int dx = -range; dx <= range; dx++) {
            for (int dz = -range; dz <= range; dz++) {
                if (dx * dx + dz * dz > maxMoveBlocks * maxMoveBlocks) {
                    continue;
                }
                BlockPos block = BlockPos.containing(origin.x + dx, origin.y, origin.z + dz);
                if (!isStandable(world, block)) {
                    continue;
                }
                Vec3 candidate = Vec3.atCenterOf(block);
                double score = scoreAt(candidate, allies, effectRadius);
                if (score > bestScore) {
                    bestScore = score;
                    best = candidate;
                }
            }
        }

        if (best.distanceToSqr(origin) < 0.25D && bestScore <= scoreAt(origin, allies, effectRadius)) {
            return Optional.empty();
        }
        return Optional.of(best);
    }

    public static float resolveEffectRadius(Spell spell) {
        if (spell.area_impact != null && spell.area_impact.radius > 0) {
            return spell.area_impact.radius;
        }
        if (spell.range > 0) {
            return spell.range;
        }
        return 5.0F;
    }

    public static int alliesInRadius(Vec3 center, List<LivingEntity> allies, float radius) {
        double radiusSq = radius * radius;
        int count = 0;
        for (LivingEntity ally : allies) {
            if (ally.position().distanceToSqr(center) <= radiusSq) {
                count++;
            }
        }
        return count;
    }

    private static double scoreAt(Vec3 center, List<LivingEntity> allies, float radius) {
        double radiusSq = radius * radius;
        double score = 0;
        for (LivingEntity ally : allies) {
            double distSq = ally.position().distanceToSqr(center);
            if (distSq > radiusSq) {
                continue;
            }
            double hpFrac = ally.getHealth() / ally.getMaxHealth();
            score += 1.0D + (1.0D - hpFrac) * 2.0D;
        }
        return score;
    }

    private static boolean isStandable(Level world, BlockPos pos) {
        return world.getBlockState(pos.below()).isRedstoneConductor(world, pos.below())
                && world.getBlockState(pos).isAir()
                && world.getBlockState(pos.above()).isAir();
    }

    public static boolean withinMoveBudget(Vec3 anchor, Vec3 target, double maxMoveBlocks) {
        return anchor.distanceToSqr(target) <= maxMoveBlocks * maxMoveBlocks;
    }

    @Nullable
    public static Vec3 clampToMoveBudget(Vec3 anchor, Vec3 target, double maxMoveBlocks) {
        double maxSq = maxMoveBlocks * maxMoveBlocks;
        double distSq = anchor.distanceToSqr(target);
        if (distSq <= maxSq) {
            return target;
        }
        Vec3 delta = target.subtract(anchor);
        double len = delta.length();
        if (len < 1.0E-4) {
            return anchor;
        }
        return anchor.add(delta.scale(maxMoveBlocks / len));
    }
}
