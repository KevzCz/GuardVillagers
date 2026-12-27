package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.common.ai.GuardAllies;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public abstract class BaseHealerGoal extends BaseSpellGoal {
    protected static final float HEAL_CLUSTER_RADIUS = 6.0F;

    protected BaseHealerGoal(GuardEntity guard) {
        super(guard);
    }

    protected LivingEntity findBestHealableAlly(float radius, float capFrac) {
        AABB box = guard.getBoundingBox().inflate(radius);
        List<LivingEntity> allies = guard.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> isAlly(guard, e) && (e.getHealth() / e.getMaxHealth()) < capFrac
        );

        if ((guard.getHealth() / guard.getMaxHealth()) < capFrac) {
            allies.add(guard);
        }

        if (allies.isEmpty()) return null;

        return allies.stream()
                .min(Comparator.comparingDouble(a -> a.getHealth() / a.getMaxHealth()))
                .orElse(null);
    }

    protected LivingEntity findBestHealableGuardAlly(float radius, float capFrac) {
        AABB box = guard.getBoundingBox().inflate(radius);
        List<GuardEntity> guards = guard.level().getEntitiesOfClass(
                GuardEntity.class, box,
                g -> g.isAlive() && g != guard && (g.getHealth() / g.getMaxHealth()) < capFrac
        );

        if ((guard.getHealth() / guard.getMaxHealth()) < capFrac) {
            guards.add(guard);
        }

        if (guards.isEmpty()) return null;

        return guards.stream()
                .min(Comparator.comparingDouble(a -> a.getHealth() / a.getMaxHealth()))
                .orElse(null);
    }

    protected Cluster findHurtAllyCluster(float searchRadius) {
        AABB box = guard.getBoundingBox().inflate(searchRadius);
        List<LivingEntity> hurtAllies = guard.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> isAlly(guard, e) && e.getHealth() < e.getMaxHealth()
        );

        if (hurtAllies.isEmpty()) return Cluster.invalid();

        LivingEntity seed = hurtAllies.stream()
                .min(Comparator.comparingDouble(a -> a.getHealth() / a.getMaxHealth()))
                .orElse(null);

        if (seed == null) return Cluster.invalid();

        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (LivingEntity a : hurtAllies) {
            if (a.distanceToSqr(seed) <= (HEAL_CLUSTER_RADIUS * HEAL_CLUSTER_RADIUS)) {
                sum = sum.add(a.position());
                count++;
            }
        }

        if (count == 0) return Cluster.invalid();

        return new Cluster(true, sum.scale(1.0 / count), count);
    }

    protected Cluster findHurtGuardCluster(float searchRadius) {
        AABB box = guard.getBoundingBox().inflate(searchRadius);
        List<GuardEntity> hurtGuards = guard.level().getEntitiesOfClass(
                GuardEntity.class, box,
                g -> g.isAlive() && g.getHealth() < g.getMaxHealth()
        );

        if (guard.getHealth() < guard.getMaxHealth() && !hurtGuards.contains(guard)) {
            hurtGuards.add(guard);
        }

        if (hurtGuards.isEmpty()) return Cluster.invalid();

        GuardEntity seed = hurtGuards.stream()
                .min(Comparator.comparingDouble(a -> a.getHealth() / a.getMaxHealth()))
                .orElse(null);

        if (seed == null) return Cluster.invalid();

        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (GuardEntity a : hurtGuards) {
            if (a.distanceToSqr(seed) <= (HEAL_CLUSTER_RADIUS * HEAL_CLUSTER_RADIUS)) {
                sum = sum.add(a.position());
                count++;
            }
        }

        if (count == 0) return Cluster.invalid();

        return new Cluster(true, sum.scale(1.0 / count), count);
    }

    protected boolean hasHurtAllyNearby(float radius) {
        if (guard.getHealth() < guard.getMaxHealth()) return true;

        AABB box = guard.getBoundingBox().inflate(radius);
        return !guard.level().getEntitiesOfClass(
                LivingEntity.class, box,
                e -> isAlly(guard, e) && e.getHealth() < e.getMaxHealth()
        ).isEmpty();
    }

    protected static boolean isOwnerPet(GuardEntity self, LivingEntity e) {
        return GuardAllies.isOwnerPet(self, e);
    }

    public static boolean isAlly(GuardEntity self, LivingEntity e) {
        return GuardAllies.isAlly(self, e);
    }

    protected static class Cluster {
        public final boolean valid;
        public final Vec3 center;
        public final int size;

        Cluster(boolean v, Vec3 c, int s) {
            valid = v;
            center = c;
            size = s;
        }

        static Cluster invalid() {
            return new Cluster(false, Vec3.ZERO, 0);
        }
    }
}