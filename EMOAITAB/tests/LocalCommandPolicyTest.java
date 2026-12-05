import pl.emoaitab.app.LocalCommandPolicy;
public class LocalCommandPolicyTest {
    public static void main(String[] args) {
        if (!"volume_up".equals(LocalCommandPolicy.action("Głośniej!"))) throw new AssertionError();
        if (!"battery".equals(LocalCommandPolicy.action("Ile masz baterii?"))) throw new AssertionError();
        for (String request : new String[]{"nie rób głośniej", "co znaczy ciszej", "ciszej i zapisz notatkę", "ustaw głośność 50"})
            if (LocalCommandPolicy.action(request) != null) throw new AssertionError(request);
        System.out.println("LocalCommandPolicyTest OK");
    }
}
