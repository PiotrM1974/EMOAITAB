package pl.emoaitab.app;
import java.util.Locale;
public final class YouTubePolicy {
    private YouTubePolicy() {}
    public static boolean videoResult(String label) {
        String s = label.toLowerCase(Locale.ROOT);
        return s.contains(" – ") && (s.endsWith("odtwórz film") || s.endsWith("play video")) && !s.contains("sponsor") && !s.contains("reklama") && !s.startsWith("ad ");
    }
    public static String resultKey(String label) {
        if (!videoResult(label)) return "";
        String[] parts = label.replace(' ', ' ').split(" – ", 3);
        return parts.length >= 2 ? parts[0].trim() + " – " + parts[1].trim() : "";
    }
    public static boolean musicRequest(String text) {
        String s = text.toLowerCase(Locale.forLanguageTag("pl")).trim().replaceFirst("^proszę[, ]+", "");
        return s.matches("^(puść|pusc|włącz|wlacz|odtwórz|odtworz) +.*") && s.contains("muzyk");
    }
    public static boolean skipButton(String label) {
        return java.util.Arrays.asList("Pomiń", "Pomiń reklamę", "Pomiń reklamy", "Skip ad", "Skip ads").contains(label);
    }
    public static boolean finished(boolean ad, boolean replay, boolean paused, float position, float maximum) {
        return !ad && !paused && (replay || (Float.isFinite(position) && Float.isFinite(maximum) && maximum > 0 && position >= maximum));
    }
    public static float[] progress(String label) {
        String[] parts = label.replace('\u00a0', ' ').split(" (?:z|of) ", 2);
        if (parts.length != 2) return new float[]{-1, -1};
        float[] result = new float[2];
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(\\d+)\\s*(godzin\\p{L}*|hours?|minut\\p{L}*|minutes?|sekund\\p{L}*|seconds?)", java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE);
        for (int i=0; i<2; i++) {
            java.util.regex.Matcher matcher = pattern.matcher(parts[i]);
            boolean found = false;
            while (matcher.find()) {
                found = true; String unit = matcher.group(2).toLowerCase(Locale.ROOT);
                int multiplier = unit.startsWith("godzin") || unit.startsWith("hour") ? 3600 : unit.startsWith("minut") ? 60 : 1;
                result[i] += Integer.parseInt(matcher.group(1)) * multiplier;
            }
            if (!found) result[i] = -1;
        }
        return result;
    }
}
