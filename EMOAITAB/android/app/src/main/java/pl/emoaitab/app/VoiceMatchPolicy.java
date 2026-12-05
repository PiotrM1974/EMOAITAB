package pl.emoaitab.app;
public final class VoiceMatchPolicy {
    private VoiceMatchPolicy() {}
    public static double cosine(float[] a, float[] b) {
        if(a.length != b.length || a.length == 0) return -1;
        double dot=0, aa=0, bb=0;
        for(int i=0;i<a.length;i++){ if(!Float.isFinite(a[i]) || !Float.isFinite(b[i])) return -1; dot+=a[i]*b[i]; aa+=a[i]*a[i]; bb+=b[i]*b[i]; }
        return aa>0 && bb>0 ? dot/Math.sqrt(aa*bb) : -1;
    }
    public static boolean confident(double best, double second) { return Double.isFinite(best) && best >= 0.78 && best-second >= 0.12; }
}
