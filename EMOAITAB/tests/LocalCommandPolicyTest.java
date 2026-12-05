import pl.emoaitab.app.LocalCommandPolicy;
public class LocalCommandPolicyTest {
    public static void main(String[] args) {
        if (!"volume_up".equals(LocalCommandPolicy.action("Głośniej!"))) throw new AssertionError();
        if (!"battery".equals(LocalCommandPolicy.action("Ile masz baterii?"))) throw new AssertionError();
        if (!"Jestem Iskra, wasza osobista asystentka i opiekun domu".equals(LocalCommandPolicy.introduction(true))) throw new AssertionError("known speaker");
        if (!"Jestem Iskra, miło mi poznać".equals(LocalCommandPolicy.introduction(false))) throw new AssertionError("unknown speaker");
        for (String request : new String[]{"przedstaw się", "Przedstaw się!", "kim jesteś", "powiedz kim jesteś", "proszę przedstaw się"})
            if (!"introduce".equals(LocalCommandPolicy.action(request))) throw new AssertionError(request);
        for (String request : new String[]{"nie rób głośniej", "co znaczy ciszej", "ciszej i zapisz notatkę", "ustaw głośność 50", "nie przedstawiaj się", "przedstaw plan podróży"})
            if (LocalCommandPolicy.action(request) != null) throw new AssertionError(request);
        for (String request : new String[]{"Kim jestem?", "czy mnie poznajesz", "rozpoznajesz mój głos", "powiedz kim jestem"})
            if (!"identify_speaker".equals(LocalCommandPolicy.action(request))) throw new AssertionError("user identity: " + request);
        if (LocalCommandPolicy.identity(null, "Piotrek", true).contains("Jestem Iskra")) throw new AssertionError("must not introduce itself");
        if (!LocalCommandPolicy.identity(null, "Piotrek", true).contains("krótka")) throw new AssertionError("explain short sample");
        if (!LocalCommandPolicy.identity("Piotrek", "Hania", false).contains("Piotrek")) throw new AssertionError("voice takes priority");
        System.out.println("LocalCommandPolicyTest OK");
    }
}
