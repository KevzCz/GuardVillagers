package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MultiTargetEntityCastData;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.wall_of_fire.WallOfFireEntity;
import io.redspace.ironsspellbooks.particle.ZapParticleOption;
import io.redspace.ironsspellbooks.spells.ender.TeleportSpell;
import io.redspace.ironsspellbooks.spells.fire.WallOfFireSpell;
import io.redspace.ironsspellbooks.spells.lightning.ThunderStepSpell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

final class GuardRecastEffects {

    private static final double WALL_HALF_LENGTH = 5.0D;
    private static final int WALL_MIN_ANCHORS = 2;
    private static final int ORB_FLIGHT_TICKS = 25;
    private static final double THUNDER_STEP_RANGE = 32.0D;
    private static final double ZAP_WIDTH = 1.0D;
    private static final int ZAP_BOLTS = 4;

    private GuardRecastEffects() {}

    static void finish(GuardEntity guard, AbstractSpell spell, GuardRecast recast, RecastResult result) {
        if (!(guard.level() instanceof ServerLevel level)) {
            return;
        }
        if (spell instanceof WallOfFireSpell wallOfFire && recast.getCastData() instanceof WallOfFireSpell.FireWallData wall) {
            if (!result.isFailure()) {
                raiseFireWall(level, guard, wallOfFire, recast, wall);
            }
        } else if (spell instanceof ThunderStepSpell && orbOf(guard, recast) instanceof Entity orb) {
            if (result.isSuccess()) {
                stepToOrb(level, guard, spell, recast.getSpellLevel(), orb);
            }
            orb.discard();
        }
    }

    private static void raiseFireWall(ServerLevel level, GuardEntity guard, WallOfFireSpell spell, GuardRecast recast,
                                      WallOfFireSpell.FireWallData wall) {
        if (wall.anchorPoints.size() < WALL_MIN_ANCHORS) {
            spell.addAnchor(wall, level, guard, recast);
        }
        WallOfFireEntity flames = new WallOfFireEntity(level, guard, wall.anchorPoints,
                spell.getSpellPower(recast.getSpellLevel(), guard));
        flames.setPos(wall.anchorPoints.getFirst());
        level.addFreshEntity(flames);
    }

    @Nullable
    static Vec3 wallAnchorAim(GuardEntity guard, AbstractSpell spell, Entity target, @Nullable GuardRecast recast) {
        if (!(spell instanceof WallOfFireSpell)) {
            return null;
        }
        int placed = recast != null && recast.getCastData() instanceof WallOfFireSpell.FireWallData wall ? wall.anchorPoints.size() : 0;
        Vec3 toTarget = target.position().subtract(guard.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        Vec3 alongWall = new Vec3(-toTarget.z, 0.0D, toTarget.x);
        return target.position().add(alongWall.scale(WALL_HALF_LENGTH * (placed - 1)));
    }

    static boolean isReadyToFollowUp(GuardEntity guard, AbstractSpell spell, GuardRecast recast, LivingEntity target) {
        if (!(spell instanceof ThunderStepSpell)) {
            return true;
        }
        Entity orb = orbOf(guard, recast);
        return orb == null || orb.tickCount >= ORB_FLIGHT_TICKS || orb.distanceToSqr(guard) >= target.distanceToSqr(guard);
    }

    static boolean followsUpAnywhere(AbstractSpell spell) {
        return spell instanceof ThunderStepSpell;
    }

    @Nullable
    private static Entity orbOf(GuardEntity guard, GuardRecast recast) {
        if (guard.level() instanceof ServerLevel level && recast.getCastData() instanceof MultiTargetEntityCastData thrown
                && !thrown.getTargets().isEmpty()) {
            return level.getEntity(thrown.getTargets().getFirst());
        }
        return null;
    }

    private static void stepToOrb(ServerLevel level, GuardEntity guard, AbstractSpell spell, int spellLevel, Entity orb) {
        Vec3 from = guard.position();
        Vec3 to = TeleportSpell.solveTeleportDestination(level, guard, orb.blockPosition(), orb.position());
        if (!to.closerThan(from, THUNDER_STEP_RANGE)) {
            return;
        }
        zapBetween(level, guard, spell, spellLevel, from, to);
        guard.stopRiding();
        Utils.handleSpellTeleport(spell, guard, to);
        guard.resetFallDistance();
    }

    private static void zapBetween(ServerLevel level, GuardEntity guard, AbstractSpell spell, int spellLevel, Vec3 from, Vec3 to) {
        Vec3 chest = new Vec3(0.0D, guard.getBbHeight() / 2.0D, 0.0D);
        Vec3 start = from.add(chest);
        Vec3 end = to.add(chest);
        AABB path = guard.getBoundingBox().expandTowards(to.subtract(from)).inflate(ZAP_WIDTH);
        List<LivingEntity> struck = level.getEntitiesOfClass(LivingEntity.class, path,
                entity -> guard.canAttack(entity) && isCrossed(entity.getBoundingBox().inflate(ZAP_WIDTH), start, end));
        float damage = spell.getSpellPower(spellLevel, guard);
        struck.forEach(entity -> DamageSources.applyDamage(entity, damage, spell.getDamageSource(guard)));
        for (int bolt = 0; bolt < ZAP_BOLTS; bolt++) {
            double height = guard.getBbHeight() * (bolt + 1) / (ZAP_BOLTS + 1);
            level.sendParticles(new ZapParticleOption(to.add(0.0D, height, 0.0D)), from.x, from.y + height, from.z,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static boolean isCrossed(AABB box, Vec3 start, Vec3 end) {
        return box.contains(start) || box.clip(start, end).isPresent();
    }
}
