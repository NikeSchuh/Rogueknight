package io.github.nikeschuh.rogueknight.combat;

/** Bounded combat values calculated from an effective attribute snapshot, not saved separately. */
public record DerivedCombatStats(int maxHealth, int staggerResistancePercent, double movePixelsPerSecond,
                                 int bowDrawTicks, int spellPower, int focusCapacity, int devicePower,
                                 int trapRecoveryTicks) {
    private static final int HEALTH_VITALITY_CAP = 40;
    private static final int RESISTANCE_VITALITY_CAP = 30;
    private static final int HANDLING_AGILITY_CAP = 30;
    private static final int FAITH_CAP = 40;
    private static final int DEVICE_TECH_CAP = 40;
    private static final int TRAP_RECOVERY_TECH_CAP = 36;

    public static DerivedCombatStats from(CombatAttributes.Values effective) {
        int vitality = effective.vitality();
        int agility = boundedAgility(effective.agility());
        int faith = Math.min(effective.faith(), FAITH_CAP);
        int deviceTech = Math.min(effective.tech(), DEVICE_TECH_CAP);
        int recoveryTech = Math.min(effective.tech(), TRAP_RECOVERY_TECH_CAP);
        return new DerivedCombatStats(
            50 + 5 * Math.min(vitality, HEALTH_VITALITY_CAP),
            2 * Math.min(vitality, RESISTANCE_VITALITY_CAP),
            moveSpeedFor(agility),
            30 - agility / 2,
            8 + 2 * faith,
            30 + 3 * faith,
            10 + 2 * deviceTech,
            48 - recoveryTech);
    }

    /** Pixels per second at full input magnitude. A neutral 10 Agility preserves 96 px/s. */
    public static double moveSpeedFor(int effectiveAgility) {
        return 80.0 + 1.6 * boundedAgility(effectiveAgility);
    }

    private static int boundedAgility(int value) {
        return Math.max(0, Math.min(HANDLING_AGILITY_CAP, value));
    }
}
