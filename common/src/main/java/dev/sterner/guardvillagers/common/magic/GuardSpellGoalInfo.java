package dev.sterner.guardvillagers.common.magic;

import org.jetbrains.annotations.Nullable;

public interface GuardSpellGoalInfo {

    @Nullable
    String getActiveSpellLabel();

    interface MeleeSpellGoal extends GuardSpellGoalInfo {
    }
}
