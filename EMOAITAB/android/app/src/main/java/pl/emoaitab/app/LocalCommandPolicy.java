package pl.emoaitab.app;
import java.util.Locale;
/** Exact, reversible commands only; compound requests stay with AI. */
public final class LocalCommandPolicy {
    private LocalCommandPolicy() {}
    public static String action(String text) {
        String s = text.toLowerCase(Locale.forLanguageTag("pl")).trim().replaceAll("[.!?]+$", "").trim();
        switch (s) {
            case "wyłącz youtube": case "zamknij youtube": case "wyłącz film": case "zamknij film": return "youtube_close";
            case "wstrzymaj film": case "zatrzymaj film": case "pauza": return "youtube_pause";
            case "wznów film": case "kontynuuj film": case "wznów youtube": return "youtube_resume";
            case "przedstaw się": case "kim jesteś": case "powiedz kim jesteś": case "proszę przedstaw się":
            case "przedstaw się proszę": case "czy możesz się przedstawić": case "powiedz coś o sobie": return "introduce";
            case "głośniej": return "volume_up";
            case "ciszej": return "volume_down";
            case "jaśniej": return "brightness_up";
            case "ciemniej": return "brightness_down";
            case "wróć do twarzy": case "pokaż swoją twarz": return "face";
            case "ile masz baterii": case "jaki jest poziom baterii": return "battery";
            default: return null;
        }
    }
    public static String introduction(boolean recognized) {
        return recognized ? "Jestem Iskra, wasza osobista asystentka i opiekun domu" : "Jestem Iskra, miło mi poznać";
    }
}
