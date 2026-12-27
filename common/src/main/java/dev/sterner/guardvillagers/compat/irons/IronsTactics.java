package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.ai.GuardAllies;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardTargeting;
import io.redspace.ironsspellbooks.api.entity.IMagicEntity;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.util.RaycastBuilder;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.effect.MagicMobEffect;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import io.redspace.ironsspellbooks.entity.spells.ice_tomb.IceTombEntity;
import io.redspace.ironsspellbooks.entity.spells.root.PreventDismount;
import io.redspace.ironsspellbooks.spells.blood.SacrificeSpell;
import net.minecraft.SharedConstants;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

final class IronsTactics {

    private static final float COUNTER_AIM_ASSIST = 0.35F;
    private static final int COUNTER_LEAD_TICKS = 3;
    private static final int LASTING_SPELL_TICKS = SharedConstants.TICKS_PER_SECOND;
    private static final float LAST_RESORT_HEALTH = 0.35F;
    private static final int UNDER_ATTACK_TICKS = 5 * SharedConstants.TICKS_PER_SECOND;
    private static final float SACRIFICE_AIM_ASSIST = 0.25F;
    private static final float SACRIFICE_HEALTH_SHARE = 0.5F;
    private static final float SACRIFICE_DEFAULT_RADIUS = 3.0F;
    private static final float FALLING_SUMMON_HEALTH = 0.5F;
    private static final int LEAVING_SUMMON_TICKS = 5 * SharedConstants.TICKS_PER_SECOND;
    private static final int CROWD = 2;

    private enum CounterCause { LASTING_SPELL, EMPOWERED, SUMMON, TRAPPED_ALLY, CASTING }

    private record CounterOption(Entity entity, CounterCause cause) {}

    private final GuardEntity guard;
    private final GuardRecasts recasts;

    IronsTactics(GuardEntity guard, GuardRecasts recasts) {
        this.guard = guard;
        this.recasts = recasts;
    }

    static Vec3 aimPoint(Entity aim) {
        return aim instanceof LivingEntity ? aim.getEyePosition() : aim.getBoundingBox().getCenter();
    }

    Optional<Entity> findCounterTarget() {
        double range = IronsSpellRole.COUNTER.sharedReach();
        return guard.level().getEntities(guard, guard.getBoundingBox().inflate(range), Utils::validAntiMagicTarget).stream()
                .map(entity -> new CounterOption(entity, counterCause(entity)))
                .filter(option -> option.cause() != null)
                .sorted(Comparator.comparing(CounterOption::cause).reversed()
                        .thenComparingDouble(option -> guard.distanceToSqr(option.entity())))
                .map(CounterOption::entity)
                .filter(entity -> isFirstInLine(entity, range, COUNTER_AIM_ASSIST, Utils::validAntiMagicTarget))
                .findFirst();
    }

    @Nullable
    private CounterCause counterCause(Entity entity) {
        if (isTrappingAlly(entity)) {
            return CounterCause.TRAPPED_ALLY;
        }
        if (entity instanceof LivingEntity living) {
            if (!isThreat(living)) {
                return null;
            }
            if (isMidCast(living)) {
                return CounterCause.CASTING;
            }
            if (living instanceof IMagicSummon) {
                return CounterCause.SUMMON;
            }
            return isEmpowered(living) ? CounterCause.EMPOWERED : null;
        }
        return entity.tickCount >= LASTING_SPELL_TICKS && entity instanceof TraceableEntity spell
                && spell.getOwner() instanceof LivingEntity caster && isThreat(caster) ? CounterCause.LASTING_SPELL : null;
    }

    private boolean isTrappingAlly(Entity entity) {
        return entity instanceof PreventDismount trap && entity.getFirstPassenger() instanceof LivingEntity held
                && !trap.canEntityDismount(held) && GuardAllies.isAlly(guard, held);
    }

    private static boolean isMidCast(LivingEntity living) {
        MagicData cast = null;
        if (living instanceof IMagicEntity caster) {
            cast = caster.getMagicData();
        } else if (living instanceof ServerPlayer player) {
            cast = MagicData.getPlayerMagicData(player);
        }
        return cast != null && cast.isCasting() && cast.getCastDurationRemaining() > COUNTER_LEAD_TICKS;
    }

    private static boolean isEmpowered(LivingEntity living) {
        return living.getActiveEffects().stream().map(effect -> effect.getEffect().value())
                .anyMatch(effect -> effect instanceof MagicMobEffect && effect.isBeneficial());
    }

    private boolean isThreat(LivingEntity living) {
        return living.isAlive() && guard.canAttack(living)
                && (living == guard.getTarget() || GuardTargeting.isThreateningAlly(guard, living));
    }

    boolean needsLastResort() {
        return !guard.isPassenger() && guard.getHealth() <= guard.getMaxHealth() * LAST_RESORT_HEALTH && isUnderAttack();
    }

    private boolean isUnderAttack() {
        LivingEntity attacker = guard.getLastHurtByMob();
        return attacker != null && attacker.isAlive()
                && guard.tickCount - guard.getLastHurtByMobTimestamp() < UNDER_ATTACK_TICKS;
    }

    void leaveShelterWhenHealed() {
        if (guard.getHealth() >= guard.getMaxHealth() && guard.getVehicle() instanceof IceTombEntity tomb
                && tomb.getOwner() == guard) {
            guard.stopRiding();
        }
    }

    Optional<LivingEntity> findSacrifice(AbstractSpell spell, int level) {
        if (!(guard.level() instanceof ServerLevel world)) {
            return Optional.empty();
        }
        double range = IronsSpellRole.SACRIFICE.sharedReach();
        for (UUID id : SummonManager.getSummons(guard)) {
            if (world.getEntity(id) instanceof LivingEntity summon && summon.isAlive()
                    && isWorthSacrificing(summon, spell, level)
                    && isFirstInLine(summon, range, SACRIFICE_AIM_ASSIST, this::isOwnSummon)) {
                return Optional.of(summon);
            }
        }
        return Optional.empty();
    }

    private boolean isWorthSacrificing(LivingEntity summon, AbstractSpell spell, int level) {
        float radius = spell instanceof SacrificeSpell sacrifice ? sacrifice.getRadius(summon) : SACRIFICE_DEFAULT_RADIUS;
        AABB blast = AABB.ofSize(summon.getBoundingBox().getCenter(), radius, radius, radius);
        List<LivingEntity> caught = guard.level().getEntitiesOfClass(LivingEntity.class, blast, entity -> entity != summon);
        if (caught.stream().anyMatch(entity -> entity == guard || GuardTargeting.isProtectedAlly(guard, entity) && !isOwnSummon(entity))) {
            return false;
        }
        List<LivingEntity> foes = caught.stream().filter(this::isFoe).toList();
        if (foes.isEmpty()) {
            return false;
        }
        float damage = summon.getHealth() * SACRIFICE_HEALTH_SHARE
                + (spell instanceof SacrificeSpell sacrifice ? sacrifice.getDamage(level, guard) : 0.0F);
        return foes.size() >= CROWD
                || summon.getHealth() <= summon.getMaxHealth() * FALLING_SUMMON_HEALTH
                || isLeavingSoon(summon)
                || foes.stream().anyMatch(foe -> foe.getHealth() <= damage);
    }

    private boolean isFoe(LivingEntity entity) {
        return entity == guard.getTarget() || entity instanceof Mob && guard.canAttack(entity);
    }

    private boolean isOwnSummon(Entity entity) {
        return entity instanceof IMagicSummon summon && summon.getSummoner() == guard;
    }

    private boolean isLeavingSoon(LivingEntity summon) {
        return recasts.active().stream().anyMatch(recast -> recast.summons() != null
                && recast.summons().getSummons().contains(summon.getUUID())
                && recast.getTicksRemaining() <= LEAVING_SUMMON_TICKS);
    }

    private boolean isFirstInLine(Entity aim, double range, float aimAssist, Predicate<Entity> filter) {
        Vec3 eyes = guard.getEyePosition();
        Vec3 reach = aimPoint(aim).subtract(eyes).normalize().scale(range);
        return RaycastBuilder.begin(guard.level(), guard)
                .start(eyes)
                .end(eyes.add(reach))
                .checkForBlocks(true)
                .bbInflation(aimAssist)
                .filter(filter)
                .build() instanceof EntityHitResult hit && hit.getEntity() == aim;
    }
}
