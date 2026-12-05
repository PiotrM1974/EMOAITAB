package pl.emoaitab.app;

/** Limits each greeting to exactly the response type allowed at its presentation time. */
public enum GreetingMode {
    FACE_ONLY,
    SPOKEN;

    public static GreetingMode forQuietHours(boolean quietHours) {
        return quietHours ? FACE_ONLY : SPOKEN;
    }
}
