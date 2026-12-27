package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.magic.GuardSpellGoalInfo;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public final class IronsCastSpellGoal extends Goal implements GuardSpellGoalInfo {

    private final GuardEntity guard;
    @Nullable
    private IronsGuardBrain.PlannedCast planned;

    public IronsCastSpellGoal(GuardEntity guard) {
        this.guard = guard;
        this.setFlags(EnumSet.noneOf(Flag.class));
    }

    @Override
    public boolean canUse() {
        if (guard.level().isClientSide() || !guard.isAlive() || guard.spellCastGraceTicks > 0) {
            return false;
        }
        IronsGuardBrain brain = IronsGuards.find(guard);
        if (brain == null || guard.isMeleeSwingBusy() || guard.isEating() || guard.isBlocking()) {
            return false;
        }
        if (brain.hasShotsLeft() ? guard.isCastingSpell() : guard.isSpellCastBusy()) {
            return false;
        }
        planned = brain.planCast().orElse(null);
        return planned != null;
    }

    @Override
    public void start() {
        IronsGuardBrain brain = IronsGuards.find(guard);
        if (brain != null && planned != null) {
            brain.beginCast(planned);
        }
        planned = null;
    }

    @Override
    public boolean canContinueToUse() {
        IronsGuardBrain brain = IronsGuards.find(guard);
        return brain != null && brain.isEngineCasting();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        IronsGuardBrain brain = IronsGuards.find(guard);
        if (brain != null && brain.isChanneling()) {
            guard.getNavigation().stop();
        }
    }

    @Override
    public void stop() {
        IronsGuardBrain brain = IronsGuards.find(guard);
        if (brain != null && brain.isEngineCasting()) {
            brain.cancelCast();
        }
    }

    @Nullable
    @Override
    public String getActiveSpellLabel() {
        IronsGuardBrain brain = IronsGuards.find(guard);
        return brain != null ? brain.castingSpellLabel() : null;
    }
}
