package pl.emoaitab.app;

public final class EntryPolicyTest {
    public static void main(String[] args) {
        EntryTransition.Presence unknown = EntryTransition.Presence.UNKNOWN;
        EntryTransition.Decision firstEntry = EntryTransition.apply(unknown, EntryTransition.Direction.INBOUND, true);
        check(firstEntry.next == EntryTransition.Presence.INSIDE && firstEntry.greet, "first confirmed entry greets");

        EntryTransition.Decision movementInside = EntryTransition.apply(firstEntry.next, EntryTransition.Direction.INBOUND, true);
        check(movementInside.next == EntryTransition.Presence.INSIDE && !movementInside.greet, "movement inside does not repeat greeting");

        EntryTransition.Decision exit = EntryTransition.apply(movementInside.next, EntryTransition.Direction.OUTBOUND, true);
        check(exit.next == EntryTransition.Presence.OUTSIDE && !exit.greet, "confirmed exit marks outside without greeting");

        EntryTransition.Decision returnHome = EntryTransition.apply(exit.next, EntryTransition.Direction.INBOUND, true);
        check(returnHome.next == EntryTransition.Presence.INSIDE && returnHome.greet, "next confirmed entry greets again");

        EntryTransition.Decision uncertain = EntryTransition.apply(returnHome.next, EntryTransition.Direction.OUTBOUND, false);
        check(uncertain.next == EntryTransition.Presence.INSIDE && !uncertain.greet, "uncertain direction changes no state");

        check(GreetingMode.forQuietHours(true) == GreetingMode.FACE_ONLY, "quiet hours permit expression only");
        check(GreetingMode.forQuietHours(false) == GreetingMode.SPOKEN, "outside quiet hours permits spoken greeting");
        System.out.println("EntryPolicyTest: 7 checks passed");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
