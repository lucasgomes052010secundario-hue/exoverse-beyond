package dev.exoverse.core.habitat;

import java.util.ArrayDeque;
import java.util.HashSet;

/** Bounded flood fill that decides whether a space is sealed. */
public final class RoomScanner {
    private RoomScanner() {}

    public enum Face { DOWN(0,-1,0), UP(0,1,0), NORTH(0,0,-1), SOUTH(0,0,1), WEST(-1,0,0), EAST(1,0,0);
        public final int dx, dy, dz;
        Face(int x, int y, int z) { dx = x; dy = y; dz = z; }
        public Face opposite() { return values()[ordinal() ^ 1]; }
    }
    public interface Grid {
        /** True if the block at this position seals the given face. */
        boolean seals(int x, int y, int z, Face face);
        /** False for unloaded or out-of-world positions, which count as leaks. */
        boolean exists(int x, int y, int z);
    }
    public record Result(boolean sealed, int volume) {}
    private record Cell(int x, int y, int z) {}

    public static Result scan(Grid grid, int x, int y, int z, int maxVolume) {
        Cell start = new Cell(x, y, z);
        if (!grid.exists(x, y, z)) return new Result(false, 0);
        HashSet<Cell> seen = new HashSet<>();
        ArrayDeque<Cell> queue = new ArrayDeque<>();
        seen.add(start); queue.add(start);
        while (!queue.isEmpty()) {
            Cell c = queue.poll();
            for (Face f : Face.values()) {
                if (grid.seals(c.x(), c.y(), c.z(), f)) continue;
                Cell n = new Cell(c.x() + f.dx, c.y() + f.dy, c.z() + f.dz);
                if (seen.contains(n)) continue;
                if (!grid.exists(n.x(), n.y(), n.z())) return new Result(false, seen.size());
                if (grid.seals(n.x(), n.y(), n.z(), f.opposite())) continue;
                seen.add(n); queue.add(n);
                if (seen.size() > maxVolume) return new Result(false, seen.size());
            }
        }
        return new Result(true, seen.size());
    }
}
