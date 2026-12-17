package io.github.nikeschuh.rogueknight.combat;

/** Same-faction actors and neutrals cannot hit one another. */
public enum Faction {
    PLAYER, ENEMY, NEUTRAL;

    public boolean hostileTo(Faction other) {
        return (this == PLAYER && other == ENEMY) || (this == ENEMY && other == PLAYER);
    }
}
