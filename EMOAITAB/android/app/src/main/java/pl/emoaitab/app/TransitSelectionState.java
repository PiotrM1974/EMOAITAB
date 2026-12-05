package pl.emoaitab.app;
/** Short-lived route context, never stored in logs or source configuration. */
public final class TransitSelectionState {
    public static final class Selection {
        public final String origin, destination, owner, mode;
        public final int index;
        public final long observedAt;
        Selection(String origin, String destination, String owner, int index, long now, String mode) {
            this.origin = origin; this.destination = destination; this.owner = owner; this.index = index; this.observedAt = now;
            this.mode = mode;
        }
    }
    private final java.util.LinkedHashMap<String, Selection> routes = new java.util.LinkedHashMap<>();
    public synchronized void remember(String origin, String destination, String owner, int index, long now) {
        remember(origin, destination, owner, index, now, "transit");
    }
    public synchronized void remember(String origin, String destination, String owner, int index, long now, String mode) {
        routes.remove(owner);
        routes.put(owner, new Selection(origin, destination, owner, index, now, mode));
        while (routes.size() > 8) routes.remove(routes.keySet().iterator().next());
    }
    public synchronized Selection get(String owner, long now) {
        Selection current = routes.get(owner);
        return current != null && now >= current.observedAt && now - current.observedAt <= 600000 ? current : null;
    }
    public synchronized void clear() { routes.clear(); }
    public static int choose(int requested, int previous, int count) {
        int next = requested == 0 ? previous + 1 : requested;
        return next >= 1 && next <= count ? next : -1;
    }
}
