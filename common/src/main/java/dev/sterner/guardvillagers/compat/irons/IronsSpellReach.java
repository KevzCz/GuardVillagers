package dev.sterner.guardvillagers.compat.irons;

import dev.sterner.guardvillagers.common.entity.GuardEntity;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;

public final class IronsSpellReach {

    private static final double FARTHEST_ASKED = 256.0D;
    private static final int NARROWING_STEPS = 12;
    private static final int REFRESH_TICKS = 100;

    private record Question(AbstractSpell spell, int level) {}

    private final GuardEntity guard;
    private final Map<Question, OptionalDouble> answers = new HashMap<>();
    @Nullable
    private LivingEntity standIn;
    private int answersExpireAt;

    public IronsSpellReach(GuardEntity guard) {
        this.guard = guard;
    }

    public double of(AbstractSpell spell, int level, IronsSpellRole role) {
        if (guard.tickCount >= answersExpireAt) {
            answers.clear();
            answersExpireAt = guard.tickCount + REFRESH_TICKS;
        }
        return answers.computeIfAbsent(new Question(spell, level), this::ask).orElse(role.sharedReach());
    }

    private OptionalDouble ask(Question question) {
        if (refusesAt(question, 0.0D) || !refusesAt(question, FARTHEST_ASKED)) {
            return OptionalDouble.empty();
        }
        double reaches = 0.0D;
        double refuses = FARTHEST_ASKED;
        for (int step = 0; step < NARROWING_STEPS; step++) {
            double middle = (reaches + refuses) / 2.0D;
            if (refusesAt(question, middle)) {
                refuses = middle;
            } else {
                reaches = middle;
            }
        }
        return OptionalDouble.of(reaches);
    }

    private boolean refusesAt(Question question, double distance) {
        if (standIn == null) {
            standIn = EntityType.ARMOR_STAND.create(guard.level());
        }
        if (standIn == null) {
            return false;
        }
        standIn.setPos(guard.getX() + distance, guard.getY(), guard.getZ());
        return question.spell().shouldAIStopCasting(question.level(), guard, standIn);
    }
}
