package com.reiko.building.client;

import com.reiko.building.layer.FloorLayer;

/** The pictures that go with the boards of a deck. */
final class Decking {
    private Decking() {
    }

    /** What the boards around a deck and under its steps are made of. */
    static String lumber(FloorLayer decking) {
        return switch (decking) {
            case CEDAR_DECKING -> "cedar_lumber";
            case COMPOSITE_DECKING -> "composite_lumber";
            default -> "treated_lumber";
        };
    }
}
