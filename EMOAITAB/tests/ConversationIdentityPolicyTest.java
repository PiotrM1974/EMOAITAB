import pl.emoaitab.app.ConversationIdentityPolicy;
public class ConversationIdentityPolicyTest {
    public static void main(String[] args) {
        if (!"dad".equals(ConversationIdentityPolicy.speaker("dad", true))) throw new AssertionError("voice owns turn");
        if (ConversationIdentityPolicy.speaker("dad", false) != null) throw new AssertionError("expired voice");
        if (ConversationIdentityPolicy.speaker(null, true) != null) throw new AssertionError("unknown voice");
        if (ConversationIdentityPolicy.canReadPrivate("dad", "child", "child")) throw new AssertionError("bystander private data");
        if (ConversationIdentityPolicy.canReadPrivate("dad", "child", "dad")) throw new AssertionError("mismatched face");
        if (ConversationIdentityPolicy.canReadPrivate(null, "child", "child")) throw new AssertionError("unknown speaker");
        if (!ConversationIdentityPolicy.canReadPrivate("dad", "dad", "dad")) throw new AssertionError("matched recipient");
        System.out.println("ConversationIdentityPolicyTest OK");
    }
}
