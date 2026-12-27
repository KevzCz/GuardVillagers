package dev.sterner.guardvillagers.common.ai;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SupportBacklineHelper {

    private static final double BACKLINE_OFFSET = 4.0D;
    private static final double MIN_ENEMY_DISTANCE = 7.0D;
    private static final double RETREAT_ANCHOR_RADIUS = 5.0D;

    private SupportBacklineHelper() {}

    public static Optional<Vec3> desiredBacklinePosition(GuardEntity self, LivingEntity enemy) {
        GuardEntity frontline = findFrontlineGuard(self, enemy);
        Vec3 enemyPos = enemy.position();

        if (frontline != null) {
            Vec3 frontPos = frontline.position();
            Vec3 awayFromEnemy = frontPos.subtract(enemyPos);
            if (awayFromEnemy.lengthSqr() < 0.01D) {
                awayFromEnemy = self.position().subtract(enemyPos);
            }
            awayFromEnemy = awayFromEnemy.normalize();
            return Optional.of(frontPos.add(awayFromEnemy.scale(BACKLINE_OFFSET)));
        }

        Vec3 selfPos = self.position();
        Vec3 away = selfPos.subtract(enemyPos);
        if (away.lengthSqr() < 0.01D) {
            away = new Vec3(self.getRandom().nextGaussian(), 0, self.getRandom().nextGaussian()).normalize();
        }
        double dist = Math.max(MIN_ENEMY_DISTANCE, Math.sqrt(self.distanceToSqr(enemy)));
        return Optional.of(enemyPos.add(away.normalize().scale(dist)));
    }

    public static void moveToward(GuardEntity guard, Vec3 target, double speed, int pathDelay) {
        if (pathDelay > 0) {
            return;
        }
        guard.getNavigation().moveTo(target.x, target.y, target.z, speed);
    }

    public static void applyCastMovement(
            GuardEntity guard,
            LivingEntity enemy,
            @Nullable SpellMovementProfile profile,
            boolean anchorForRetreat
    ) {
        guard.getLookControl().setLookAt(enemy, 30.0F, 30.0F);
        guard.lookAt(enemy, 30.0F, 30.0F);

        if (anchorForRetreat) {
            guard.getNavigation().stop();
            guard.getMoveControl().strafe(0.0F, 0.0F);
            return;
        }

        float castMove = profile != null ? profile.movementSpeed() : 0.0F;
        if (castMove <= 0.0F) {
            guard.getNavigation().stop();
            guard.getMoveControl().strafe(0.0F, -0.1F);
            return;
        }

        desiredBacklinePosition(guard, enemy).ifPresent(pos -> {
            double distSq = guard.distanceToSqr(pos.x, pos.y, pos.z);
            if (distSq > 2.0D) {
                guard.getNavigation().moveTo(pos.x, pos.y, pos.z, Math.min(1.1D, castMove * 0.65D));
            } else {
                guard.getNavigation().stop();
                guard.getMoveControl().strafe(guard.getRandom().nextBoolean() ? 0.25F : -0.25F, -0.05F);
            }
        });
    }

    public static boolean shouldAnchorForRetreatingAllies(GuardEntity self) {
        AABB box = self.getBoundingBox().inflate(RETREAT_ANCHOR_RADIUS);
        List<GuardEntity> nearby = self.level().getEntitiesOfClass(
                GuardEntity.class,
                box,
                g -> g != self && g.isAlive() && g.getHealth() / g.getMaxHealth() < 0.55F
        );
        return !nearby.isEmpty();
    }

    @Nullable
    private static GuardEntity findFrontlineGuard(GuardEntity self, LivingEntity enemy) {
        AABB box = self.getBoundingBox().inflate(24.0D);
        List<GuardEntity> fighters = self.level().getEntitiesOfClass(
                GuardEntity.class,
                box,
                g -> g != self
                        && g.isAlive()
                        && g.getTarget() == enemy
                        && !GuardCombatRole.isDedicatedSupport(g)
        );
        if (fighters.isEmpty()) {
            return null;
        }
        return fighters.stream()
                .min(Comparator.comparingDouble(g -> g.distanceToSqr(enemy)))
                .orElse(null);
    }

    public record SpellMovementProfile(float movementSpeed) {
    }
}
