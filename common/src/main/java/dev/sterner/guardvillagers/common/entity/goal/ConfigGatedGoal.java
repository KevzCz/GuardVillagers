package dev.sterner.guardvillagers.common.entity.goal;

import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;

public class ConfigGatedGoal extends Goal {
    private final Goal goal;
    private final BooleanSupplier gate;

    public ConfigGatedGoal(Goal goal, BooleanSupplier gate) {
        this.goal = goal;
        this.gate = gate;
    }

    @Override
    public boolean canUse() {
        return this.gate.getAsBoolean() && this.goal.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.gate.getAsBoolean() && this.goal.canContinueToUse();
    }

    @Override
    public boolean isInterruptable() {
        return this.goal.isInterruptable();
    }

    @Override
    public void start() {
        this.goal.start();
    }

    @Override
    public void stop() {
        this.goal.stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return this.goal.requiresUpdateEveryTick();
    }

    @Override
    public void tick() {
        this.goal.tick();
    }

    @Override
    public void setFlags(EnumSet<Flag> flags) {
        this.goal.setFlags(flags);
    }

    @Override
    public EnumSet<Flag> getFlags() {
        return this.goal.getFlags();
    }

    @Override
    public String toString() {
        return this.goal.toString();
    }
}
