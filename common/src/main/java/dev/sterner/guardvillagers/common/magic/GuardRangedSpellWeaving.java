package dev.sterner.guardvillagers.common.magic;

import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public interface GuardRangedSpellWeaving extends GuardSpellGoalInfo {

    GuardRangedSpellWeaving NONE = new GuardRangedSpellWeaving() {
        @Override
        public boolean isCasting() {
            return false;
        }

        @Override
        public boolean tryStart(LivingEntity target) {
            return false;
        }

        @Override
        public boolean tickCast(LivingEntity target) {
            return false;
        }

        @Override
        public int postCastDelay() {
            return 0;
        }

        @Override
        public void cancel(boolean allowInterrupt) {
        }

        @Nullable
        @Override
        public String getActiveSpellLabel() {
            return null;
        }
    };

    boolean isCasting();

    boolean tryStart(LivingEntity target);

    boolean tickCast(LivingEntity target);

    int postCastDelay();

    void cancel(boolean allowInterrupt);
}
