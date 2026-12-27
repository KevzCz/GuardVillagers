package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.common.ai.GuardCombatRole;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.goal.spell.BaseZoneGoal;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class MeleeRetreatForHealingGoal extends BaseZoneGoal {
    private static final float TRIGGER_HP_FRACTION = 0.40F;
    private static final float RELEASE_HP_FRACTION = 0.70F;
    private static final double PRIEST_SEARCH_RANGE = 24.0D;
    private static final double ZONE_SEARCH_RANGE = 32.0D;

    private int poseToggleDelay;

    public MeleeRetreatForHealingGoal(GuardEntity guard, double speed) {
        super(guard, speed, ZONE_SEARCH_RANGE);
    }

    @Override
    public boolean canUse() {
        if (guard.isRemoved() || !guard.isAlive()) return false;
        if (guard.isSpellCastBusy() || guard.isEating()) return false;
        if (hasFoodInOffhand()) return false;

        float hpFrac = guard.getHealth() / guard.getMaxHealth();
        if (hpFrac > TRIGGER_HP_FRACTION) return false;

        return findNearestPriest(PRIEST_SEARCH_RANGE) != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (guard.isRemoved() || !guard.isAlive()) return false;
        if (guard.isSpellCastBusy()) return false;

        float hpFrac = guard.getHealth() / guard.getMaxHealth();
        if (hpFrac >= RELEASE_HP_FRACTION) return false;

        return findNearestPriest(PRIEST_SEARCH_RANGE) != null;
    }

    @Override
    public void start() {
        resetTracking();
        poseToggleDelay = 0;
    }

    @Override
    public void stop() {
        guard.getNavigation().stop();
        guard.releaseUsingItem();
        if (guard.getPose() == Pose.CROUCHING) {
            guard.setPose(Pose.STANDING);
        }
    }

    @Override
    public void tick() {
        togglePoseOccasionally();

        if (handleZoneRetreat()) {
            progressWatchdog();
            return;
        }

        GuardEntity priest = findNearestPriest(PRIEST_SEARCH_RANGE);
        if (priest != null) {
            handlePriestRetreat(priest);
            progressWatchdog();
            return;
        }

        handleFallbackRetreat();
        progressWatchdog();
    }

    private boolean handleZoneRetreat() {
        if (!findAndCacheZone()) return false;

        boolean inside = isInsideZone();

        if (!inside) {
            moveTowardsZone();
            updateShield(true);
            return true;
        }

        if (zoneAnchor == null) {
            zoneAnchor = computeBestAnchor(zoneRef, zoneRadius);
            if (zoneAnchor == null) return true;
        }

        double dist2 = guard.position().distanceToSqr(zoneAnchor);
        if (dist2 > 1.0D) {
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
            moveToPosition(zoneAnchor);
        } else {
            guard.getNavigation().stop();
            setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        boolean shouldRaise = determineShieldState();
        updateShield(shouldRaise);

        return true;
    }

    private void handlePriestRetreat(GuardEntity priest) {
        double dist2 = guard.distanceToSqr(priest);
        if (dist2 > 4.0D) {
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
            moveToPosition(priest.position());
        } else {
            guard.getNavigation().stop();
            setFlags(EnumSet.of(Goal.Flag.LOOK));
        }
        guard.lookAt(priest, 30.0F, 30.0F);

        boolean shouldRaise = true;
        LivingEntity enemy = guard.getTarget();
        if (enemy != null && enemy.isAlive()) {
            shouldRaise = guard.getSensing().hasLineOfSight(enemy)
                    && guard.distanceToSqr(enemy) < (12.0D * 12.0D);
        }

        updateShield(shouldRaise);
    }

    private void handleFallbackRetreat() {
        LivingEntity enemy = guard.getTarget();
        Vec3 pos = (enemy != null)
                ? DefaultRandomPos.getPosAway(guard, 16, 7, enemy.position())
                : DefaultRandomPos.getPos(guard, 16, 7);

        if (pos != null) {
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
            moveToPosition(pos);
            updateShield(true);
        } else {
            guard.getNavigation().stop();
            setFlags(EnumSet.of(Goal.Flag.LOOK));
            updateShield(false);
        }

        if (enemy != null) {
            guard.lookAt(enemy, 30.0F, 30.0F);
        }
    }

    private boolean determineShieldState() {
        boolean movingToZone = zoneRef != null && !isInsideZone();
        boolean notAnchored = zoneRef != null && !movingToZone
                && (zoneAnchor == null || guard.position().distanceToSqr(zoneAnchor) > 1.5D);

        LivingEntity enemy = guard.getTarget();
        boolean enemyThreat = enemy != null && enemy.isAlive()
                && guard.getSensing().hasLineOfSight(enemy)
                && guard.distanceToSqr(enemy) < (12.0D * 12.0D);

        return movingToZone || notAnchored || enemyThreat;
    }

    private void updateShield(boolean raise) {
        if (!guard.hasShield()) return;

        if (raise) {
            if (guard.isSpellCastBusy()) {
                return;
            }

            if (!guard.isUsingItem() || guard.getUsedItemHand() != InteractionHand.OFF_HAND) {
                guard.startUsingItem(InteractionHand.OFF_HAND);
            }
        } else {
            if (guard.isUsingItem() && guard.getUsedItemHand() == InteractionHand.OFF_HAND) {
                guard.releaseUsingItem();
            }
        }
    }

    private void togglePoseOccasionally() {
        if (--poseToggleDelay <= 0) {
            poseToggleDelay = 50 + guard.getRandom().nextInt(20);
            Pose current = guard.getPose();
            if (current == Pose.STANDING) {
                guard.setPose(Pose.CROUCHING);
            } else if (current == Pose.CROUCHING) {
                guard.setPose(Pose.STANDING);
            }
        }
    }

    private GuardEntity findNearestPriest(double range) {
        AABB box = guard.getBoundingBox().inflate(range);
        List<GuardEntity> guards = guard.level().getEntitiesOfClass(
                GuardEntity.class, box,
                g -> g != guard && g.isAlive() && isHealer(g)
        );

        if (guards.isEmpty()) return null;

        return guards.stream()
                .min(Comparator.comparingDouble(g -> g.distanceToSqr(guard)))
                .orElse(null);
    }

    private boolean isHealer(GuardEntity g) {
        return GuardCombatRole.isRetreatHealer(g);
    }

    private boolean hasFoodInOffhand() {
        ItemStack off = guard.getOffhandItem();
        return off.get(DataComponents.FOOD) != null;
    }
}