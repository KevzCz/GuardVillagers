package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.common.ai.CombatMovementHelper;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import dev.sterner.guardvillagers.common.magic.GuardRangedSpellWeaving;
import dev.sterner.guardvillagers.common.magic.GuardSpellGoalInfo;
import dev.sterner.guardvillagers.common.magic.RangedWeaponHandle;
import dev.sterner.guardvillagers.common.magic.RangedWeaponKind;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.BowItem;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class RangedBowAttackPassiveGoal<T extends GuardEntity & RangedAttackMob> extends Goal implements GuardSpellGoalInfo {
    private static final int FULL_DRAW_TICKS = 30;
    private static final int LOST_SIGHT_REDRAW_TICKS = -60;

    private final T actor;
    private final double speed;
    private final float squaredRange;
    @Nullable
    private GuardRangedSpellWeaving weaving;

    private int cooldown = 0;
    private int targetSeeingTicker = 0;
    private int combatTicks = -1;
    private boolean movingToLeft = false;
    private boolean backward = false;

    public RangedBowAttackPassiveGoal(T actor, double speed, int attackInterval, float range) {
        this.actor = actor;
        this.speed = speed;
        this.squaredRange = range * range;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private GuardRangedSpellWeaving weaving() {
        if (weaving == null) {
            weaving = actor.magic().rangedWeaving(RangedWeaponKind.BOW, new RangedWeaponHandle() {
                @Override
                public void draw() {
                    actor.startUsingItem(InteractionHand.MAIN_HAND);
                }

                @Override
                public void release() {
                    actor.stopUsingItem();
                }

                @Override
                public void clearCharge() {
                }
            });
        }
        return weaving;
    }

    @Override
    public boolean canUse() {
        if (actor.isCastingMeleeSpell()) {
            return false;
        }
        return actor.getTarget() != null && isHoldingBow();
    }

    @Override
    public boolean canContinueToUse() {
        if (actor.isCastingMeleeSpell()) {
            return false;
        }
        return canUse() || !actor.getNavigation().isDone();
    }

    @Override
    public void start() {
        actor.setAggressive(true);
    }

    @Override
    public void stop() {
        actor.releaseUsingItem();
        weaving().cancel(true);
        actor.setAggressive(false);
        actor.stopUsingItem();
    }

    @Override
    public void tick() {
        LivingEntity target = actor.getTarget();
        if (target == null || !target.isAlive()) return;

        updateBowMovement(target);

        GuardRangedSpellWeaving spells = weaving();
        if (spells.isCasting()) {
            actor.getLookControl().setLookAt(target, 30.0F, 30.0F);
            maintainBowDrawDuringSpell();
            if (spells.tickCast(target)) {
                cooldown = spells.postCastDelay();
            }
            return;
        }

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        if (!actor.isCastingSpell() && actor.getSensing().hasLineOfSight(target) && spells.tryStart(target)) {
            if (!spells.isCasting()) {
                cooldown = spells.postCastDelay();
            }
            return;
        }

        if (actor.isUsingItem()) {
            handleBowDrawn(target);
        } else if (targetSeeingTicker >= LOST_SIGHT_REDRAW_TICKS) {
            if (!actor.isCastingSpell()) {
                actor.clearTransientVisualClips();
            }
            actor.startUsingItem(InteractionHand.MAIN_HAND);
        }
    }

    @Nullable
    @Override
    public String getActiveSpellLabel() {
        return weaving == null ? null : weaving.getActiveSpellLabel();
    }

    private void updateBowMovement(LivingEntity target) {
        var mv = CombatMovementHelper.applyBowOrbitMovement(
                actor, target, this.speed, this.squaredRange,
                this.targetSeeingTicker, this.combatTicks,
                this.movingToLeft, this.backward
        );

        this.targetSeeingTicker = mv.targetSeeingTicker();
        this.combatTicks = mv.combatTicks();
        this.movingToLeft = mv.movingToLeft();
        this.backward = mv.backward();
    }

    private void handleBowDrawn(LivingEntity target) {
        int useTime = actor.getTicksUsingItem();
        boolean canSee = actor.getSensing().hasLineOfSight(target);

        if (!canSee || useTime < FULL_DRAW_TICKS) return;

        actor.stopUsingItem();
        actor.performRangedAttack(target, BowItem.getPowerForTime(useTime));
    }

    private void maintainBowDrawDuringSpell() {
        if (!actor.isUsingItem()) {
            actor.startUsingItem(InteractionHand.MAIN_HAND);
        }
    }

    private boolean isHoldingBow() {
        return GuardItemTags.isBowLikeWeapon(actor.getMainHandItem());
    }
}
