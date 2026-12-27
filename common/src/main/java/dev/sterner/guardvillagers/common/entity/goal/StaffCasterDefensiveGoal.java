package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.common.ai.CombatMovementHelper;
import dev.sterner.guardvillagers.common.ai.GuardCombatRole;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import java.util.EnumSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Staff/mage backline behavior when all combat magic is on cooldown.
 * Strafes and holds range; only swings when the enemy closes in (like a crossbow kick).
 */
public class StaffCasterDefensiveGoal extends Goal {

    private static final float MAX_TURN_DEGREES = 30.0F;
    private static final int CLOSE_IN_REPATH_TICKS = 10;
    private static final double CLOSE_IN_SPEED = 0.8D;

    private final GuardEntity guard;
    private int seeTime;
    private int updatePathDelay;
    private int staffBashCooldown;

    public StaffCasterDefensiveGoal(GuardEntity guard) {
        this.guard = guard;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return shouldHoldDefensiveLine();
    }

    @Override
    public boolean canContinueToUse() {
        return shouldHoldDefensiveLine();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        seeTime = 0;
        updatePathDelay = 0;
        guard.setAggressive(true);
    }

    @Override
    public void stop() {
        seeTime = 0;
        updatePathDelay = 0;
        guard.setAggressive(false);
    }

    @Override
    public void tick() {
        LivingEntity target = guard.getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }

        if (staffBashCooldown > 0) {
            staffBashCooldown--;
        }

        if (guard.magic().shouldCloseInToCast(target)) {
            guard.getLookControl().setLookAt(target, MAX_TURN_DEGREES, MAX_TURN_DEGREES);
            if (--updatePathDelay <= 0) {
                updatePathDelay = CLOSE_IN_REPATH_TICKS;
                guard.getNavigation().moveTo(target, CLOSE_IN_SPEED);
            }
            return;
        }

        boolean canSee = guard.getSensing().hasLineOfSight(target);
        var movement = CombatMovementHelper.applyStaffDefensiveMovement(
                guard, target, canSee, seeTime, updatePathDelay);
        seeTime = movement.seeTime();
        updatePathDelay = movement.updatePathDelay();

        if (staffBashCooldown <= 0 && guard.isWithinMeleeAttackRange(target) && !guard.isSpellCastBusy()) {
            staffBashCooldown = 20;
            guard.releaseUsingItem();
            if (guard.shieldCoolDown == 0) {
                guard.shieldCoolDown = 8;
            }
            guard.swing(InteractionHand.MAIN_HAND);
            guard.doHurtTarget(target);
        }
    }

    private boolean shouldHoldDefensiveLine() {
        if (guard.isSpellCastBusy() || guard.isEating() || guard.isBlocking()) {
            return false;
        }
        if (GuardItemTags.isSpellbladeWeapon(guard.getMainHandItem())) {
            return false;
        }
        if (GuardCombatRole.isDedicatedSupport(guard)) {
            return false;
        }
        var manager = guard.magic();
        if (!manager.shouldUseProjectileCasting() || manager.hasCastablePhysicalMeleeSpell()) {
            return false;
        }
        LivingEntity target = guard.getTarget();
        return isHostileCombatTarget(target) && !manager.hasAnyCastableCombatMagic(target);
    }

    private boolean isHostileCombatTarget(LivingEntity target) {
        return target != null && target.isAlive() && guard.canAttack(target);
    }
}
