package pl.emoaitab.app;
import java.util.Locale;
/** Exact, reversible commands only; compound requests stay with AI. */
public final class LocalCommandPolicy {
    private LocalCommandPolicy() {}
    public static String action(String text) {
        String s = text.toLowerCase(Locale.forLanguageTag("pl")).trim().replaceAll("[.!?]+$", "").trim();
        switch (s) {
            case "głośniej": return "volume_up";
            case "ciszej": return "volume_down";
            case "jaśniej": return "brightness_up";
            case "ciemniej": return "brightness_down";
            case "wróć do twarzy": case "pokaż swoją twarz": return "face";
            case "ile masz baterii": case "jaki jest poziom baterii": return "battery";
            default: return null;
        }
    }
}
