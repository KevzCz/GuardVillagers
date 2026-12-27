package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.common.ai.HolyZoneHelper;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public abstract class BaseZoneGoal extends Goal {
    protected static final UniformInt PATH_DELAY = TimeUtil.rangeOfSeconds(1, 2);
    protected static final float DEFAULT_ZONE_RADIUS = 5.0F;

    protected final GuardEntity guard;
    protected final double speed;
    protected final double searchRange;

    protected Marker zoneRef;
    protected float zoneRadius;
    protected UUID zoneId;
    protected Vec3 zoneAnchor;

    protected int updatePathDelay;
    protected int stuckTicks;
    protected int progressCheckTick;
    protected Vec3 progressPos;

    public BaseZoneGoal(GuardEntity guard, double speed, double searchRange) {
        this.guard = guard;
        this.speed = speed;
        this.searchRange = searchRange;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    protected void resetTracking() {
        updatePathDelay = 0;
        stuckTicks = 0;
        progressCheckTick = 0;
        progressPos = guard.position();
        zoneRef = null;
        zoneAnchor = null;
        zoneId = null;
    }

    protected boolean findAndCacheZone() {
        if (zoneRef == null || !zoneRef.isAlive()) {
            Marker zone = HolyZoneHelper.findNearby(guard, searchRange);
            if (zone == null) return false;

            zoneRef = zone;
            zoneRadius = HolyZoneHelper.radiusOf(zone, DEFAULT_ZONE_RADIUS);
            zoneId = zone.getUUID();
            zoneAnchor = null;
            return true;
        }
        return true;
    }

    protected boolean isInsideZone() {
        return zoneRef != null && HolyZoneHelper.inside(guard, zoneRef, zoneRadius);
    }

    protected boolean moveTowardsZone() {
        if (--updatePathDelay <= 0) {
            HolyZoneHelper.steerTowardsIfOutside(guard, zoneRef, zoneRadius, speed);
            updatePathDelay = PATH_DELAY.sample(guard.getRandom());
            return true;
        }
        return false;
    }

    protected boolean moveToPosition(Vec3 pos) {
        if (--updatePathDelay <= 0) {
            guard.getNavigation().moveTo(pos.x, pos.y, pos.z, speed);
            updatePathDelay = PATH_DELAY.sample(guard.getRandom());
            return true;
        }
        return false;
    }

    protected void lookAtTarget(LivingEntity target) {
        if (target != null) {
            guard.lookAt(target, 30.0F, 30.0F);
        } else if (zoneRef != null) {
            Vec3 center = zoneRef.position();
            guard.getLookControl().setLookAt(center.x, center.y, center.z);
        }
    }

    protected void progressWatchdog() {
        int age = guard.tickCount;

        if (progressCheckTick == 0) {
            progressCheckTick = age;
            progressPos = guard.position();
            return;
        }

        if (age - progressCheckTick >= 20) {
            double moved2 = guard.position().distanceToSqr(progressPos);
            if (moved2 < 0.05D) {
                stuckTicks += 20;
            } else {
                stuckTicks = Math.max(0, stuckTicks - 10);
            }
            progressCheckTick = age;
            progressPos = guard.position();
        }

        if (stuckTicks > 80) {
            onProgressWatchdogTimeout();
        }
    }

    protected void onProgressWatchdogTimeout() {
        guard.getNavigation().stop();
    }

    protected Vec3 computeBestAnchor(Marker zone, float radius) {
        Vec3 center = zone.position();
        double anchorY = guard.getY();
        double margin = 0.75D;

        Vec3[] seeds = {
                new Vec3(center.x, anchorY, center.z),
                new Vec3(center.x + 0.75, anchorY, center.z),
                new Vec3(center.x - 0.75, anchorY, center.z),
                new Vec3(center.x, anchorY, center.z + 0.75),
                new Vec3(center.x, anchorY, center.z - 0.75),
                new Vec3(center.x + 1.25, anchorY, center.z + 0.25),
                new Vec3(center.x - 1.25, anchorY, center.z - 0.25),
                new Vec3(center.x + 0.25, anchorY, center.z - 1.25),
                new Vec3(center.x - 0.25, anchorY, center.z + 1.25)
        };

        double maxR2 = Math.max(0.0D, (radius - margin) * (radius - margin));
        Vec3 best = null;
        double bestD2 = Double.MAX_VALUE;

        for (Vec3 p : seeds) {
            if (center.distanceToSqr(p) > maxR2) continue;
            if (!isSpotFree(p)) continue;

            double d2 = center.distanceToSqr(p);
            if (d2 < bestD2) {
                bestD2 = d2;
                best = p;
            }
        }

        if (best != null) return best;

        for (int ring = 1; ring <= 3; ring++) {
            double step = 0.75D;
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.abs(dx) != ring && Math.abs(dz) != ring) continue;

                    Vec3 p = new Vec3(
                            center.x + dx * step,
                            anchorY,
                            center.z + dz * step
                    );

                    if (center.distanceToSqr(p) > maxR2) continue;
                    if (!isSpotFree(p)) continue;

                    double d2 = center.distanceToSqr(p);
                    if (d2 < bestD2) {
                        bestD2 = d2;
                        best = p;
                    }
                }
            }
            if (best != null) break;
        }

        return best;
    }

    protected boolean isSpotFree(Vec3 pos) {
        double w = guard.getBbWidth();
        double h = guard.getBbHeight();
        AABB box = new AABB(
                pos.x - w * 0.5, pos.y, pos.z - w * 0.5,
                pos.x + w * 0.5, pos.y + h, pos.z + w * 0.5
        );

        if (!guard.level().noCollision(box)) return false;

        List<LivingEntity> others = guard.level().getEntitiesOfClass(
                LivingEntity.class,
                box.inflate(0.15D, 0.0D, 0.15D),
                e -> e.isAlive() && e != guard
        );

        return others.isEmpty();
    }
}