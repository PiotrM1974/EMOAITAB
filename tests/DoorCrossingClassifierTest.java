package pl.emoaitab.app;

public final class DoorCrossingClassifierTest {
    public static void main(String[] args) {
        DoorCrossingClassifier classifier = new DoorCrossingClassifier();
        check(observe(classifier, "track-a", -0.5, 1, 0) == null, "initial outside sample is not a crossing");
        check(observe(classifier, "track-a", -0.5, 1, 100) == null, "stable outside does not create an event");
        check(observe(classifier, "track-a", -0.5, 1, 200) == null, "outside zone is established silently");

        check(observe(classifier, "track-a", 0.5, 1, 300) == null, "crossing needs several stable frames");
        check(observe(classifier, "track-a", 0.5, 1, 400) == null, "crossing is still pending");
        check(observe(classifier, "track-a", 0.5, 1, 500) == DoorCrossingClassifier.Direction.INBOUND, "outside-to-inside crossing is inbound");
        check(observe(classifier, "track-a", 0.6, 1, 600) == null, "continued movement inside does not repeat");

        check(observe(classifier, "track-a", -0.5, 1, 700) == null, "exit waits for stable frames");
        check(observe(classifier, "track-a", -0.5, 1, 800) == null, "exit remains pending");
        check(observe(classifier, "track-a", -0.5, 1, 900) == DoorCrossingClassifier.Direction.OUTBOUND, "inside-to-outside crossing is outbound");
        check(observe(classifier, "track-a", 0.5, 1, 1000) == null, "return waits for stable frames");
        check(observe(classifier, "track-a", 0.5, 1, 1100) == null, "return remains pending");
        check(observe(classifier, "track-a", 0.5, 1, 1200) == DoorCrossingClassifier.Direction.INBOUND, "return across the door is a fresh inbound event");

        check(observe(classifier, "track-a", -0.7, 0.4, 1300) == null, "low confidence never confirms a crossing");
        check(observe(classifier, "track-a", Double.NaN, 1, 1400) == null, "invalid geometry never confirms a crossing");
        System.out.println("DoorCrossingClassifierTest: 15 checks passed");
    }

    private static DoorCrossingClassifier.Direction observe(DoorCrossingClassifier classifier, String track, double distance, double confidence, long time) {
        return classifier.observe(track, distance, confidence, time);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
