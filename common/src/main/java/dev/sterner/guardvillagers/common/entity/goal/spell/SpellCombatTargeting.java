package dev.sterner.guardvillagers.common.entity.goal.spell;

import dev.sterner.guardvillagers.compat.spellengine.GuardEngineDelivery;
import dev.sterner.guardvillagers.common.debug.GuardDebugManager;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardTargeting;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.internals.SpellExecution;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.impact.SpellImpacts;
import net.spell_engine.internals.target.SpellIntents;
import net.spell_engine.internals.target.EntityRelations;
import net.spell_engine.internals.target.SpellTarget;
import net.spell_engine.utils.TargetHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class SpellCombatTargeting {

    private static final float DEFAULT_BEAM_RANGE = 32.0f;
    private static final float DEFAULT_MELEE_RANGE = 3.0f;
    private static final double IMPACT_LERP = 0.01;

    private SpellCombatTargeting() {}

    

    @Nullable
    public static LivingEntity resolveHostileCastTarget(GuardEntity guard, float range) {
        double rangeSq = range * range;
        LivingEntity current = guard.getTarget();
        if (GuardTargeting.isVisibleCurrentTarget(guard, current, rangeSq)) {
            return current;
        }

        AABB searchBox = guard.getBoundingBox().inflate(range);
        LivingEntity nearest = null;
        double nearestSq = rangeSq;
        for (LivingEntity entity : guard.level().getEntitiesOfClass(LivingEntity.class, searchBox,
                candidate -> GuardTargeting.isVisibleHostileTarget(guard, candidate, rangeSq))) {
            double distSq = guard.distanceToSqr(entity);
            if (distSq < nearestSq) {
                nearestSq = distSq;
                nearest = entity;
            }
        }

        return nearest;
    }

    static float searchRange(LivingEntity caster, Holder<Spell> entry) {
        float range = SpellParameters.getMaxRange(caster, entry);
        if (range <= 0) {
            range = entry.value().target.type == Spell.Target.Type.BEAM ? DEFAULT_BEAM_RANGE : DEFAULT_MELEE_RANGE;
        }
        return range * caster.getScale();
    }

    static Vec3 casterCenter(LivingEntity caster) {
        return caster.position().add(0, caster.getBbHeight() / 2.0, 0);
    }

    static Vec3 impactPosition(LivingEntity target, Vec3 casterCenter) {
        return target.position()
                .add(0, target.getBbHeight() / 2.0, 0)
                .lerp(casterCenter, IMPACT_LERP);
    }

    static Spell.Target.Area targetArea(Spell spell) {
        return spell.target != null && spell.target.area != null
                ? spell.target.area
                : new Spell.Target.Area();
    }

    static float distanceMultiplier(Spell.Target.Area area, double squaredRange, Vec3 center, LivingEntity target) {
        if (area.distance_dropoff != Spell.Target.Area.DropoffCurve.SQUARED) {
            return 1.0f;
        }
        float mult = (float) ((squaredRange - target.distanceToSqr(center)) / squaredRange);
        return Math.max(mult, 0.0f);
    }

    static List<Entity> resolveSpellTargets(SpellContext context) {
        LivingEntity caster = context.caster();
        Spell spell = context.spell();
        float range = searchRange(caster, context.entry());
        SpellTarget.FocusMode focusMode = SpellIntents.focusMode(spell);
        Predicate<Entity> selectionPredicate = target -> {
            var deliveryIntent = SpellIntents.deliveryIntent(spell);
            boolean intentAllows = deliveryIntent.isPresent()
                    && EntityRelations.actionAllowed(focusMode, deliveryIntent.get(), caster, target);
            for (Spell.Impact impact : spell.impacts) {
                SpellTarget.Intent intent = SpellIntents.impactIntent(impact.action);
                boolean allowed = impact.action.apply_to_caster
                        ? target == caster
                        : EntityRelations.actionAllowed(focusMode, intent, caster, target);
                intentAllows = intentAllows || allowed;
            }
            return intentAllows;
        };

        List<Entity> found = switch (spell.target.type) {
            case AIM -> {
                if (caster instanceof GuardEntity guard) {
                    LivingEntity combatTarget = guard.getTarget();
                    if (combatTarget != null && combatTarget.isAlive()
                            && selectionPredicate.test(combatTarget)
                            && guard.distanceToSqr(combatTarget) <= (double) range * range) {
                        yield List.of(combatTarget);
                    }
                }
                Entity hit = TargetHelper.targetFromRaycast(caster, range, selectionPredicate);
                yield hit != null ? List.of(hit) : List.of();
            }
            case BEAM -> new ArrayList<>(TargetHelper.targetsFromRaycast(caster, range, selectionPredicate));
            case AREA -> {
                var targets = new ArrayList<>(TargetHelper.targetsFromArea(
                        caster, range, targetArea(spell), selectionPredicate));
                if (spell.target.area != null && spell.target.area.include_caster) {
                    targets.add(caster);
                }
                yield targets;
            }
            case CASTER -> List.of(caster);
            default -> List.of();
        };
        return GuardEngineDelivery.nearest(caster, spell, found);
    }

    static int deliverImpacts(SpellContext context,
                              List<Entity> candidates,
                              @Nullable Spell.Target.Area area,
                              Vec3 dropoffCenter,
                              double squaredRange) {
        LivingEntity caster = context.caster();
        Level world = caster.level();
        Vec3 center = casterCenter(caster);
        int hits = 0;

        for (Entity entity : candidates) {
            if (!(entity instanceof LivingEntity target)) {
                continue;
            }

            float distanceMult = area != null
                    ? distanceMultiplier(area, squaredRange, dropoffCenter, target)
                    : 1.0f;
            SpellExecution.ImpactContext impactCtx = context.impactContext()
                    .position(impactPosition(target, center))
                    .distance(distanceMult);

            if (SpellImpacts.performImpacts(
                    world,
                    caster,
                    target,
                    target,
                    context.entry(),
                    context.spell().impacts,
                    impactCtx
            )) {
                hits++;
            }
        }
        return hits;
    }

    static void broadcastHitSummary(GuardEntity guard, Level world, String spellPath,
                                    String deliveryLabel, int hits, int candidates, float range) {
        if (world.isClientSide()) {
            return;
        }
        GuardDebugManager.broadcast(guard,
                "🎯 " + spellPath + " " + deliveryLabel + " → " + hits + "/" + candidates
                        + " hit (r=" + String.format("%.1f", range) + ")",
                hits > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
    }

    static String meleeAttackLabel(GuardEntity guard, Spell.Delivery.Melee.Attack attack) {
        if (attack.id != null && !attack.id.isEmpty()) {
            return attack.id;
        }
        if (attack.animation != null) {
            String animId = GuardCastVisuals.resolveAnimationId(guard, attack.animation);
            if (animId != null) {
                int slash = animId.lastIndexOf('/');
                return slash >= 0 ? animId.substring(slash + 1) : animId;
            }
        }
        return "swing";
    }
}
