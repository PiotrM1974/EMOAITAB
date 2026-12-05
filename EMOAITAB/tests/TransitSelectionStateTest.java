import pl.emoaitab.app.TransitSelectionState;
public class TransitSelectionStateTest {
    public static void main(String[] args) {
        TransitSelectionState state = new TransitSelectionState();
        if (state.get("speaker-a", 0) != null) throw new AssertionError("no previous route");
        state.remember("start", "end", "speaker-a", 1, 1000);
        if (state.get("speaker-b", 2000) != null) throw new AssertionError("different speaker");
        if (!"end".equals(state.get("speaker-a", 2000).destination)) throw new AssertionError("destination changed");
        state.remember("another-start", "another-end", "speaker-b", 1, 2000, "driving");
        if (!"end".equals(state.get("speaker-a", 3000).destination)) throw new AssertionError("other speaker overwrote route");
        if (!"driving".equals(state.get("speaker-b", 3000).mode)) throw new AssertionError("lost driving context");
        if (TransitSelectionState.choose(0, 1, 3) != 2) throw new AssertionError("next option");
        if (TransitSelectionState.choose(0, 3, 3) != -1) throw new AssertionError("invented fourth option");
        if (TransitSelectionState.choose(2, 1, 1) != -1) throw new AssertionError("only one option");
        if (TransitSelectionState.choose(1, 2, 3) != 1) throw new AssertionError("explicit first");
        if (state.get("speaker-a", 601001) != null) throw new AssertionError("expired route");
        System.out.println("TransitSelectionStateTest OK");
    }
}
