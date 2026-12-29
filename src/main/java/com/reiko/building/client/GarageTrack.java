package com.reiko.building.client;

/**
 * The way of a garage door: straight up, around a bend and then back under the ceiling. Places are in sixteenths of a block,
 * out from the inside of the wall and up from the floor.
 */
record GarageTrack(int height, boolean headroom) {
    /** How far the hinges are from the inside of the wall while the door is shut. */
    static final double HINGES = 0.3;

    /**
     * A place on the way.
     *
     * @param nf the way the outside of the door looks there, outdoors
     * @param ny the same, up
     */
    record Point(double f, double y, double nf, double ny) {
    }

    /** With a free row over the opening the door goes up into that. Otherwise it stays just under the ceiling. */
    double level() {
        return 16 * height + (headroom ? 3 : -3.1);
    }

    private double radius() {
        return headroom ? 10 : 7;
    }

    double bend() {
        return level() - radius();
    }

    /** The place after a distance from the floor. */
    Point at(double s) {
        double radius = radius();
        double angle = (s - bend()) / radius;
        if (angle <= 0) {
            return new Point(HINGES, s, 1, 0);
        }
        if (angle < Math.PI / 2) {
            return new Point(HINGES - radius * (1 - Math.cos(angle)), bend() + radius * Math.sin(angle), Math.cos(angle), Math.sin(angle));
        }
        return new Point(HINGES - radius - (angle - Math.PI / 2) * radius, level(), 0, 1);
    }

    /** Where the straight part under the ceiling ends. */
    double end() {
        return at(32 * height).f - 0.5;
    }

    /**
     * The lower edge of the door, all its hinges and its upper edge.
     *
     * @param travel how far up the door is
     * @return out and up for each of them
     */
    double[][] joints(double travel) {
        int sections = GarageDoorMesh.sections(height);
        double tall = GarageDoorMesh.sectionHeight(height);
        double[][] joints = new double[sections + 1][];
        double s = GarageDoorMesh.FLOOR + travel;
        joints[0] = place(s);
        for (int i = 1; i < sections; i++) {
            if (s + tall <= bend()) {
                s += tall;
            } else {
                // The next hinge is one section further on in a straight line, which is a little more along the bend.
                double low = s;
                double high = s + 1.4 * tall;
                for (int step = 0; step < 24; step++) {
                    double middle = (low + high) / 2;
                    double[] there = place(middle);
                    if (Math.hypot(there[0] - joints[i - 1][0], there[1] - joints[i - 1][1]) < tall) {
                        low = middle;
                    } else {
                        high = middle;
                    }
                }
                s = low;
            }
            joints[i] = place(s);
        }
        // The upper edge tilts back right away, or it would hit the wall over the opening.
        double[] last = joints[sections - 1];
        double t = Math.clamp(travel / (headroom ? 1.5 * tall : 0.6 * tall), 0, 1);
        double top = GarageDoorMesh.FLOOR + sections * tall;
        double rise = Math.clamp(top + (level() - top) * t * t * (3 - 2 * t) - last[1], -tall, tall);
        joints[sections] = new double[] {last[0] - Math.sqrt(tall * tall - rise * rise), last[1] + rise};
        return joints;
    }

    private double[] place(double s) {
        Point point = at(s);
        return new double[] {point.f, point.y};
    }
}
