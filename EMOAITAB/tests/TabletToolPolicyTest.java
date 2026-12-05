package pl.emoaitab.app;
public class TabletToolPolicyTest {
    public static void main(String[] args) {
        for (int n : new int[]{0, 1, 50, 100}) if (TabletToolPolicy.percent(n) != n) throw new AssertionError();
        for (int n : new int[]{-1, 101, Integer.MAX_VALUE}) {
            try { TabletToolPolicy.percent(n); throw new AssertionError("Accepted " + n); }
            catch (IllegalArgumentException expected) { }
        }
        if (!TabletToolPolicy.allowed("capture_front_camera", false)) throw new AssertionError();
        if (!TabletToolPolicy.allowed("set_volume", false)) throw new AssertionError();
        if (TabletToolPolicy.allowed("set_volume", true)) throw new AssertionError("Greeting mutated tablet");
        if (TabletToolPolicy.allowed("capture_rear_camera", false)) throw new AssertionError();
        if (TabletToolPolicy.allowed("read_api_key", false)) throw new AssertionError();
        System.out.println("TabletToolPolicyTest: 12 checks passed");
    }
}
