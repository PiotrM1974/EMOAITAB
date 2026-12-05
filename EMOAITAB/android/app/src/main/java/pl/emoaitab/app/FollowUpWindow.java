package pl.emoaitab.app;
public final class FollowUpWindow {
    private long until;
    private long speechUntil;
    public synchronized void open(long now) { until = now + 10000; speechUntil = 0; }
    public synchronized void close() { until = 0; speechUntil = 0; }
    public synchronized void beginSpeech(long now) { if(until > 0 && now < until && speechUntil == 0) speechUntil = now + 20000; }
    public synchronized boolean active(long now) { return (until > 0 && now < until) || (speechUntil > 0 && now < speechUntil); }
    public static boolean isStop(String phrase) {
        return phrase.trim().toLowerCase(java.util.Locale.forLanguageTag("pl-PL"))
            .matches("(?:iskra\\s+)?(?:koniec|koniec rozmowy|przestań słuchać|przestan sluchac|nie słuchaj)[.!]?");
    }
    public synchronized int accept(String phrase, long now) {
        if (!active(now)) return 0;
        if (isStop(phrase)) { close(); return -1; }
        return phrase.isBlank() ? 0 : 1;
    }
}
