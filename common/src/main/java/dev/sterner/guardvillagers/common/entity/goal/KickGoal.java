package dev.sterner.guardvillagers.common.entity.goal;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

public class KickGoal extends Goal {

    public final GuardEntity guard;
    private boolean hasKicked = false;

    public KickGoal(GuardEntity guard) {
        this.guard = guard;
    }

    @Override
    public boolean canUse() {
        return guard.getTarget() != null && guard.getTarget().distanceTo(guard) <= 2.5D && guard.getMainHandItem().getItem().useOnRelease(guard.getMainHandItem()) && !guard.isBlocking() && guard.kickCoolDown == 0 && !guard.isSpellCastBusy();
    }

    @Override
    public boolean canContinueToUse() {
        return !hasKicked;
    }

    @Override
    public void start() {
        hasKicked = false;
        LivingEntity target = guard.getTarget();
        guard.setKicking(true);
        if (guard.kickTicks <= 0) {
            guard.kickTicks = GuardEntity.KICK_TICKS;
        }
        guard.kick(target);
        guard.doHurtTarget(target);
        hasKicked = true;
    }

    @Override
    public void stop() {
        hasKicked = false;
        guard.setKicking(false);
        guard.kickCoolDown = 50;
    }
}