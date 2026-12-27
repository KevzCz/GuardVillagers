package dev.sterner.guardvillagers.compat.irons;

import java.util.Locale;
import java.util.Optional;

public enum IronsSpellRole {
    ATTACK(Reach.FIGHTING),
    CLOSE_ATTACK(Reach.CLOSE),
    SELF_BUFF(Reach.FIGHTING),
    HEAL(Reach.NONE),
    ALLY_HEAL(Reach.ALLY_HEAL),
    ALLY_SUPPORT(Reach.ALLY_SUPPORT),
    DASH_ATTACK(Reach.DASH),
    MOVEMENT(Reach.FIGHTING),
    SUMMON(Reach.FIGHTING),
    COUNTER(Reach.FIGHTING),
    LAST_RESORT(Reach.NONE),
    SACRIFICE(Reach.SACRIFICE),
    IGNORE(Reach.NONE);

    private static final class Reach {
        private static final double NONE = 0.0D;
        private static final double FIGHTING = 20.0D;
        private static final double CLOSE = 6.0D;
        private static final double DASH = 12.0D;
        private static final double ALLY_HEAL = 12.0D;
        private static final double ALLY_SUPPORT = 8.0D;
        private static final double SACRIFICE = 25.0D;
    }

    private static final double MOVEMENT_MIN_DISTANCE = 5.0D;

    private final double sharedReach;

    IronsSpellRole(double sharedReach) {
        this.sharedReach = sharedReach;
    }

    public double sharedReach() {
        return sharedReach;
    }

    public double minDistance() {
        return this == MOVEMENT ? MOVEMENT_MIN_DISTANCE : Reach.NONE;
    }

    public boolean isCombat() {
        return this == ATTACK || this == CLOSE_ATTACK || this == SELF_BUFF || this == SUMMON || isRepositioning();
    }

    public boolean isRepositioning() {
        return this == DASH_ATTACK || this == MOVEMENT;
    }

    public boolean needsLineOfSight() {
        return this == ATTACK || isRepositioning();
    }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<IronsSpellRole> bySerializedName(String name) {
        for (IronsSpellRole role : values()) {
            if (role.serializedName().equals(name)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
