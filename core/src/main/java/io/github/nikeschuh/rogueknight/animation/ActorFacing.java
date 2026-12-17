package io.github.nikeschuh.rogueknight.animation;

import io.github.nikeschuh.rogueknight.simulation.WalkDirection;

public enum ActorFacing {
    SOUTH(0), WEST(1), NORTH(2), EAST(1);

    private final int row;

    ActorFacing(int row) { this.row = row; }

    public int row() { return row; }
    public boolean mirrored() { return this == EAST; }
    public ActorFacing authored() { return mirrored() ? WEST : this; }

    /** Diagonal travel uses the corresponding north/south row. */
    public ActorFacing face(WalkDirection direction) {
        if (direction.unitY() > 0) return NORTH;
        if (direction.unitY() < 0) return SOUTH;
        if (direction.unitX() > 0) return EAST;
        if (direction.unitX() < 0) return WEST;
        return this;
    }
}
