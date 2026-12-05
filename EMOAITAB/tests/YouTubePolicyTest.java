import pl.emoaitab.app.YouTubePolicy;
public class YouTubePolicyTest {
    public static void main(String[] args) {
        if (!YouTubePolicy.videoResult("Warszawa – 4 minuty – kanał – odtwórz film")) throw new AssertionError("organic video");
        for (String label : new String[]{"Sponsorowane – pieski – odtwórz film", "Sponsorowany - reklama", "Kup teraz", "Subskrybuj", "Odtwórz film", "Play video"})
            if (YouTubePolicy.videoResult(label)) throw new AssertionError("not a video result: " + label);
        if (!YouTubePolicy.skipButton("Pomiń reklamy")) throw new AssertionError("visible skip");
        if (YouTubePolicy.skipButton("Kup Premium")) throw new AssertionError("not skip");
        if (!YouTubePolicy.finished(false, true, false, 0, 0)) throw new AssertionError("replay means ended");
        if (YouTubePolicy.finished(true, true, false, 100, 100)) throw new AssertionError("advert is not video end");
        if (YouTubePolicy.finished(false, false, true, 100, 100)) throw new AssertionError("paused by wake");
        if (YouTubePolicy.finished(false, false, false, 0, 0)) throw new AssertionError("unknown progress");
        float[] progress = YouTubePolicy.progress("1 minuta 2 sekundy z 3 minut 4 sekund");
        if (progress[0] != 62 || progress[1] != 184) throw new AssertionError("player timestamp");
        if (YouTubePolicy.progress("unavailable")[1] != -1) throw new AssertionError("unknown timestamp");
        for (String request : new String[]{"Puść muzykę relaksującą", "Włącz mi muzykę do snu", "Odtwórz muzykę relaksacyjną", "Proszę, puść muzykę"})
            if (!YouTubePolicy.musicRequest(request)) throw new AssertionError("music request: " + request);
        for (String request : new String[]{"Nie puszczaj muzyki", "Co to jest muzyka relaksacyjna?", "Wyłącz muzykę", "Zapisz notatkę: puść muzykę"})
            if (YouTubePolicy.musicRequest(request)) throw new AssertionError("not a playback request: " + request);
        String initial = "Muzyka relaksująca – 3 godziny – Wyświetl kanał Muzyka – Muzyka - 100 wyświetleń – odtwórz film";
        String recycled = "Muzyka relaksująca – 3 godziny –  – Muzyka - 101 wyświetleń – odtwórz film";
        if (!YouTubePolicy.resultKey(initial).equals(YouTubePolicy.resultKey(recycled))) throw new AssertionError("changing row metadata");
        if (YouTubePolicy.resultKey(initial).equals(YouTubePolicy.resultKey("Inny film – 3 godziny – kanał – odtwórz film"))) throw new AssertionError("wrong title");
        System.out.println("YouTubePolicyTest OK");
    }
}
