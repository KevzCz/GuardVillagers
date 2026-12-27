package dev.sterner.guardvillagers.common.animation;

import com.mojang.datafixers.util.Pair;
import dev.sterner.guardvillagers.common.entity.GuardEntity;

public final class GuardAnimationTasks {

    private static final int MIN_RELEASE_TICKS = 5;

    private GuardAnimationTasks() {}

    public static int releaseDurationTicks(String animationId, float speed) {
        return Math.max(MIN_RELEASE_TICKS, GuardAnimationDurations.durationTicks(animationId, speed));
    }

    public static void scheduleReleaseClear(GuardEntity guard, int ticks) {
        scheduleCancellable(guard, ticks, () -> {
            guard.setReleaseAnimationId(null);
            guard.setCastAnimationId(null);
            guard.bumpAnimationSequence();
        });
    }

    public static void scheduleCancellable(GuardEntity guard, int ticks, Runnable action) {
        int generation = guard.animationTaskGeneration;
        scheduleAfterTicks(guard, ticks, () -> {
            if (guard.animationTaskGeneration == generation) {
                action.run();
            }
        });
    }

    public static void scheduleAfterTicks(GuardEntity guard, int ticks, Runnable action) {
        guard.delayedTasks.add(new Pair<>(Math.max(1, ticks), action));
    }
}
