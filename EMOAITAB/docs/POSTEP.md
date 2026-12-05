# Postęp wdrożenia EMOAITAB

## T00 — baza i repozytorium

**Status: zakończone.** Stan źródeł i SHA-256 zapisano w `BAZA-ISKRY.md`. Rewizja bazowa nadrzędnego repozytorium to `277b5a3`. Najnowszy test bazowy uruchomiony 2026-12-05 poleceniem `node --test` zakończył się wynikiem 26/26 zaliczonych.

**GitHub.** Repozytorium `PiotrM1974/EMOAITAB` zsynchronizowano do commita `9b423cd712b5b5ce0d7509df68f1af6b96388ffd`. Ponowny przegląd oryginalnego `PiotrM1974/EMOAI` wykazał commity `fb51a5ccf9a06c733cb8d73c8945d308cdbb0d2b` i `d4c1126902ade350f99913373d29b240f6dfd3b0`. Zastosowałem właściwą dla tabletu poprawkę: połączenie z kanałem rozmowy jest inicjowane dopiero przy wysłaniu pytania, a nie przy starcie, wyborze trybu OpenAI ani dodaniu klucza. Zachowałem lokalne ograniczenie rozmowy głosowej do słowa „ISKRA” oraz wyłączyłem spontaniczną mowę, przycisk mikrofonu i klawiaturowy skrót. Zmiany kosmetyczne usuwające końcowe puste wiersze pominięto. Ulepszeń wiadomości ze źródłami nie przeniesiono: aplikacja tabletowa nie ma jeszcze usługi pobierania i weryfikacji wiadomości, a mówienie bez wywołania „ISKRA” byłoby sprzeczne z wymaganiami.

## T01 — niezależny APK i tryb Demo

**Status: w realizacji.** Skopiowano kontrakt ISKRY, stronę, style, animacje, efekty, ustawienia, trwały zapis, salon i reguły zachowania. Przeniesiono też najnowsze poprawki arkusza stylów dla panelu ustawień oraz wydłużenia efektu śmiechu. Dodałem szkielet aplikacji Android z lokalnymi zasobami WebView, odrębnym identyfikatorem pakietu i ikoną. Strona tabletowa nie ma przycisku ani skrótu głosowego, nie pobiera obrazu i nie dzwoni do tras symulatora. Dodałem jawne działanie „Pokaż przedmiot”.

**Weryfikacja: BUILD DEBUG ZALICZONY** — po zgodzie na pobranie wtyczek Android Gradle 8.13.2 i Kotlin 2.2.20 skompilowano APK przez Gradle 8.13, JDK 21 i SDK 36. Package `pl.emoaitab.app`, `minSdk 28`, `targetSdk 35`; 138 384 059 bajtów; SHA-256 `29C6B6FAC1ED2B1A51FEA286BF151BEB89B4A18885E4323D5D0AFA83605D0E78`. APK zawiera tylko ABI arm64, Vosk z polskim modelem i ONNX Runtime wraz z YuNet/SFace. Build wymaga `android.overridePathCheck=true`, bo katalog nadrzędny zawiera polski znak; AGP zgłasza eksperymentalny charakter tej opcji. Nie instalowano na A9; build debug nie jest podpisem wydaniowym.

**Weryfikacja JS** — `node --check` dla ostatnio zmienionych modułów i parsowanie manifestu XML: bez błędów. Wcześniejszy stan miał 30/30 testów Node oraz 22 asercje Java dla reguł wejścia. Po zmianach z ostatniego commita oryginalnego EMOAI zestaw testów nie był ponownie uruchamiany.

**Zachowanie tabletowe.** Wyłączyłem spontaniczne głosowe zaczepki i automatyczne wypowiedzi o wiadomościach. Zostaną dostępne tylko za zgodą po haśle „ISKRA” albo jako powitanie po wejściu domownika.

**Logika wejścia.** Dodano czystą maszynę stanów `UNKNOWN/INSIDE/OUTSIDE` oraz regułę ciszy `FACE_ONLY/SPOKEN`. `EntryPresenceStore` zapisuje osobę, zdarzenie o unikatowym ID i status pojedynczego powitania w transakcjach SQLite; zdjęć ani klatek nie zapisuje. Test JDK `EntryPolicyTest` przeszedł 7 asercji. Baza nie jest jeszcze połączona z kamerą ani modułem powitań.

## T02 — klucz OpenAI i parowanie

**Status: serwer bazowy zaimplementowany; parowanie nieuruchomione.** Dodano natywny ekran parowania i klucza. Aplikacja przyjmuje wyłącznie adres HTTPS, wyłącza przekierowania, maskuje pole klucza i czyści je po próbie. Klucz nie jest zapisywany lokalnie ani przekazywany do WebView. Token urządzenia i adres usługi zapisuje szyfrowane AES-GCM kluczem z Android Keystore.

Prywatna usługa Node używa wyłącznie wbudowanych modułów Node 20+: TLS 1.2+, jednorazowego kodu z limitem prób i czasu, losowego tokenu urządzenia, jego skrótu SHA-256 oraz magazynu klucza OpenAI szyfrowanego AES-256-GCM. Tekstowe pytania są przekazywane do OpenAI Responses API przez usługę; `store:false`, a klucz pozostaje wyłącznie po stronie usługi. Model zwraca weryfikowane pola JSON: tekst, mimikę i dozwolony efekt wizualny. Przyciski „Demo” nie zwracają już udawanych odpowiedzi AI. Dodano instrukcję hostowania oraz trasy zgodne z ekranem aplikacji.

Dodano też jednorazowe zdjęcie przedmiotu przez Android Camera2. Użytkownik klika „Pokaż przedmiot”, potwierdza dialog o wysłaniu zdjęcia do OpenAI, a system prosi o zgodę na kamerę. Wysyłana jest jedna klatka JPEG przez HTTPS; ciągły podgląd ani zdjęcia obecności nie są wysyłane. To nie jest jeszcze rozpoznawanie domowników ani kamera wejściowa.

**Weryfikacja:** 4 wcześniejsze asercje ustawień i testy szyfrowania/parowania (4 przypadki) przechodziły. Dwa testy HTTP nie mogły połączyć się z serwerem, bo środowisko blokuje `localhost` (`EACCES`); parowanie z prawdziwym urządzeniem ani hostem TLS nie wykonano. Ostatnie zmiany przechodzą `node --check` i parsowanie manifestu XML. Odpowiedzi OpenAI, zdjęcie i camera flow nie zostały uruchomione. APK nadal nie został skompilowany.

## Kolejne zadania

T02 wymaga weryfikacji HTTP/TLS na hoście oraz próby camera flow. T03–T10 są w realizacji: lokalny wakeword „ISKRA” już zaimplementowano, lecz czeka na próbę na A9; dalsze prace obejmują ciągłe rozpoznawanie osób, profile w UI, śledzenie przekroczenia drzwi, powitania AI z twardą ciszą, release APK i próbę instalacji. Użytkownik zezwolił na pobranie Vosk Android z polskim modelem offline oraz ONNX Runtime wraz z modelami YuNet/SFace. Obrazy obecności pozostaną lokalne. Instalacja na tablecie nadal wymaga osobnego polecenia.

**T03 rozpoczęte.** Dołączono Vosk Android 0.3.75, polski model 0.22, foreground service nasłuchujący lokalnie „ISKRA”, buforowanie pytania po wykryciu słowa oraz odczyt odpowiedzi AI przez Android TTS. Dźwięk z czuwania nie jest wysyłany do usługi. ONNX Runtime 1.32.0 i modele YuNet/SFace zostały dodane do APK; kod lokalnej detekcji/embeddingu i szyfrowany magazyn embeddingów są przygotowane. Nie podłączono jeszcze analizatora ciągłego obrazu kamery, enrolmentu w ekranie aplikacji, śledzenia przekroczenia drzwi ani wywołań powitań. Logika mowy i modeli wymaga próby na fizycznym A9.

**Poprawka wizualizacji pogody.** Usunięto szeroki selektor CSS, który włączał wszystkie warstwy pogodowe przy każdym stanie `weather-*`. Każdy warunek odsłania teraz wyłącznie swój przypisany efekt, np. słońce bez deszczu. Poprawkę spakowano do APK z powyższym hashem.

## Bieżący stan — 2026-12-05

**Dopasowanie do Galaxy Tab A9.** Widok twarzy korzysta teraz z większej części dostępnego obszaru, zachowuje skalowalne wektorowe efekty i ma osobny układ dla tabletu trzymanego pionowo. Mimika ma lepiej widoczne przejścia i poświatę na dużym ekranie. Pogoda używa delikatnego tła i większych, czytelnych detali; animowane są tylko warstwy przypisane do aktualnego stanu, więc słońce nie odsłania deszczu. Dodano też obsługę ograniczenia ruchu systemowego.

**Kamera wejściowa i powitania.** Dodano foreground service kamery tylnej z próbkowaniem obrazu do 1920×1080, lokalnym YuNet/SFace i przejściami przez linię drzwi. Klatki są przetwarzane w pamięci, profile twarzy mają szyfrowane embeddingi, a zdjęcia nie są zapisywane. Potwierdzone wejście wywołuje powitanie przez usługę AI; godziny ciszy ograniczają reakcję do mimiki. Ekran aplikacji zawiera rejestrację i usuwanie profili. Kod nie został jeszcze zweryfikowany na fizycznym A9 — działanie kamery w tle, ustawienie linii drzwi, wydajność oraz zgody Androida wymagają próby na urządzeniu.

**Bieżąca kompilacja.** `:app:assembleDebug` zakończyło się `BUILD SUCCESSFUL`. APK ma 138 433 703 bajty, SHA-256 `61C91A3E297DE803A62F2AE57266C3AE6532CF9C868314E91D571A00F0107A54`. `node --check` dla `app.mjs`, `service/src/server.mjs` i `service/src/responses.mjs` nie zgłosił błędów. Kompilacja Kotlin raportuje ostrzeżenia o przestarzałych API Androida, bez błędów. To wariant debug; nie zainstalowano go na tablecie i nie ma jeszcze podpisu wydaniowego.

**GitHub.** Źródła i dokumentację (56 plików) zsynchronizowano na `main`. Drzewo źródeł i główny `.gitignore` naprawiono w commicie `d66d0bbf9865adbe40fd1ab441fa4eda0890914e`; ten wpis stanu zapisano w commicie `2be1ace1253828d07ceaff9193b4ebe62b0210e8`. Pominięto lokalny plik SDK, pobrane modele i wygenerowany APK.

**Następne kroki.** Na A9 sprawdzić orientację, pogodę, mimikę, animacje, zużycie zasobów, uprawnienia kamery/mikrofonu, wakeword, przejście przez drzwi i ciszę nocną. Po kalibracji progu wejścia przygotować podpisany wariant instalacyjny. Sama udana kompilacja nie potwierdza jeszcze poprawnego działania na urządzeniu.

## Pierwsze uruchomienie na Galaxy Tab A9 — 2026-12-05

ADB wykrył SM-X110 z Androidem 16. Pierwsze uruchomienie ujawniło awarię przy tworzeniu `MainActivity`: `Handler(mainLooper)` odczytywał kontekst przed `onCreate()`. Handler jest teraz tworzony leniwie. Kolejna próba ujawniła też, że absolutne ścieżki `/styles.css`, `/emo.css` i `/app.mjs` nie pasują do ograniczonego asset loadera WebView. Zmieniono je na ścieżki względne. Po poprawkach APK instaluje się, EMOAITAB pozostaje na pierwszym planie, a zrzut z A9 pokazuje działające style, układ i twarz ISKRY bez nowego błędu startu.

Na A9 pakiet Panelu komputera `com.galaxytaba9.usbmonitor` został zatrzymany i odwracalnie wyłączony przez Androida; nie odinstalowano go ani nie kasowano jego danych. Desktopowa aplikacja „USB Monitor i Panel PC” była już nieaktywna.

Mikrofon ma przyznane uprawnienie Androida; kamera pozostaje nieprzyznana. Nie dodano profilu domownika ani nie sprawdzono jeszcze rozpoznawania przy drzwiach, wakeword, AI, pogody i reakcji w pełnym przepływie. APK z poprawkami ma 138 434 491 bajtów, SHA-256 `425C4A27663549DD18D146D2AD0E9898ABE911E2AA7D4E5B0A58CC4D1291DCBC`. To nadal build debug, bez podpisu wydaniowego.

## Samodzielne OpenAI i konfiguracja USB — 2026-12-05

Zgodnie z decyzją użytkownika klucz OpenAI jest teraz szyfrowany na tablecie (AES-GCM, Android Keystore), a pytania idą bezpośrednio do Responses API. Domyślny model: gpt-4.1-mini; obraz i uporządkowana mimika. Dotychczasowy serwer nie jest wymagany przez aktywny przepływ Androida. Klucza nie przekazuje się do WebView.

Panel Windows: windows/ISKRA-USB.cmd (PowerShell WinForms, bez instalowania zależności). Wybierz tablet, otwórz konfigurację, przepisz kod z tabletu, wklej klucz i wyślij. Potem na tablecie Wróć do ISKRY. ADB używa dynamicznego portu, klucz jest wysyłany w pamięci, bez pliku i argumentów procesu. Odbiornik działa na loopback wyłącznie w ustawieniach; kod sesji, pięć prób, pięć minut oraz pięć sekund na całe żądanie. Po opuszczeniu ustawień zamyka się.

Weryfikacja: build debug udany, instalacja A9 udana, oczy pełnoekranowe widoczne, gest ustawień działa; błędny kod USB zwraca ERROR i nie zapisuje magazynu klucza; po zamknięciu ustawień tunel zwraca EOF. Składnia panelu i dostępność WinForms/ADB sprawdzone. Przegląd kodu wykrył i poprawiono limity czasu procesów ADB i wolnych żądań. Nie wykonano jeszcze prawdziwego żądania OpenAI ani transferu prawdziwego klucza — klucz wpisuje użytkownik w panelu. Kamera, wakeword, identyfikacja i powitania nadal wymagają prób funkcjonalnych.

Naprawiono awarię pełnego ekranu: ukrywanie pasków Androida następuje po utworzeniu widoku. Usunięto dolny napis i wyłączono domyślne niebieskie podświetlenie dotknięcia WebView. Pakiet Wredek odinstalowano z danymi na polecenie użytkownika.

Dokumentacja modelu: https://developers.openai.com/api/docs/models/gpt-4.1-mini
