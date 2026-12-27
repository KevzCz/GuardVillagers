package dev.sterner.guardvillagers.common.ai;

import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HolyZoneHelper {
    public static final boolean DEBUG = false;

    private HolyZoneHelper() {}

    public static Marker findNearby(GuardEntity guard, double range) {
        List<Marker> markers = guard.level().getEntitiesOfClass(
                Marker.class,
                new AABB(guard.blockPosition()).inflate(range),
                m -> m.isAlive() && m.getTags().contains("guard_priest_zone")
        );
        if (markers.isEmpty()) return null;

        Marker bestBarrier = null, bestHeal = null;
        for (Marker m : markers) {
            var tags = m.getTags();
            if (tags.contains("zone:barrier")) {
                if (bestBarrier == null || guard.distanceToSqr(m) < guard.distanceToSqr(bestBarrier))
                    bestBarrier = m;
            } else if (tags.contains("zone:healing")) {
                if (bestHeal == null || guard.distanceToSqr(m) < guard.distanceToSqr(bestHeal))
                    bestHeal = m;
            }
        }

        Marker found = bestBarrier != null ? bestBarrier : bestHeal;
        if (DEBUG && found != null && guard.tickCount % 20 == 0) {
            ensureDebugVisuals(found, radiusOf(found, 5.0F));
            debugParticles(guard.level(), found, radiusOf(found, 5.0F));
        }
        return found;
    }

    public static float radiusOf(Marker m, float def) {
        for (String t : m.getTags()) {
            if (t.startsWith("r:")) {
                try { return Float.parseFloat(t.substring(2)); } catch (Exception ignored) {}
            }
        }
        return def;
    }

    public static boolean inside(GuardEntity g, Marker m, float r) {
        return g.distanceToSqr(m) <= (double)(r * r);
    }

    /** While outside, gently path toward the marker without blocking other goals. */
    public static void steerTowardsIfOutside(GuardEntity guard, Marker m, float r, double speed) {
        if (!inside(guard, m, r)) {
            guard.getNavigation().moveTo(m, speed);
            if (DEBUG) debugLog(guard, "Steering TOWARD holy zone (r=" + r + ") at " + fmt(m.position()));
        }
    }

    /** Inside the zone, damp strafing drift near the rim. */
    public static void softLeashInside(GuardEntity guard, Marker m, float r) {
        if (!inside(guard, m, r)) return;
        double d2 = guard.distanceToSqr(m);
        double rim2 = r * r;
        if (DEBUG) debugLog(guard, "Inside holy zone (d^2=" + round(d2) + " / r^2=" + round(rim2) + ")");
        if (d2 > rim2 * 0.55) {
            guard.getNavigation().moveTo(m, 1.15D);
            guard.getMoveControl().strafe(0.0F, 0.0F);
            if (DEBUG) debugLog(guard, "Near rim; biasing inward to " + fmt(m.position()));
        }
    }


    /** Hard stop while inside. */
    public static boolean stopInside(GuardEntity guard, Marker m, float r) {
        if (inside(guard, m, r)) {
            guard.getNavigation().stop();
            guard.getMoveControl().strafe(0.0F, 0.0F);
            return true;
        }
        return false;
    }

    /* ---------- DEBUG VISUALS ---------- */

    private static void ensureDebugVisuals(Marker m, float r) {
        if (!DEBUG) return;
        if (!m.hasCustomName()) {
            m.setCustomName(Component.literal("HolyZone r=" + r));
            m.setCustomNameVisible(true);
        }
        m.setGlowingTag(true);
    }

    private static void debugParticles(Level w, Marker m, float r) {
        if (!DEBUG) return;
        if (!(w instanceof ServerLevel sw)) return;

        int points = 32;
        double y = m.getY() + 0.05;
        for (int i = 0; i < points; i++) {
            double ang = (Math.PI * 2.0) * (i / (double) points);
            double x = m.getX() + r * Math.cos(ang);
            double z = m.getZ() + r * Math.sin(ang);
            sw.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, x, y, z, 1, 0, 0, 0, 0);
        }
    }

    public static void debugLog(GuardEntity guard, String msg) {
        if (!DEBUG) return;
        String name = guard.getName() != null ? guard.getName().getString() : ("Guard#" + guard.getId());
        GuardVillagers.LOGGER.info("[HolyZone] " + name + " -> " + msg);
    }

    private static String fmt(Vec3 v) {
        return String.format("(%.1f, %.1f, %.1f)", v.x, v.y, v.z);
    }

    private static String round(double d) {
        return String.format("%.2f", d);
    }
}
