package com.thevoid.mod.skill;

/** Walks an area column by column in growing square rings, one position at a time, using no big lists. */
public final class AreaCursor {
    private final int radius, depth, height;
    private int ring, index, dx, dz, dy, bottom;
    private boolean inColumn, done;

    public int x, y, z;

    public AreaCursor(int radius, int depth, int height) {
        this.radius = radius;
        this.depth = depth;
        this.height = height;
    }

    /** Moves to the next offset; returns false when the whole area has been visited. */
    public boolean next() {
        while (!done) {
            if (inColumn) {
                if (dy >= bottom) {
                    x = dx;
                    z = dz;
                    y = dy--;
                    return true;
                }
                inColumn = false;
            }
            nextColumn();
        }
        return false;
    }

    private void nextColumn() {
        int columns = ring == 0 ? 1 : 8 * ring;
        if (index >= columns) {
            index = 0;
            if (++ring > radius) {
                done = true;
                return;
            }
            columns = 8 * ring;
        }
        if (ring == 0) {
            dx = 0;
            dz = 0;
        } else {
            int side = index / (2 * ring), t = index % (2 * ring);
            dx = side == 0 ? t - ring : side == 1 ? ring : side == 2 ? ring - t : -ring;
            dz = side == 0 ? -ring : side == 1 ? t - ring : side == 2 ? ring : ring - t;
        }
        index++;
        int flat = dx * dx + dz * dz;
        if (flat > radius * radius) return;
        double scale = Math.sqrt(1.0 - flat / (double) (radius * radius));
        dy = (int) Math.floor(height * scale);
        bottom = -(int) Math.floor(depth * scale);
        inColumn = true;
    }
}
