package pl.emoaitab.app;

/** Pure entryway presence transition rules; persistence and vision live in Android services. */
public final class EntryTransition {
    private EntryTransition() {}

    public enum Presence { UNKNOWN, INSIDE, OUTSIDE }
    public enum Direction { UNKNOWN, INBOUND, OUTBOUND }

    public static final class Decision {
        public final Presence next;
        public final boolean greet;

        private Decision(Presence next, boolean greet) {
            this.next = next;
            this.greet = greet;
        }
    }

    public static Decision apply(Presence current, Direction direction, boolean trackConfident) {
        Presence safeCurrent = current == null ? Presence.UNKNOWN : current;
        if (!trackConfident || direction == null || direction == Direction.UNKNOWN) {
            return new Decision(safeCurrent, false);
        }
        if (direction == Direction.INBOUND && safeCurrent != Presence.INSIDE) {
            return new Decision(Presence.INSIDE, true);
        }
        if (direction == Direction.OUTBOUND && safeCurrent == Presence.INSIDE) {
            return new Decision(Presence.OUTSIDE, false);
        }
        return new Decision(safeCurrent, false);
    }
}
