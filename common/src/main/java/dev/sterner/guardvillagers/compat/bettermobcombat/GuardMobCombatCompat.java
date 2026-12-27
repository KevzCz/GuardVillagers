package dev.sterner.guardvillagers.compat.bettermobcombat;

import bmc_re.better_mob_combat.api.MobCombatState;
import net.bettercombat.api.AttackHand;
import net.minecraft.world.entity.Mob;

import java.util.function.BooleanSupplier;

public final class GuardMobCombatCompat {

    private GuardMobCombatCompat() {}

    public static boolean isSwingBusy(Mob mob) {
        MobCombatState state = (MobCombatState) mob;
        return state.bmc$getAttackStartDelayTicks() > 0
                || state.bmc$getWindupTicks() > 0
                || state.bmc$getAttackCooldown() > 0;
    }

    public static boolean isComboFinisher(Mob mob) {
        AttackHand attack = ((MobCombatState) mob).bmc$getPendingAttack();
        return attack != null && attack.combo().current() == attack.combo().total();
    }

    public static boolean isOffhandSwing(Mob mob) {
        AttackHand attack = ((MobCombatState) mob).bmc$getPendingAttack();
        return attack != null && attack.isOffHand();
    }

    public static boolean outsideSwings(Mob mob, BooleanSupplier action) {
        MobCombatState state = (MobCombatState) mob;
        boolean previous = state.bmc$isCallingVanillaAttack();
        state.bmc$setCallingVanillaAttack(true);
        try {
            return action.getAsBoolean();
        } finally {
            state.bmc$setCallingVanillaAttack(previous);
        }
    }
}
