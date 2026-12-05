# Przejęcie EMOAITAB przez Codex

Najnowsza wersja robocza **0.7.0 (9)**. Czytaj najpierw [YouTube i muzyka](YOUTUBE-POPRAWKI-2026-12-05.md), [autostart](AUTOSTART.md) i [rozpoznawanie](ROZPOZNAWANIE-DIAGNOSTYKA.md). Próg głosu **0,70** ustawiono na wyraźne polecenie użytkownika; minimum 150 klatek i przewaga 0,12 pozostają. Nie przedstawiać tego jako gwarancji braku pomyłek. Wzorce są wyłącznie na tablecie. HOME uruchamia ISKRĘ po odblokowaniu po restarcie; nie obchodzimy blokady Androida. Wi-Fi aktualizacje zachowują dotychczasowe zasady podpisu i potwierdzania instalacji.

Poprzednia wersja **0.6.0 (8)**: [Mapy, rozmówca i koszty, status testów oraz otwarte problemy](MAPY-I-KOSZTY-0.6.0.md). Głos ma pierwszeństwo przed twarzą w ustalaniu rozmówcy; stare wymaganie personalizacji wyłącznie z twarzy nie obowiązuje. Nie uznawać numerów linii ani pełnej tabeli godzin za zweryfikowane bez nowych testów.

Poprzednia wersja **0.5.0 (7)**: [odsłuch OpenAI i usuwanie wpisów](ODSLUCH-I-USUWANIE-0.5.0.md). Użytkownik zatwierdził płatną transkrypcję dźwięku aktywnych poleceń, po ISKRA i w oknie kontynuacji. Nie wysyłać czuwania ani nauki głosu. Jeden AudioRecord, NS/AEC, bufor w RAM z granicą wywołania, gpt-4o-transcribe/pl. Test prawdziwej wypowiedzi użytkownik potwierdził. Usuwanie notatek/wydarzeń zweryfikowane rzeczywistym AI na osobnej bazie, wraz z wyłączeniem przypomnień.

Poprzednia wersja: **0.4.0 (versionCode 5)**. [Rozpoznawanie rozmówcy i test przedniej kamery](ROZMOWCA-0.4.0.md) zastępuje założenia o obserwacji drzwi. Powitania przy wejściu usunięte z działania. Rozpoznawanie aktywne tylko podczas rozmowy; personalizacja z lokalnego wyniku twarzy. Test z użytkownikiem potwierdzony: rozpoznanie przednią kamerą po około 1.4–1.5 s, poprawny wołacz w odpowiedzi. Dwa wcześniejsze profile tej samej osoby powodowały konflikt — połączono je za zgodą użytkownika, bez obniżania progów. Szczegóły w raporcie 0.4.0.

Poprzednia poprawka: **0.3.1 (versionCode 4)**, ograniczenie obciążenia ONNX i usunięcie wyścigu przy zamykaniu modelu twarzy. Patrz [raport responsywności](NAPRAWA-RESPONSYWNOSCI-0.3.1.md). Diagnostyka usług: `adb shell dumpsys activity service pl.emoaitab.app/.IskraVoiceService` oraz analogicznie `.DoorPresenceService`; nie wypisują kluczy ani treści wypowiedzi. Test modelu: instrumentacja z `-e mode face_performance`, po niej ponownie uruchom MainActivity.

## Aktualizacja: narzędzia tabletu 0.3.0

Dodatkowo użytkownik wybrał 10 sekund dowolnej kontynuacji wypowiedzi po odpowiedzi (bez ponownego ISKRA), lokalne zakończenie „przestań słuchać” oraz identyfikację mówcy. Zgodził się na pobranie Vosk spk 0.4. Polecenie „ucz się głosu” ma zapytać czyjego, a po imieniu uruchomić pięć zdań wyświetlanych kolejno. Moduły: VoiceEnrollmentActivity, VoiceIdentity, VoiceMatchPolicy, SpeakerModelFiles, FollowUpWindow; integracja w IskraVoiceService. Nie mylić identyfikacji mówcy z transkrypcją. Nie zmieniaj wybranego swobodnego okna na filtrowanie tylko komend bez uzgodnienia z użytkownikiem. Miej świadomość ryzyka reakcji na rozmowę innych w tym oknie.

Nowsze decyzje i bieżąca implementacja są w [FUNKCJE-0.3.0.md](FUNKCJE-0.3.0.md). Zastępują wcześniejsze stwierdzenie o braku kontekstu rozmowy i ograniczeniu kamery do regexu. AI ma funkcje do kamery, głośności/jasności, lokalnych notatek/kalendarza, wiadomości, zdjęć, ekranu treści i nawigacji. Lokalny kalendarz/notatki i pytanie adresata przed odczytem zostały wybrane przez użytkownika. Osobno zatwierdzono i włączono usługę dostępności Androida. Nie oznacza to zgody na dowolne zakupy, wysyłanie poza aplikację czy zmianę uprawnień.

Nowe moduły: TabletTools, TabletToolPolicy, FrontCameraCapture, LocalAgenda, AgendaReminderReceiver, MemoryDelivery, ContentActivity, EnrollmentActivity, PhotoPickerActivity, TabletAccessibilityService. DiagnosticsInstrumentation `-e mode tablet_tools` testuje je i wykonuje kilka żądań OpenAI; po każdym uruchomieniu instrumentacji ponownie uruchom MainActivity, bo Android kończy proces testowanej aplikacji. Nie zostawiaj użytkownika na pulpicie. Testy tworzą i anulują oznaczone wpisy DIAG oraz usuwają własne syntetyczne zdjęcie; nie wolno czyścić danych użytkownika.

Wersja APK: versionCode 3, versionName 0.3.0. Używa tego samego podpisu co aktualizacje Wi-Fi. Po kolejnej zmianie wymagającej wydania zwiększ versionCode. W komunikatach nie obiecuj, że AI ma nieograniczony dostęp do całego Androida; zakres wynika z narzędzi i faktycznych zgód systemowych.

Stan: 2026-12-05. Repozytorium: https://github.com/PiotrM1974/EMOAITAB. Projekt Android znajduje się w podkatalogu `EMOAITAB/android`, nie w katalogu głównym repozytorium. Nie przenoś automatycznie rozwiązań z historycznych planów bez sprawdzenia aktualnego kodu i poniższych decyzji.

## Polecenie startowe dla Codex

> Przeczytaj EMOAITAB/docs/CODEX-PRZEJECIE.md, EMOAITAB/docs/AKTUALIZACJE-WIFI.md i audyt. Sprawdź bieżący kod oraz dostępne środowisko. Przygotuj na tym komputerze budowanie i przesyłanie podpisanych aktualizacji ISKRY do Galaxy Tab A9 w tej samej sieci Wi-Fi. Przed instalowaniem brakujących narzędzi lub zależności poproś o zgodę. Zachowaj istniejący podpis aplikacji i dane tabletu. Nie odczytuj ani nie zapisuj w repozytorium klucza OpenAI. Kontynuuj projekt zgodnie z najnowszymi decyzjami użytkownika, weryfikuj wyniki i synchronizuj zatwierdzone zakresem zmiany do repozytorium.

## Środowisko na nowym komputerze

1. Sprawdź dostępne Git, PowerShell, JDK, Gradle i Android SDK. Repozytorium można pobrać przez Git lub dostępny konektor GitHub. Nie zakładaj istnienia ścieżek z poprzedniego komputera.
2. Sprawdzony zestaw: JDK 21, Gradle 8.13, Android SDK platform 36, AGP 8.13.2, Kotlin Android 2.2.20. minSdk 28, targetSdk 35, ABI arm64-v8a. Wersje zależności sprawdzaj w plikach Gradle. ADB jest opcjonalny do diagnostyki USB, nie jest potrzebny do aktualizacji Wi-Fi. Node jest potrzebny do testów JS.
3. Przed pobieraniem lub instalacją brakujących komponentów uzyskaj zgodę użytkownika. Nie instaluj niczego globalnie bez potrzeby. Ustaw JAVA_HOME, ANDROID_HOME lub lokalny `android/local.properties` z sdk.dir. Nie commituj lokalnych ścieżek.
4. Ustaw GRADLE_USER_HOME na lokalny cache, np. `EMOAITAB/android/.gradle-home`. Pierwszy build na nowym komputerze potrzebuje dostępu do Google Maven, Maven Central i Gradle Plugin Portal. `--offline` stosuj dopiero po zapełnieniu cache.
5. Modele nie są w Git. Po zgodzie na pobranie uruchom `EMOAITAB/android/fetch-models.ps1`: polski Vosk oraz YuNet/SFace, z weryfikacją SHA-256. Pliki trafiają do `android/models` i są pakowane jako assets. Sam build bez modeli nie dowodzi gotowości rozpoznawania mowy i twarzy.
6. Zachowaj zgodny podpis. Obecny debug APK używa magazynu opisanego w instrukcji Wi-Fi. Uzyskaj od właściciela jego bezpieczną kopię poza repozytorium. Domyślny nowy debug.keystore na nowym komputerze NIE jest zgodnym kluczem. Nie obchodź odrzucenia podpisu przez odinstalowanie aplikacji, bo utracisz dane. Docelowy podpis release wymaga osobnego planu migracji.
7. Z katalogu głównego repozytorium: `gradle -p EMOAITAB/android :app:assembleDebug --console=plain`. Sprawdź kod wyjścia i `:app:signingReport`. Wynik: `EMOAITAB/android/app/build/outputs/apk/debug/app-debug.apk`. Zwiększ versionCode dla kolejnego wydania. Nie commituj APK, cache, modeli ani magazynu podpisu.

## Wysyłanie i sprawdzanie aktualizacji

Stosuj instrukcję Wi-Fi. Nie potrzebujesz osobnego serwera ani programu Windows: stronę odbioru udostępnia tablet po otwarciu ukrytego menu. Poproś użytkownika o aktualny adres i kod sesji; nie używaj adresu/portu/kodu z dawnych testów. W przeglądarce wybierz APK i kod. Przy automatyzacji HTTP endpoint to `POST /upload`, body to surowe bajty APK, nagłówki `Origin` równe adresowi sesji oraz `X-Iskra-Code`. Nie używaj multipart. Ograniczenia: 250 MiB, 150 s transferu, 10 minut sesji. APK jest publicznym artefaktem kodu; klucza OpenAI nie wysyła się tym endpointem.

Tablet sprawdza pakiet `pl.emoaitab.app`, identyczny certyfikat i nie starszy versionCode. Potem instalację potwierdza się na tablecie; nie jest to cicha zdalna instalacja. Zgoda Androida na instalowanie z tego źródła została udzielona na dotychczasowym tablecie. Na nowym urządzeniu uzyskaj wyraźną zgodę przed jej zmianą. Zwykła aktualizacja zachowuje dane; nie czyść danych i nie odinstalowuj aplikacji.

Po instalacji sprawdź start oczu, menu, nasłuch ISKRA, odpowiedź, kamerę i ustawienia bez ujawniania klucza. Bez ADB poproś o potwierdzenie na tablecie; nie twierdź, że samo HTTP 200 oznacza instalację. Serwer kończy działanie po transferze lub opuszczeniu ekranu. Nie wystawiaj portu w Internecie.

## Obowiązujące decyzje produktu

- Samodzielny APK na A9, bez stale działającego komputera czy serwera. Lokalne zasoby WebView renderują twarz; aplikacja nie jest otwierana jako strona w przeglądarce.
- Start: wyłącznie oczy. Ustawienia po przytrzymaniu około 1,5 s; konfiguracja API tylko z menu. Nie przywracaj panelu klucza na start ani przycisku rozmowy.
- Słowo wybudzające ISKRA, lokalny Vosk. Zwykłe rozmowy domowników nie mają uruchamiać odpowiedzi.
- Przednia kamera: widzenie i obserwacja drzwi. Tylna: tylko wzorcowe zdjęcia domowników.
- Powitanie konkretnej osoby przy wejściu, bez powtórek podczas ruchu w domu. Kolejne dopiero po wyjściu i ponownym wejściu. Cisza: powitania wyłącznie mimiką.
- OpenAI odpowiada bezpośrednio z tabletu. Klucz w AES-GCM/Keystore. Nie loguj klucza, nie kopiuj go do repo ani na nowy komputer.
- Pogoda domyślnie Warszawa, Polska, rzeczywiste dane Open-Meteo. Wiadomości z aktualnego RSS RMF24. Nie dopowiadaj treści artykułów na podstawie samych nagłówków.
- Głos OpenAI marin / gpt-4o-mini-tts: figlarny, lekko kreskówkowy, wyraźny polski, tempo 1.12; poważne tematy spokojnie. PolishSpeechText rozwija jednostki, np. km/h → kilometrów na godzinę, °C → stopni Celsjusza. Nie obiecuj bezbłędnej wymowy każdej możliwej wypowiedzi.
- Ikona pogody/wiadomości i mimika utrzymują się do końca faktycznego audio.
- Okresowo porównuj oryginał PiotrM1974/EMOAI z ostatnim punktem w audycie. Przenoś tylko poprawki pasujące do tabletu, bez nadpisywania nowszych decyzji.

## Walidacja i dalsze prace

Uruchamiaj `node --test --test-reporter=dot EMOAITAB/tests/*.test.mjs`. Java testy EntryPolicyTest, DoorCrossingClassifierTest i PolishSpeechTextTest mają metodę main: kompiluj wraz z odpowiednią klasą źródłową do lokalnego katalogu testowego i uruchamiaj przez java. Sprawdź także build Android. Diagnostyka debug na tablecie może wykonywać płatne żądania OpenAI: nie uruchamiaj jej niepotrzebnie i nie wypisuj sekretów.

Potwierdzono 35 testów JS, 16 przypadków normalizacji mowy, build offline i aktualizację Wi-Fi na fizycznym A9. Zainstalowany APK z 2026-12-05 miał SHA-256 `efa3f07cfe2d38365009ec646b79400418969a72c4919a9ae8656cb92722668d`, zgodny z przesłanym plikiem. Nie jest to dowód pełnej gotowości produktu. Nie wykonano kompletnej macierzy błędnych podpisów i awarii sieci.

Priorytety z audytu: niezawodne wykrywanie wyjścia osoby odwróconej plecami; kalibracja drzwi i orientacja obrazu; trafność rozpoznawania i odrzucanie nieznajomych; próby kamery z przedmiotami; kontekst kolejnych tur rozmowy; brakujące narzędzia oryginału; testy długotrwałe i docelowe wydawanie. Natywna bramka ciszy co 500 ms jest już dodana, ale test fizyczny granicy ciszy pozostaje otwarty. Czytaj uzupełnienia audytu, nie tylko wcześniejszą listę braków.

Przy synchronizacji zachowaj cudze niezapisane zmiany. Sprawdź różnice, nie wykonuj automatycznie git add wszystkiego. Jeśli używasz API GitHub, pobierz aktualny SHA i zapisuj pliki sekwencyjnie. Aktualizuj tę instrukcję przy istotnych zmianach środowiska lub protokołu.
