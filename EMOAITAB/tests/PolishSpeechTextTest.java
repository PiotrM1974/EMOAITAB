package pl.emoaitab.app;

public class PolishSpeechTextTest {
    private static int checks;
    private static void expect(String input, String expected) {
        String actual = PolishSpeechText.normalize(input);
        if (!actual.equals(expected)) throw new AssertionError(input + " -> " + actual + "; expected " + expected);
        checks++;
    }
    public static void main(String[] args) {
        expect("Wiatr 8,6 km/h.", "Wiatr 8,6 kilometra na godzinę.");
        expect("1 km/h, 2 km/h, 5 km/h", "1 kilometr na godzinę, 2 kilometry na godzinę, 5 kilometrów na godzinę");
        expect("12 km/h; 14 km/h; 22 km/h; 21 km/h", "12 kilometrów na godzinę; 14 kilometrów na godzinę; 22 kilometry na godzinę; 21 kilometrów na godzinę");
        expect("2.8°C i -1 °C", "2,8 stopnia Celsjusza i -1 stopień Celsjusza");
        expect("0°C, 2°C, 5°C, -12°C", "0 stopni Celsjusza, 2 stopnie Celsjusza, 5 stopni Celsjusza, -12 stopni Celsjusza");
        expect("-2,5℃", "-2,5 stopnia Celsjusza");
        expect("3 m/s, 0,5 m/s", "3 metry na sekundę, 0,5 metra na sekundę");
        expect("1013 hPa i 2 mm", "1013 hektopaskali i 2 milimetry");
        expect("2,5 mm oraz 1 cm", "2,5 milimetra oraz 1 centymetr");
        expect("1%, 2%, 25,5%", "1 procent, 2 procent, 25,5 procent");
        expect("5 km i 2 kg", "5 kilometrów i 2 kilogramy");
        expect("np. deszcz, m.in. rano, itd.", "na przykład deszcz, między innymi rano, i tak dalej");
        expect("[Open-Meteo](https://open-meteo.com/)", "Open-Meteo");
        expect("Data 05.12.2026, godzina 14:30, numer 12345.", "Data 05.12.2026, godzina 14:30, numer 12345.");
        expect("Wartość 3 kWh i 2 mmol.", "Wartość 3 kWh i 2 mmol.");
        expect("5 stopni celsjuszowych", "5 stopni Celsjusza");
        System.out.println("PolishSpeechTextTest: " + checks + " checks passed");
    }
}
