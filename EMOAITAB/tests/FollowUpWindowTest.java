package pl.emoaitab.app;
public class FollowUpWindowTest {
    public static void main(String[] args) {
        FollowUpWindow window = new FollowUpWindow();
        if(window.accept("tak", 100) != 0) throw new AssertionError("Closed window accepted speech");
        window.open(1000);
        if(window.accept("a jutro", 10999) != 1) throw new AssertionError("Follow-up rejected");
        if(window.accept("tak", 11000) != 0) throw new AssertionError("Expired window accepted speech");
        window.open(20000);
        if(window.accept("koniec", 20001) != -1) throw new AssertionError("Stop rejected");
        if(window.accept("tak", 20002) != 0) throw new AssertionError("Stopped window accepted speech");
        window.open(30000);
        if(window.accept("", 30001) != 0) throw new AssertionError("Blank accepted");
        if(window.accept("to rozmowa między domownikami", 30002) != 1) throw new AssertionError("User selected unrestricted follow-up");
        window.close();
        if(window.accept("pokaż zdjęcie", 30003) != 0) throw new AssertionError();
        window.open(40000);
        if(window.accept("przestań słuchać", 40001) != -1) throw new AssertionError();
        if(window.accept("a jutro", 40002) != 0) throw new AssertionError();
        if(!FollowUpWindow.isStop("iskra przestań słuchać")) throw new AssertionError();
        window.open(50000); window.beginSpeech(58000);
        if(window.accept("dodaj jutro do kalendarza",62000)!=1) throw new AssertionError("Speech started before deadline was cut off");
        if(window.accept("tak",78000)!=0) throw new AssertionError("Speech grace is unbounded");
        window.open(80000); window.beginSpeech(90000);
        if(window.accept("tak",90001)!=0) throw new AssertionError("Speech started too late");
        System.out.println("FollowUpWindowTest: 14 checks passed");
    }
}
