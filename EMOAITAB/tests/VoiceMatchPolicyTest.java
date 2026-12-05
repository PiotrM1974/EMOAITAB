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
        if(!VoiceMatchPolicy.confident(0.761, -1)) throw new AssertionError("Requested tolerance rejected");
        if(!VoiceMatchPolicy.confident(0.70, 0.55)) throw new AssertionError("Boundary rejected");
        if(VoiceMatchPolicy.confident(0.699, -1)) throw new AssertionError("Below threshold accepted");
        if(VoiceMatchPolicy.confident(0.761, 0.70)) throw new AssertionError("Ambiguous lower score accepted");
        System.out.println("VoiceMatchPolicyTest: 10 checks passed");
    }
}
