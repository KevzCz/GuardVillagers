package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.entity.GuardItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.item.CrossbowItem;

public class RaiseShieldGoal extends Goal {

    public final GuardEntity guard;

    public RaiseShieldGoal(GuardEntity guard) {
        this.guard = guard;
    }

    @Override
    public boolean canUse() {
        if (guard.isSpellCastBusy()) return false;
        return !CrossbowItem.isCharged(guard.getMainHandItem()) &&
                guard.hasShield() &&
                raiseShield() && guard.shieldCoolDown == 0;
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void start() {
        if (guard.hasShield())
            guard.startUsingItem(InteractionHand.OFF_HAND);
    }

    @Override
    public void stop() {
        if (!GuardVillagersConfig.guardAlwaysShield)
            guard.releaseUsingItem();
    }

    protected boolean raiseShield() {
        LivingEntity target = guard.getTarget();
        if (target == null || guard.shieldCoolDown != 0) {
            return false;
        }

        boolean ranged = GuardItemTags.isRangedDamageWeapon(guard.getMainHandItem());
        boolean magicCaster = guard.magic().shouldUseProjectileCasting()
                && !guard.magic().hasCastablePhysicalMeleeSpell();

        if (GuardVillagersConfig.guardAlwaysShield) {
            return true;
        }
        if (target instanceof Creeper || target instanceof Ravager) {
            return true;
        }
        if (target instanceof RangedAttackMob && guard.distanceTo(target) >= 5.0D && !ranged) {
            return true;
        }
        if (magicCaster) {
            return false;
        }
        return guard.distanceTo(target) <= 4.0D;
    }
}