package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.simulation.WalkDirection;
import io.github.nikeschuh.rogueknight.combat.SwordArc.Direction;

public enum ActorFacing {
    SOUTH(0), WEST(1), NORTH(2), EAST(1);

    private final int row;

    ActorFacing(int row) { this.row = row; }

    public int row() { return row; }
    public boolean mirrored() { return this == EAST; }
    public ActorFacing authored() { return mirrored() ? WEST : this; }

    public Direction direction() {
        return switch (this) {
            case SOUTH -> new Direction(0, -1);
            case WEST -> new Direction(-1, 0);
            case NORTH -> new Direction(0, 1);
            case EAST -> new Direction(1, 0);
        };
    }

    public static ActorFacing fromAim(Direction direction) {
        if (Math.abs(direction.x()) > Math.abs(direction.y())) return direction.x() > 0 ? EAST : WEST;
        return direction.y() > 0 ? NORTH : SOUTH;
    }

    /** Diagonal travel uses the corresponding north/south row. */
    public ActorFacing face(WalkDirection direction) {
        if (direction.unitY() > 0) return NORTH;
        if (direction.unitY() < 0) return SOUTH;
        if (direction.unitX() > 0) return EAST;
        if (direction.unitX() < 0) return WEST;
        return this;
    }
}
