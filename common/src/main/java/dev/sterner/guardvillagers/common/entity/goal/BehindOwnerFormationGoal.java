package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

public class BehindOwnerFormationGoal extends Goal {

    private static final double IDLE_FOLLOW_DIST = 5.0;
    private static final double IDLE_CLOSE_DIST = 3.0;
    private static final double COMBAT_STAND_DIST = 5.0;
    private static final double COMBAT_REPOSITION_THRESHOLD = 3.0;

    private final GuardEntity guard;

    public BehindOwnerFormationGoal(GuardEntity guard) {
        this.guard = guard;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!guard.isFollowing() || !guard.isHired()) return false;
        if (guard.getFollowFormation() != GuardVillagersConfig.FollowFormation.BEHIND) return false;
        LivingEntity owner = guard.getOwner();
        return owner != null && owner.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void stop() {
        guard.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity owner = guard.getOwner();
        if (owner == null) return;

        LivingEntity combatTarget = guard.getTarget();

        if (combatTarget != null && combatTarget.isAlive()) {
            tickCombat(owner, combatTarget);
        } else {
            tickIdle(owner);
        }
    }

    private void tickIdle(LivingEntity owner) {
        Vec3 behindOwner = behindOwnerPos(owner, null, IDLE_FOLLOW_DIST);
        double dist = guard.position().distanceTo(behindOwner);

        guard.getLookControl().setLookAt(owner, 30f, 30f);

        if (dist > IDLE_CLOSE_DIST) {
            guard.getNavigation().moveTo(behindOwner.x, behindOwner.y, behindOwner.z, 0.7);
        } else {
            guard.getNavigation().stop();
        }
    }

    private void tickCombat(LivingEntity owner, LivingEntity target) {
        float castRange = guard.magic().combatSongCastRange(target);

        guard.getLookControl().setLookAt(target, 30f, 30f);

        if (castRange <= 0) {
            // Melee guard — release MOVE so the melee goal can navigate to the target
            setFlags(EnumSet.of(Flag.LOOK));
            guard.getNavigation().stop();
            return;
        }

        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        double standDist = Math.min(castRange * 0.8, 12.0);
        Vec3 standPos = behindOwnerPos(owner, target, standDist);
        double distToStand = guard.position().distanceTo(standPos);

        if (distToStand > COMBAT_REPOSITION_THRESHOLD) {
            guard.getNavigation().moveTo(standPos.x, standPos.y, standPos.z, 1.0);
        } else {
            guard.getNavigation().stop();
        }
    }

    private Vec3 behindOwnerPos(LivingEntity owner, LivingEntity target, double dist) {
        Vec3 away;
        if (target != null) {
            away = owner.position().subtract(target.position()).normalize();
        } else {
            float yaw = (float) Math.toRadians(owner.getYRot());
            away = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        }
        return owner.position().add(away.scale(dist));
    }
}
