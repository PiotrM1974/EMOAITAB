# Odsłuch i usuwanie wpisów — 0.5.0, versionCode 7

## Usuwanie notatek i kalendarza

Zgłoszenie: zamiast skasować wskazaną notatkę AI powtarzała treść. W kodzie była tylko ogólna funkcja cancel_item; raportowała sukces także dla nieistniejącego id. Dodano jawne delete_note oraz cancel_event, obowiązek pobrania identyfikatora z aktualnej listy i sprawdzenie rzeczywistej zmiany w bazie. cancel_item zachowano jako kompatybilny alias z takim samym sprawdzaniem.

list_notes/list_events przyjmują query (fragment treści), umożliwiają wyszukanie wpisu poza pierwszą stroną, notatki zwracane są od najnowszych, wydarzenia także z przeszłości. Maksymalnie 30 wyników; po osiągnięciu limitu AI ma zawęzić zapytanie. Przy kilku pasujących wpisach ma zapytać o treść/termin. Usunięcie to oznaczenie cancelled=1; wpis znika z aktywnych list, a wydarzenie przestaje kwalifikować się do przypomnień i alarm jest przeliczany.

Test `agenda_delete` na A9, z rzeczywistym OpenAI i osobną tymczasową bazą:

- zapis notatki → „Skasuj tę notatkę, którą przed chwilą kazałem ci zapisać” → brak aktywnego wpisu;
- dodanie wydarzenia → „Odwołaj to wydarzenie i skasuj przypomnienie o nim” → brak wydarzenia i alarmu;
- dwie niejednoznaczne notatki → obie zachowane;
- odrzucone nieznane id, niewłaściwy typ wpisu i id niepobrane z listy;
- testowe rekordy nie zmieniają właściwej bazy użytkownika.

## Mikrofon i dokładniejsza transkrypcja

Na SM-X110 sprawdzono: mono PCM16 16 kHz, wbudowany mikrofon, źródło VOICE_RECOGNITION. W osobnej sesji NS i AEC dawały się przełączać; AGC było niedostępne. Nie ma wdrożonego suwaka sprzętowej czułości. Metadana sensitivity=-41 dB nie jest ustawieniem wzmocnienia.

Użytkownik jawnie zatwierdził płatne przesyłanie dźwięku polecenia do OpenAI po ISKRA oraz w aktywnym 10-sekundowym oknie kontynuacji. Czuwanie i pięciozdaniowa nauka głosu pozostają lokalne.

IskraAudioInput zastępuje zamknięty SpeechService Vosk: posiada jeden AudioRecord i włączone NS/AEC, dostarcza próbki do lokalnego Vosk i ograniczonego bufora RAM. CommandAudioBuffer otwiera eksport dopiero od końca słowa ISKRA (lokalne znaczniki czasu Vosk) albo od początku okna kontynuacji. Maksymalnie 30 sekund; zbyt długie polecenie jest odrzucane zamiast obcinania początku. Dźwięk nie jest zapisywany na dysku. Pauza na odpowiedź ISKRY, stop i nauka głosu zamykają eksport i zerują bufor. Słowo wywołujące i identyfikacja mówcy pozostają lokalne.

OpenAiTranscription wysyła WAV w pamięci na stały adres HTTPS `/v1/audio/transcriptions`, model gpt-4o-transcribe, język pl. Klucz pobierany z istniejącego bezpiecznego magazynu. Nie ma wysyłania nagrania na alternatywny host ani automatycznego wykonania tekstu Vosk po awarii transkrypcji. Błąd oznacza prośbę o powtórzenie; spóźniony wynik anulowanej sesji jest ignorowany.

Testy: 35 Node PASS; CommandAudioBufferTest PASS (czuwanie, granica wywołania, stop, kontynuacja, błędna granica, przekroczenie limitu); Gradle assembleDebug PASS; instalacja na tablecie zachowująca dane. W rzeczywistym teście użytkownik potwierdził poprawny dzień, godzinę i treść zdania „w czwartek o siedemnastej trzydzieści odbieram przesyłkę”. Log potwierdził sukces transkrypcji w 1248 ms; NS=true, AEC=true. To nie jest gwarancja bezbłędności w hałasie ani pełny test wszystkich odległości i domowników.

Diagnostyka `dumpsys activity service pl.emoaitab.app/.IskraVoiceService` pokazuje NS/AEC, chwilowy RMS w dBFS i procent przesterowanych próbek. Log IskraAudio zawiera status, czas i długość nagrania, bez tekstu/dźwięku/kluczy. Tryb instrumentacji `microphone_capabilities` nie rozpoczyna nagrywania i odtwarza poprzednie ustawienia swojej sesji. Po instrumentacji zawsze uruchomić MainActivity.

Dokumentacja API: https://developers.openai.com/api/docs/guides/speech-to-text oraz https://developer.android.com/reference/android/media/audiofx/NoiseSuppressor . Dokładność i opóźnienie zależą też od akustyki, odległości, sieci i usługi transkrypcji. Nie deklarować „doskonałego” odsłuchu.
