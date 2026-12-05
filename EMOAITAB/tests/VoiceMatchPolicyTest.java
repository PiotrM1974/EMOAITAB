package pl.emoaitab.app;
public class VoiceMatchPolicyTest {
    public static void main(String[] args) {
        float[] a={1,0,0}, b={0,1,0};
        if(Math.abs(VoiceMatchPolicy.cosine(a,a)-1)>0.001) throw new AssertionError();
        if(Math.abs(VoiceMatchPolicy.cosine(a,b))>0.001) throw new AssertionError();
        if(!VoiceMatchPolicy.confident(0.90,0.65)) throw new AssertionError();
        if(VoiceMatchPolicy.confident(0.80,0.77)) throw new AssertionError("Ambiguous voice accepted");
        if(VoiceMatchPolicy.confident(0.60,0.20)) throw new AssertionError("Weak voice accepted");
        if(VoiceMatchPolicy.confident(Double.NaN,0)) throw new AssertionError();
        System.out.println("VoiceMatchPolicyTest: 6 checks passed");
    }
}
