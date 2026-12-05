package pl.emoaitab.app;

/** A visible bystander must never become the speaker. */
public final class ConversationIdentityPolicy {
    private ConversationIdentityPolicy() {}
    public static String speaker(String voiceId, boolean fresh) {
        return fresh && voiceId != null && !voiceId.isBlank() ? voiceId : null;
    }
    public static boolean canReadPrivate(String voiceId, String faceId, String recipient) {
        return voiceId != null && voiceId.equals(faceId) && voiceId.equals(recipient);
    }
}
