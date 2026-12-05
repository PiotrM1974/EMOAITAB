package pl.emoaitab.app;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.math.BigDecimal;

/** Expands ambiguous notation before TTS, without changing quantities or converting units. */
public final class PolishSpeechText {
    private PolishSpeechText() {}
    public static String normalize(String text) {
        String out = text.replaceAll("\\[([^\\]]+)\\]\\(https?://[^)]+\\)", "$1");
        out = unit(out, "km\\s*/\\s*h", "kilometr na godzinę", "kilometry na godzinę", "kilometrów na godzinę", "kilometra na godzinę");
        out = unit(out, "m\\s*/\\s*s", "metr na sekundę", "metry na sekundę", "metrów na sekundę", "metra na sekundę");
        out = unit(out, "(?:°\\s*C|℃)", "stopień Celsjusza", "stopnie Celsjusza", "stopni Celsjusza", "stopnia Celsjusza");
        out = unit(out, "hPa", "hektopaskal", "hektopaskale", "hektopaskali", "hektopaskala");
        out = unit(out, "mm", "milimetr", "milimetry", "milimetrów", "milimetra");
        out = unit(out, "cm", "centymetr", "centymetry", "centymetrów", "centymetra");
        out = unit(out, "km", "kilometr", "kilometry", "kilometrów", "kilometra");
        out = unit(out, "kg", "kilogram", "kilogramy", "kilogramów", "kilograma");
        out = unit(out, "%", "procent", "procent", "procent", "procent");
        out = out.replaceAll("(?iu)\\bcelsjuszowych\\b", "Celsjusza");
        out = out.replaceAll("(?iu)(?<!\\p{L})np\\.(?=\\s|$)", "na przykład");
        out = out.replaceAll("(?iu)(?<!\\p{L})m\\.in\\.(?=\\s|$)", "między innymi");
        out = out.replaceAll("(?iu)(?<!\\p{L})itd\\.(?=\\s|$)", "i tak dalej");
        out = out.replaceAll("(?iu)(?<!\\p{L})itp\\.(?=\\s|$)", "i tym podobne");
        return out;
    }
    private static String unit(String text, String symbol, String one, String few, String many, String fractional) {
        Pattern pattern = Pattern.compile("(?<![\\p{L}\\d.,])(-?\\d+(?:[,.]\\d+)?)\\s*" + symbol + "(?=$|[\\s,.;:!?()])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        Matcher matcher = pattern.matcher(text);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String number = matcher.group(1).replace('.', ',');
            BigDecimal amount = new BigDecimal(number.replace(',', '.')).abs();
            String word;
            if (number.contains(",")) word = fractional;
            else if (amount.compareTo(BigDecimal.ONE) == 0) word = one;
            else {
                int lastTwo = amount.remainder(new BigDecimal(100)).intValue();
                int last = lastTwo % 10;
                word = last >= 2 && last <= 4 && !(lastTwo >= 12 && lastTwo <= 14) ? few : many;
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(number + " " + word));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
