package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.common.ai.GuardCombatRole;
import dev.sterner.guardvillagers.common.ai.HolyZoneHelper;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

public class GuardEntityMeleeGoal extends MeleeAttackGoal {
    public final GuardEntity guard;

    public GuardEntityMeleeGoal(GuardEntity guard, double speedIn, boolean useLongMemory) {
        super(guard, speedIn, useLongMemory);
        this.guard = guard;
    }

    @Override
    public boolean canUse() {
        return shouldUseMeleeCombat()
                && !GuardItemTags.isCrossbowLikeWeapon(this.guard.getMainHandItem())
                && this.guard.getTarget() != null
                && !guard.isSpellCastBusy()
                && !this.guard.isEating()
                && super.canUse();
    }

    private boolean shouldUseMeleeCombat() {
        if (GuardItemTags.isSpellbladeWeapon(guard.getMainHandItem())) {
            return false;
        }
        if (GuardCombatRole.isDedicatedSupport(guard)) {
            return false;
        }
        var manager = guard.magic();
        if (manager.hasCastablePhysicalMeleeSpell()) {
            return true;
        }
        // Staff/mage archetypes keep distance; StaffCasterDefensiveGoal handles reactive staff bashes.
        return !manager.shouldUseProjectileCasting();
    }

    @Override
    public boolean canContinueToUse() {
        return super.canContinueToUse()
                && !guard.isSpellCastBusy()
                && this.guard.getTarget() != null;
    }

    @Override
    public void start() {
        super.start();
        guard.setAggressive(true);
    }

    @Override
    public void stop() {
        super.stop();
        guard.setAggressive(false);
    }

    @Override
    public void tick() {
        LivingEntity target = guard.getTarget();
        if (target != null) {
            double distanceSq = guard.distanceToSqr(target);

            guard.lookAt(target, 30.0F, 30.0F);

            if (distanceSq < 1.0D) {
                guard.getMoveControl().strafe(-0.5F, 0.0F);
                guard.getNavigation().stop();
            }

            super.tick();
        }
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (guard.isWithinMeleeAttackRange(target) && this.getTicksUntilNextAttack() <= 0 && !guard.isSpellCastBusy()) {
            this.resetAttackCooldown();
            this.guard.releaseUsingItem();
            if (guard.shieldCoolDown == 0) this.guard.shieldCoolDown = 8;
            this.guard.swing(InteractionHand.MAIN_HAND);
            this.guard.doHurtTarget(target);
        }
    }
}
