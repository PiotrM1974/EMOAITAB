package pl.emoaitab.app;

import java.util.HashMap;
import java.util.Map;

/** Hysteresis-based crossing classifier for a calibrated virtual door line. */
public final class DoorCrossingClassifier {
    private static final double CONFIDENCE_FLOOR = 0.90;
    private static final double LINE_MARGIN = 0.08;
    private static final int STABLE_FRAMES = 3;

    public enum Direction { INBOUND, OUTBOUND }
    private enum Zone { EXTERIOR, THRESHOLD, INTERIOR }

    private final Map<String, TrackState> tracks = new HashMap<>();

    /** Signed distance is negative outside the line and positive inside, normalized to the frame. */
    public synchronized Direction observe(String trackId, double signedDistance, double confidence, long timeMs) {
        if (trackId == null || trackId.isBlank() || trackId.length() > 120 ||
            !Double.isFinite(signedDistance) || !Double.isFinite(confidence) ||
            confidence < CONFIDENCE_FLOOR || confidence > 1 || timeMs < 0) return null;

        Zone zone = signedDistance <= -LINE_MARGIN ? Zone.EXTERIOR :
            signedDistance >= LINE_MARGIN ? Zone.INTERIOR : Zone.THRESHOLD;
        TrackState state = tracks.computeIfAbsent(trackId, ignored -> new TrackState());
        if (timeMs < state.lastObservationMs) {
            state.pendingZone = null;
            state.pendingFrames = 0;
            return null;
        }
        state.lastObservationMs = timeMs;
        if (zone == Zone.THRESHOLD) {
            state.pendingZone = null;
            state.pendingFrames = 0;
            return null;
        }
        if (zone == state.pendingZone) state.pendingFrames++;
        else {
            state.pendingZone = zone;
            state.pendingFrames = 1;
        }
        if (state.pendingFrames < STABLE_FRAMES) return null;

        Zone previous = state.stableZone;
        state.stableZone = zone;
        if (previous == null || previous == zone) return null;
        return zone == Zone.INTERIOR ? Direction.INBOUND : Direction.OUTBOUND;
    }

    /** Releases transient visual tracking state when the camera tracker ends a track. */
    public synchronized void forgetTrack(String trackId) {
        if (trackId != null) tracks.remove(trackId);
    }

    private static final class TrackState {
        Zone stableZone;
        Zone pendingZone;
        int pendingFrames;
        long lastObservationMs = -1;
    }
}
