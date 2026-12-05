# ISKRA 0.3.0 — narzędzia tabletu i pamięć lokalna

## Polecenia

Podczas uczenia głosu nasłuch jest ciągły od pierwszego do końca piątego zdania, bez okna 10 sekund, limitu całej sesji i bez ponawiania hasła. Tylko instrukcja początkowa jest wypowiadana przed rozpoczęciem zbierania próbek; następne prośby i powtórki są wyświetlane bez TTS, żeby nie domieszać głosu ISKRY. Można anulować przyciskiem lub powiedzieć „przestań słuchać”; opuszczenie ekranu również anuluje uczenie. Nie zapisuje się niekompletnego wzorca.

- „ISKRA, ucz się głosu” — pytanie „Czyjego?”, następnie po imieniu ekran pięciu zdań. Czytaj jedno zdanie, gdy ekran pokazuje SŁUCHAM; po poprawnej próbce ISKRA prosi o następne. Za krótka lub niezgodna próbka wymaga powtórzenia. Zapis dopiero po pięciu próbkach, lokalny i zaszyfrowany. Anulowanie nie nadpisuje starego wzorca. Rozpoznanie głosu jest wskazówką dla rozmowy, nie zastępuje kontroli adresata prywatnej wiadomości.
- Po zakończeniu odpowiedzi głosowej ISKRA przez 10 sekund przyjmuje dowolną następną wypowiedź bez hasła — wariant wyraźnie wybrany przez użytkownika. Może wtedy zareagować na rozmowę domowników między sobą. Po upływie okna wraca do hasła. „Przestań słuchać”, „nie słuchaj”, „koniec” zamykają okno lokalnie; nie wymagają OpenAI. Nie jest to przerywanie odtwarzania podczas mowy ISKRY — mikrofon dekodera jest wtedy wstrzymany, żeby nie słuchała samej siebie.

- „ISKRA, co widzisz?” — AI wybiera narzędzie jednej klatki z przedniej kamery, a potem odpowiada na podstawie obrazu. Pierwsze użycie może wymagać zgody Androida.
- „ISKRA, ustaw głośność na 40 procent”, „ustaw jasność na 60 procent” — rzeczywista głośność multimediów i jasność okna ISKRY. Jasność pozostaje zapisana po restarcie; nie zmienia globalnego ustawienia Androida.
- „ISKRA, ile masz baterii?” — odczyt baterii, ładowania, sieci i zgód. AI nie otrzymuje klucza API ani nazwy sieci.
- „ISKRA, zapisz notatkę: kupić mleko”, „odczytaj notatki” — lokalny trwały zapis w bazie aplikacji.
- „ISKRA, dodaj wizytę u dentysty jutro o 15, przypomnij 30 minut wcześniej” — lokalny kalendarz i przypomnienie. Jeśli brak godziny, AI ma zapytać. Daty interpretowane w Europe/Warsaw.
- „ISKRA, przekaż Annie wiadomość: obiad jest w lodówce” — najpierw wybór zarejestrowanego domownika. Wiadomość czeka lokalnie; po stabilnym rozpoznaniu jednej osoby ISKRA pyta, czy ją odczytać. Odpowiedź: „ISKRA, odczytaj wiadomości”. Odczyt po jednej wiadomości. Wzorzec to nie uwierzytelnienie klasy bankowej; trafność rozpoznawania nadal wymaga testów z domownikami.
- „ISKRA, pokaż przepis na naleśniki” — ekran tekstu ze składnikami i krokami; przycisk powrotu lub polecenie „wróć do twarzy”.
- „ISKRA, zrób mi zdjęcie” — przednia kamera, prywatny album ISKRY. Następnie pytanie czy pokazać. „ISKRA, tak” — podgląd przez 10 sekund, potem powrót do oczu.
- „ISKRA, otwórz galerię” — systemowy wybór zdjęcia; tylko wybrane zdjęcie jest kopiowane do albumu ISKRY i pokazywane. Brak masowego dostępu do prywatnej galerii.
- „ISKRA, zrób zdjęcie do identyfikacji Anny” — tylna kamera i ręczny przycisk **Zrób zdjęcie**. Po zdjęciu powrót do oczu; lokalny model zapisuje zaszyfrowany wektor twarzy. Obraz wzorcowy nie jest wysyłany do OpenAI ani przechowywany jako zdjęcie w albumie. Jedna wyraźna twarz wymagana; informacja o wyniku w komunikacie Androida.
- „ISKRA, otwórz Kalendarz” — uruchomienie zainstalowanej aplikacji. To osobne od lokalnego kalendarza ISKRY.
- „ISKRA, co jest na ekranie?”, „przewiń w dół”, „wróć” — narzędzia usługi dostępności, po jej ręcznej aktywacji. Kliknięcie dokładnie wskazanego przycisku wymaga potwierdzenia na tablecie. Nie ma narzędzia automatycznego wpisywania haseł, zakupów ani dowolnego wykonywania kodu.

## Trwałość i prywatność

Model identyfikacji mówcy: Vosk `vosk-model-spk-0.4` (~13 MB), pobranie zatwierdzone osobno przez użytkownika. [Oficjalny katalog modeli](https://alphacephei.com/vosk/models) i [API Java](https://github.com/alphacep/vosk-api/blob/master/java/lib/src/main/java/org/vosk/Recognizer.java). Archiwum ma przypięty SHA-256 w `fetch-models.ps1`; nie jest w Git. Model tworzy wektor głosu, a aplikacja porównuje go z lokalnymi profilami. Nagrania nie są zachowywane ani wysyłane do chmury. Wzorce głosu w `encrypted_voice`, migracja bazy obecności v2→v3 zachowuje istniejące twarze. Aktualizacja twarzy zachowuje wzorzec głosu. Progi zgodności 0.78 i przewagi 0.12 wymagają kalibracji z domownikami; nie obiecywać rozpoznawania po pojedynczym „tak” ani odporności na odtworzenie nagrania.

Notatki, wydarzenia i oczekujące wiadomości są w prywatnej bazie SQLite `iskra-agenda.db`. Zdjęcia użytkowe w prywatnym katalogu `files/photos`. Aktualizacja APK zachowuje je; odinstalowanie lub wyczyszczenie danych usuwa je. Android backup aplikacji jest wyłączony. Nie ma synchronizacji z Google. Wzorce twarzy pozostają w oddzielnym szyfrowanym magazynie. Treści używane do odpowiedzi trafiają do OpenAI; głos wiadomości również jest syntezowany przez OpenAI. Surowe zdjęcie z polecenia zrobienia fotografii nie jest wysyłane do modelu.

Kontekst zwykłej rozmowy obejmuje sześć ostatnich tur w pamięci procesu, żeby „tak” po pytaniu o zdjęcie miało sens. Nie jest trwałą pamięcią notatek. Tury zapisu/odczytu wiadomości adresowanych nie trafiają do wspólnej historii. Wiadomość jest odczytywana wiernie bez kolejnego przetwarzania jej przez model rozmowy; aktualna obecność i zgoda są sprawdzane przed audio i co 500 ms. Jako dostarczona oznaczana dopiero po zakończeniu odtwarzania.

## Przypomnienia

Przy działającej twarzy sprawdzanie co 30 sekund, głos tylko poza ciszą i poza rozmową. W tle Android pokazuje powiadomienie, jeśli udzielono zgody. Alarmy są niedokładne (`setAndAllowWhileIdle`): system może je opóźniać, zwłaszcza w oszczędzaniu energii. Harmonogram odtwarzany po restarcie i aktualizacji. Nie jest to gwarantowany budzik co do sekundy. Niewypowiedziane przypomnienie pozostaje do odczytu po powrocie do aplikacji; nie jest oznaczane jako wypowiedziane po błędzie syntezy.

## Rozpoznawanie

Próba analizy klatki co 250 ms, bez kolejki gdy model jeszcze pracuje; ograniczono obraz obserwacji do 1280×720. Do oferty wiadomości potrzebne trzy kolejne zgodne obserwacje jednej osoby i przewaga wyniku nad drugim profilem. Nie znosi to braków kalibracji drzwi i wykrywania wyjścia plecami opisanych w audycie. Pomiar 424 ms obejmował załadowanie modelu i pojedynczą detekcję, nie pełne rozpoznanie ani czas do powitania.

## Weryfikacja

Uzupełnienie: na A9 sprawdzono zapis syntetycznego zdjęcia, jego wyświetlenie i automatyczny powrót po 10 sekundach; podgląd tylnej kamery i gotowy ręczny przycisk bez tworzenia fałszywego profilu. Model mówcy ładuje się, szyfrowany wektor przeżywa ponowne otwarcie bazy i zmianę zdjęcia wzorcowego. Testy polityki głosu: 6; okna kontynuacji: 14 (w tym „przestań słuchać” i rozpoczęcie zdania przed upływem 10 sekund, zakończenie później). Na dokończenie rozpoczętej wypowiedzi jest maksymalnie 20 sekund od pierwszego wyniku częściowego.

Test dostępności uruchamiany przez Android Instrumentation zwrócił brak aktywnego połączenia usługi mimo wpisu w enabled_accessibility_services. Instrumentacja zatrzymuje proces aplikacji; sam wpis ustawienia nie dowodzi aktywnego połączenia. Po końcowej instalacji trzeba sprawdzić połączenie usługi w zwykłym uruchomieniu, a w razie potrzeby ponownie włączyć ją w Androidzie. Nie raportować pełnego testu klikania innych aplikacji na podstawie samego uprawnienia.

Końcowe uruchomienie 2026-12-05: `dumpsys accessibility` potwierdził usługę ISKRA w Bound services, a logi po ostatniej instalacji potwierdziły `Accessibility connected` i `Speaker model ready: true`. MainActivity była aktywnym ekranem. To potwierdzenie podłączenia usługi i gotowości modelu, nie pełna próba klikania dowolnej aplikacji ani identyfikowania prawdziwych domowników.

Build offline, 35 testów JS i 12 sprawdzeń polityki narzędzi. Na A9: natywny stan/głośność/jasność, klatka frontu w pamięci, baza po ponownym otwarciu, idempotencja zapisu, odrzucanie dat bez strefy i z przeszłości, zgoda adresata i zmiana osoby. Model OpenAI rzeczywiście zapisał notatkę i wydarzenie oraz wywołał kamerę dla obrazu syntetycznego; test koloru na obrazie 512×512 poprawny. Wcześniejszy test jednolitego 64×64 dawał niepoprawne kolory — nie traktować testu narzędzia jako gwarancji trafności widzenia rzeczywistych scen.

Próby praktyczne z domownikami, granicą ciszy, przypomnieniami po restarcie, pełnym obiegiem wiadomości i różnymi aplikacjami Androida nadal wymagają sprawdzenia. Usługa dostępności nie daje niezawodnej obsługi każdej aplikacji: część ekranów nie udostępnia semantycznych etykiet. Operacje klikania wymagają zgodnego aktywnego pakietu, jednoznacznego przycisku i lokalnej zgody.
