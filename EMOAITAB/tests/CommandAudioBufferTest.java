package pl.emoaitab.app;
public class CommandAudioBufferTest {
    public static void main(String[] args) {
        CommandAudioBuffer b = new CommandAudioBuffer(16000);
        short[] before = new short[4000]; java.util.Arrays.fill(before, (short)111);
        b.append(before, before.length);
        if(b.take()!=null || b.take()!=null) throw new AssertionError("Idle export");
        long boundary=b.cursor();
        short[] command=new short[4000]; java.util.Arrays.fill(command,(short)222);
        b.append(command,command.length); b.openAfter(boundary);
        byte[] pcm=b.take();
        if(pcm==null||pcm.length!=8000)throw new AssertionError("Length");
        for(int i=0;i<pcm.length;i+=2)if((pcm[i]&255)!=222||pcm[i+1]!=0)throw new AssertionError("Pre-wake audio leaked");
        b.close(); b.append(command,command.length);
        if(b.take()!=null)throw new AssertionError("Closed export");
        b.openNow(); b.append(command,command.length);
        if(b.take()==null)throw new AssertionError("Follow-up unavailable");
        b.openAfter(-1); if(b.take()!=null)throw new AssertionError("Invalid boundary");
        b.openNow(); for(int i=0;i<5;i++)b.append(command,command.length);
        if(b.take()!=null)throw new AssertionError("Truncated command exported");
        System.out.println("OK idle, wake boundary, stop, followup, invalid boundary, overlong audio");
    }
}
