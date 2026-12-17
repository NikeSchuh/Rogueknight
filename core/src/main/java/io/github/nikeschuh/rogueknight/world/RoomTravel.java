package io.github.nikeschuh.rogueknight.world;

import io.github.nikeschuh.rogueknight.content.ContentId;
import io.github.nikeschuh.rogueknight.save.SaveSnapshot.Shrine;

import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Arrival locks only the linked doorway until Rowan leaves the spawn area. */
public final class RoomTravel {
    public static final ContentId ENTRY = new ContentId("rogueknight:room/ashwick-entry");
    public static final ContentId COURTYARD = new ContentId("rogueknight:room/ashwick-courtyard");
    public static final ContentId COTTAGE = new ContentId("rogueknight:room/cottage");
    private static final double ARRIVAL_LOCK_RADIUS = 24.0;

    public record Arrival(ContentId room, RoomMap.Spawn spawn) {}

    private final Map<ContentId, RoomMap> rooms;
    private final Predicate<ContentId> outcome;
    private ContentId currentRoom;
    private String lockedDoor;
    private RoomMap.Spawn lockCenter;

    public RoomTravel(Map<ContentId, RoomMap> rooms, ContentId start) {
        this(rooms, start, ignored -> false);
    }

    public RoomTravel(Map<ContentId, RoomMap> rooms, ContentId start, Predicate<ContentId> outcome) {
        this.outcome = outcome;
        this.rooms = Map.copyOf(rooms);
        if (!this.rooms.containsKey(start)) throw new IllegalArgumentException("Unknown starting room " + start);
        currentRoom = start;
    }

    public static void verifyLinks(Map<ContentId, RoomMap> rooms) {
        for (var entry : rooms.entrySet()) {
            for (var door : entry.getValue().doors().entrySet()) {
                var link = door.getValue();
                var target = rooms.get(link.destinationRoom());
                String label = entry.getKey() + " door '" + door.getKey() + "'";
                if (target == null) throw new IllegalArgumentException(label + ": unknown room " + link.destinationRoom());
                var spawn = target.spawns().get(link.destinationSpawn());
                if (spawn == null) throw new IllegalArgumentException(label + ": unknown spawn '" + link.destinationSpawn() + "'");
                if (!target.doors().containsKey(link.arrivalDoor())) {
                    throw new IllegalArgumentException(label + ": unknown arrival door '" + link.arrivalDoor() + "'");
                }
                if (!FootCollision.forRoom(target).canStand(spawn.x(), spawn.y())) {
                    throw new IllegalArgumentException(label + ": arrival spawn is obstructed");
                }
            }
        }
    }

    public RoomMap room() { return rooms.get(currentRoom); }
    public ContentId currentRoom() { return currentRoom; }
    public boolean locked(String door) { return door.equals(lockedDoor); }

    public boolean propAvailable(String prop) {
        var required = room().propOutcome(prop);
        return required == null || outcome.test(required);
    }

    public void updatePosition(double x, double y) {
        if (lockCenter != null && Math.hypot(x - lockCenter.x(), y - lockCenter.y()) > ARRIVAL_LOCK_RADIUS) {
            lockCenter = null;
            lockedDoor = null;
        }
    }

    /** Resolves the saved shrine without moving Rowan or touching the door lock. */
    public Arrival resolveShrine(Shrine shrine) {
        var destination = rooms.get(shrine.roomId());
        var spawn = destination == null ? null : destination.shrineSpawn(shrine.shrineId());
        return spawn == null ? new Arrival(ENTRY, rooms.get(ENTRY).player()) : new Arrival(shrine.roomId(), spawn);
    }

    public Arrival respawn(Shrine shrine) {
        var arrival = resolveShrine(shrine);
        currentRoom = arrival.room();
        lockedDoor = null;
        lockCenter = null;
        return arrival;
    }

    /** Call on a fresh interact press, never merely on entering the trigger. */
    public Optional<Arrival> enter(String door) {
        var link = room().doors().get(door);
        if (link == null || locked(door) || !propAvailable(door)) return Optional.empty();
        currentRoom = link.destinationRoom();
        lockCenter = room().spawns().get(link.destinationSpawn());
        lockedDoor = link.arrivalDoor();
        return Optional.of(new Arrival(currentRoom, lockCenter));
    }
}
