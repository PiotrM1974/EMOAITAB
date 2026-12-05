package pl.emoaitab.app;

/** Local rolling PCM. Export requires an explicit sample boundary; idle never exports. */
public final class CommandAudioBuffer {
    private final short[] ring;
    private long cursor;
    private long gate = -1;
    public CommandAudioBuffer(int capacity) { ring = new short[capacity]; }
    public synchronized void append(short[] data, int length) {
        for (int i=0; i<length; i++) ring[(int)(cursor++ % ring.length)] = data[i];
    }
    public synchronized long cursor() { return cursor; }
    public synchronized void openNow() { gate = cursor; }
    public synchronized void openAfter(long sample) {
        // Never reconstruct overwritten, future or negative audio.
        if (sample < 0 || sample > cursor || sample < cursor-ring.length) { gate = -1; return; }
        gate = sample;
    }
    public synchronized byte[] take() {
        long start = gate;
        if (start < 0) return null;
        gate = cursor;
        if (start < 0 || start < cursor-ring.length || cursor-start < 3200) return null;
        byte[] pcm = new byte[(int)(cursor-start)*2];
        for (int i=0; i<pcm.length/2; i++) {
            short value = ring[(int)((start+i)%ring.length)];
            pcm[2*i]=(byte)value; pcm[2*i+1]=(byte)(value>>8);
        }
        return pcm;
    }
    public synchronized void close() { gate = -1; java.util.Arrays.fill(ring, (short)0); }
}
