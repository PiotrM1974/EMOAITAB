# EMOAITAB — szczegółowy plan wdrożenia na Galaxy Tab A9

**Cel.** Dostarczyć podpisany APK, prywatną usługę OpenAI i raport z prób na tablecie zamontowanym w przedpokoju. Aplikacja zachowuje funkcje ISKRY, reaguje na przejścia konkretnych domowników przez drzwi i rozumie pytania o pokazywany przedmiot. Rozmowa głosowa zaczyna się wyłącznie od słowa „ISKRA”.

**Wymagania produktu.** Przeczytaj [PLAN.md](PLAN.md) przed rozpoczęciem. Szczególnie ważne są ostatnie ustalenia o powitaniu tylko przy wejściu, samej mimice w godzinach ciszy oraz braku przycisku i skrótu klawiaturowego do rozpoczęcia rozmowy głosowej.

**Architektura.** Kotlin obsługuje mikrofon, głośnik, kamerę, lokalne modele i dane. Lokalny WebView wyświetla przeniesione elementy ISKRY. Aplikacja łączy się przez HTTPS i WSS z prywatną usługą Node.js. Usługa zestawia serwerową sesję OpenAI Realtime przez WebSocket i wywołuje Responses do wiadomości, pogody oraz rezerwowej analizy obrazu. Ten wybór pozwala filtrować próbki w Kotlinie przed wysłaniem ich w jednej sesji rozmowy. Do WSS przewidziano OkHttp na Androidzie i pakiet `ws` na serwerze. Wersje przypnij po sprawdzeniu dostępności i zgodności z lokalnym zestawem.

## Jak wykonać plan

1. Realizuj zadania T00–T10 po kolei. Przy każdym zadaniu zacznij od wymienionych prób. Zapisz oczekiwany błąd przy brakującej funkcji, wprowadź zmianę i powtórz próbę. Aktualizuj `docs/POSTEP.md` poleceniem testowym, rzeczywistym wynikiem i pozostałymi punktami.
2. Wszystkie zmiany wykonuj pod `EMOAITAB/`. Traktuj katalogi `simulator/`, `contracts/` i `tests/` projektu nadrzędnego jako materiał źródłowy. Zachowaj istniejące zmiany robocze. Jeżeli brakuje narzędzia, zależności lub modelu, ustal dokładnie czego brakuje i poproś o zgodę przed instalacją lub pobraniem. Kontynuuj zadania, które korzystają z lokalnych narzędzi lub atrap.
3. Rozróżniaj trzy rodzaje weryfikacji. Testy automatyczne nie używają klucza ani nie wywołują OpenAI. Próby na A9 mogą używać atrapy usługi. Próby z rzeczywistym OpenAI wykonuj po autoryzacji i z kluczem projektu testowego. Uruchomienie na emulatorze nie potwierdza pracy kamery, akustyki ani wydajności w przedpokoju.
4. W raportach używaj statusów **ZALICZONE**, **NIEZALICZONE**, **NIEWYKONANE**. Przy ostatnich dwóch podaj brakujący warunek. Wyjątki od wymagania użytkownika zapisuj jako pytanie lub blokadę, bez ukrywania ich w kodzie.

## Ścieżki i umowy między modułami

Wszystkie ścieżki w tej tabeli są względne do `EMOAITAB/`. Pliki pojawią się w podanych etapach.

| Ścieżka | Zawartość | Zadanie |
| --- | --- | --- |
| `docs/POSTEP.md`, `docs/BAZA-ISKRY.md` | Wyniki, wersje, skróty plików źródłowych i macierz zgodności | T00 |
| `android/app/src/main/java/pl/emoaitab/app/` | Kod Androida w pakiecie `pl.emoaitab.app` | T01–T09 |
| `android/app/src/main/assets/iskra/` | Twarz, animacje, lokalne Demo, kontrakt, logika salonu i zachowań | T01 |
| `service/src/server.mjs`, `pairing.mjs`, `key-store.mjs` | HTTPS, parowanie i przechowywanie klucza | T02 |
| `service/src/realtime.mjs`, `openai.mjs` | Tłumaczenie własnych komunikatów na OpenAI, narzędzia i filtrowanie zdarzeń | T03–T09 |
| `service/test/` | Testy Node i atrapa OpenAI z zapisami typów zdarzeń | T02–T09 |
| `android/app/src/test/`, `android/app/src/androidTest/` | Testy Kotlin i testy uruchamiane na urządzeniu | T01–T09 |
| `docs/MODELE.md`, `docs/ODBIOR-A9.md`, `docs/INSTALACJA.md` | Licencje i wersje modeli, próby fizyczne oraz instrukcja | T04–T10 |

### Reguły komunikacji

- WebView ładuje własne pliki z `https://appassets.androidplatform.net/assets/iskra/` przez `WebViewAssetLoader`. Mostek dopuszcza wyłącznie to pochodzenie i główną ramkę. Przyjmuje nazwane operacje `sendText`, `setWakeEnabled`, `openSettings`, `confirmObjectView` i obsługę lokalnego interfejsu. Kod Kotlin przekazuje UI wyłącznie jawne aktualizacje stanu, napisy i identyfikatory dopuszczonych efektów. Klucz, próbki audio i zdjęcia są poza mostkiem. Żadne z tych poleceń nie zaczyna tury głosowej.
- HTTPS aplikacji ma cztery obszary. `POST /v1/pair` zużywa jednorazowy kod. `GET /v1/status` zwraca stan sparowania, usługi i klucza. `PUT /v1/openai-key` weryfikuje zapis lub zmianę, `DELETE /v1/openai-key` usuwa konfigurację, a `DELETE /v1/devices/current` cofa parowanie. Klucz znajduje się wyłącznie w treści żądania wymiany wysyłanego z natywnego formularza po TLS. Pozostałe autoryzowane operacje używają tokenu urządzenia. Komunikaty błędów nie zawierają odpowiedzi dostawcy ani danych sekretów.
- `WSS /v1/session` przyjmuje wyłącznie wersjonowane komunikaty aplikacji z polami `v: 1`, `type`, `id` oraz odpowiednim `turnId` lub `entryId`. Tablet wysyła `turn.text`, `turn.audio.start`, `turn.audio.chunk`, `turn.audio.end`, `turn.cancel`, `object.image`, `tool.result` i `door.enter`. Kod po stronie serwera dopisuje tylko zdarzenia OpenAI potrzebne do danej operacji. Po rekonekcie nowa generacja sesji odrzuca odpowiedzi starej.
- Usługa zwraca `turn.caption`, `turn.audio`, `turn.completed`, `tool.request`, `door.greeting` i `error`. Sprawdza parowanie, typ, rozmiar, aktualność i kolejność wiadomości. W komunikatach z audio używaj PCM16 mono 24 kHz, z limitem 24 KiB zdekodowanego dźwięku na fragment tury. W `object.image` dopuszczaj pojedynczy JPEG maks. 256 KiB na turę. Dla `door.enter` przekazuj tylko `entryId`, tryb i preferowane imię, jeżeli zgoda dopuszcza powitanie po imieniu.
- Używaj jednej aktywnej tury użytkownika na sesję. Powitanie ma własny identyfikator zdarzenia i może zaczekać krótko na zakończenie odpowiedzi. Model dostaje ustandaryzowane dane o zdarzeniu. Aplikacja wykonuje tylko akcje z jawnej listy. Zdarzenie z drzwi, pogodą czy obrazem nie daje dostępu do plików, adresów sieciowych ani prawdziwych urządzeń.

## T00 — ustalenie i zapisanie bazy

**Wejście.** Aktualny katalog projektu `AI w pudełku` i pliki wskazane w [PLAN.md](PLAN.md).

- [ ] Uruchom w katalogu nadrzędnym `git status --short --untracked-files=all`, `git rev-parse --short HEAD` i `node --test`. Zanotuj listę plików z niezapisanymi zmianami oraz SHA-256 kopiowanych plików, aby odtworzyć bazę niezależnie od stanu Git. Ostatni pomiar podczas przygotowania planu dał 20/20 razem z testami odtwarzania ustawień. Bazę przypnij do stanu z dnia rozpoczynania prac.
- [ ] Sprawdź `node --version`, `JAVA_HOME`, `ANDROID_SDK_ROOT`, dostępne Gradle, platformę SDK i ADB, wyświetlając tylko ścieżki i wersje. Na tym komputerze znaleziono lokalne narzędzia przy projekcie Gnomek, w jego katalogu `.tools`. Ręczne odczyty wykazały JDK 21, Gradle 8.13, platformę Android 36, Build Tools 35.0.0 i ADB. Użyj ich jako wskazówki. Kod ani instrukcja instalatora nie mogą zależeć od struktury projektu Gnomek.
- [ ] Sporządź `docs/BAZA-ISKRY.md` wraz z listą wierszy z tabeli funkcji PLAN.md i sposobem porównania każdego wiersza. Kopiuj tylko elementy wymagane przez T01 lub T03. Zapisz sposób odtworzenia źródła i licencję zasobów przenoszonych do APK.

**Warunek ukończenia.** Zapisane wyniki bazy i odtwarzalne źródło kopiowanych plików. Przy braku Android SDK zadania Node, kontrakty i przypadki testowe nadal można realizować.

## T01 — niezależny APK i tryb Demo

**Pliki.** `android/settings.gradle.kts`, `android/build.gradle.kts`, `android/app/build.gradle.kts`, `AndroidManifest.xml`, `MainActivity.kt`, `assets/iskra/`.

- [ ] Ustal bazę budowania zgodną z lokalnie zweryfikowanym zestawem. Proponowane ustawienia startowe to Gradle 8.13, AGP 8.13.2, Kotlin 2.2.20, JDK 21, źródła kodu w wersji JVM 17, `compileSdk 36`, `targetSdk 35`, `minSdk 28`, `applicationId pl.emoaitab.app`. Zainicjuj aplikację z jedną aktywnością i własnym Gradle wrapperem. Zależności i wersje zapisz jawnie. Lokalizację SDK przechowuj w lokalnej konfiguracji.
- [ ] Skopiuj `simulator/public/` w zakresie twarzy, stylów, zasobów, ustawień i efektów, `simulator/home.mjs`, `simulator/behavior.mjs` oraz `contracts/iskra.json`. Umieść kopię modułów, kontraktu i pliku HTML w jednym katalogu `assets/iskra/`, używaj ścieżek względnych względem niego. Przygotuj lokalny odczyt kontraktu i adapter na wywołania usługi, usuwając zależność Demo od tras HTTP symulatora. Przenieś testy efektów, salonu, zachowań i odtwarzania ustawień na lokalną kopię. Usuń z kopii wszystkie wywołania rozmowy przyciskiem, klawiszem spacji i `getUserMedia` w WebView. Zachowaj ręczną obsługę salonu oraz pole tekstowe.
- [ ] Tylko własny ekran w WebView, odnośniki do źródeł poza nim i brak dostępu z WebView do plików urządzenia. Dodaj pusty stan „OpenAI nieskonfigurowane”. Nie pokazuj testowej odpowiedzi jako odpowiedzi OpenAI.
- [ ] Sprawdź wszystkie osiem ekspresji, efekty, sześć zdarzeń ruchu, mocne potrząśnięcie, zegar, minutnik, Demo rozmowy, wyciszenie, ustawienia, pogodę i wiadomości demonstracyjne oraz wirtualny salon. Opisz rzeczywistą funkcję pochodzącą z symulatora, także gdy jest demonstracyjna.

**Polecenia.** W folderze Android `.\gradlew.bat --offline :app:testDebugUnitTest :app:assembleDebug` po przygotowaniu wrappera i zależności. Na A9 uruchom APK w trybie samolotowym, w pionie i poziomie. Sprawdź, że zmiana orientacji zachowuje ustawienia, a interfejs nie przewija się w bok.

## T02 — klucz OpenAI i autoryzacja tabletu

**Pliki.** `service/src/server.mjs`, `pairing.mjs`, `key-store.mjs`, `service/test/security.test.mjs`, `OpenAiSettingsActivity.kt`, `GatewayClient.kt`.

- [ ] Dodaj jeden kod parowania wydawany przez właściciela usługi, jednorazowy, z krótką ważnością. Aplikacja dostaje losowy token przypisany do urządzenia. Trzymaj go po stronie Androida w chronionej pamięci. Usługa zachowuje skrót tokenu i możliwość unieważnienia, również dla otwartych połączeń.
- [ ] Dodaj maskowane pole klucza w natywnej aktywności, akcje „Zapisz i sprawdź”, „Zmień” i „Usuń”. Nie zapisuj pola w stanie odtwarzanym po obrocie. Prześlij klucz z natywnego klienta po zaufanym HTTPS i wyczyść pole. Usługa zapisuje go zaszyfrowanego z uwierzytelnieniem, a klucz szyfrujący otrzymuje spoza katalogu danych. Wymiana nie usuwa działającego klucza, gdy test nowego kończy się błędem.
- [ ] Rozróżnij nieprawidłowy klucz `invalid_key`, brak dostępu do modelu `model_access_denied`, limit chwilowy `rate_limited`, niedostępne rozliczenie `billing_limit`, awarię usługi `service_unavailable` i brak sieci `offline`. Przy usunięciu klucza zakończ otwarte sesje. Skonfiguruj limity rozmiaru żądań i prób parowania. Loguj identyfikator i status operacji, z pominięciem jej treści.
- [ ] W `service/test/security.test.mjs` użyj fałszywego sekretu i atrapy OpenAI. Sprawdź powtórzenie kodu, dostęp przed parowaniem, cofnięcie tokenu, zmianę na nieprawidłowy klucz i jego usunięcie. Wyszukaj znacznik testowego klucza w API, Plikach lokalnych, logach i rozpakowanym APK. Znacznik może wystąpić wyłącznie w kontrolowanej próbce testowej i na wyjściu żądania wysyłanego przez usługę do atrapy OpenAI.

**Polecenia.** W `service/` uruchom `node --test test/security.test.mjs` po przygotowaniu fixture oraz testy Androida z T01. Produkcyjny wariant połączenia ma używać zaufanych certyfikatów. Na stanowisku testowym bez usługi można wykonać próby klienta z atrapą interfejsu transportu.

## T03 — tekst, reakcje, pogoda i wiadomości przez OpenAI

**Pliki.** `service/src/realtime.mjs`, `service/src/openai.mjs`, `service/test/realtime.test.mjs`, `ConversationController.kt`, `AudioPlayback.kt`, `assets/iskra/conversation.mjs`.

- [ ] Najpierw uruchom sesję tekstową i odpowiedź audio z atrapą. Przenieś kontrakty z `simulator/openai.mjs` i obsługę zdarzeń z `simulator/public/conversation.mjs`. Nie przenoś połączenia WebRTC symulatora ani ścieżki SDP do APK. Serwerowy Realtime używa `gpt-realtime-2.1-mini` jako modelu początkowego, głosu `marin` i ręcznego kończenia tur. Opcjonalny identyfikator własnego głosu zachowaj w konfiguracji usługi.
- [ ] Obsłuż napisy, buforowane odtwarzanie audio i wyciszenie. Po anulowaniu lub rozłączeniu wyczyść kolejkę odtwarzania i unieważnij identyfikatory poprzedniej generacji. Zużycie tokenów pokaż tylko według metadanych API, jak w bieżącym symulatorze.
- [ ] Akcje modelu mają korzystać z określonych ekspresji i efektów. Ustawienie minutnika oraz polecenia salonu wykonuj w lokalnym kodzie dopiero po walidacji parametrów i źródła. Ręczne akcje salonu działają także w Demo. Przy pogodzie bez lokalizacji model prosi o miasto. Wiadomości z PL lub świata i pogoda mają źródła oraz czasy sprawdzenia. Wiadomości odróżniają fakt od opinii. Zachowaj ustawienia zachowań i automatyczne odświeżanie z PLAN.md.
- [ ] Sprawdź tekst przy odmowie mikrofonu, błędy źródeł, opóźnione zdarzenie ze starej sesji, podwójne `call_id`, zły argument akcji, limity zaczepiania i dwa okna wiadomości w strefie Europe/Warsaw. Atrapa ma sprawdzić, czy narzędzie zwraca wynik przed wywołaniem dalszej odpowiedzi.

**Warunek ukończenia.** `node --test` w `service/` i testy Androida przechodzą. Przy integracji z kontem zmierz osobno odpowiedź tekstową i głosową oraz sprawdź aktualne źródła.

## T04 — lokalna aktywacja „ISKRA”

**Pliki.** `WakeWordController.kt`, `MicrophoneSource.kt`, `VoiceTurnGate.kt`, `VoiceTurnGateTest.kt`, `docs/MODELE.md`.

- [ ] Oddziel lokalne stany `czuwanie → oczekiwanie_na_mowę → przyjmowanie_pytania → odpowiedź → czuwanie`. Jedynie rozpoznanie hasła na początku wypowiedzi albo wypowiedzianego samodzielnie otwiera okno pytania. Wstępne parametry do prób to 4 sekundy na rozpoczęcie pytania, 0,9 sekundy ciszy kończącej pytanie i 15 sekund maksymalnej wypowiedzi. Zapisz ewentualne zmiany z pomiaru w przedpokoju.
- [ ] Pierwszy kandydat to lokalny Vosk z polskim `vosk-model-small-pl-0.22`, już znalezionym w archiwum osobnego projektu. Sprawdź jakość wyrównania czasu końca hasła i dobór gramatyki z odrzucaniem słów spoza niej. Jeśli detektor nie potrafi odróżnić hasła od mowy poprzedzającej, oznacz ten wariant jako niezaliczony i wstrzymaj integrację rzeczywistego mikrofonu do doboru lepszego modelu. Testy maszyny stanów i integrację z atrapą prowadź dalej.
- [ ] Czytaj mikrofon w Kotlinie tylko podczas lokalnego czuwania lub aktywnej wypowiedzi. Bufor trzymaj w RAM. Po wykryciu hasła zachowaj tylko próbki po jego końcu, również dla „ISKRA, jaka jest pogoda?” bez przerwy. Resampluj zaakceptowane próbki do PCM16 mono 24 kHz. Serwer wysyła `input_audio_buffer.append`, następnie `input_audio_buffer.commit` i `response.create` dopiero po zatwierdzeniu niepustej wypowiedzi. Przy anulowaniu czyści bufor bez generowania odpowiedzi.
- [ ] Zablokuj aktywację podczas odtwarzania własnego głosu. Samo hasło bez pytania wygasa bez wywołania OpenAI. Po zakończeniu pytania każda kolejna wypowiedź wymaga ponownego hasła. Tło, blokada lub wyłączenie nasłuchu zwalniają mikrofon i zamykają ewentualną turę.
- [ ] Test jednostkowy z oznaczonymi ramkami ma odróżnić tło, hasło, pytanie i mowę po pytaniu. Atrapa transportu musi otrzymać wyłącznie czysty odcinek pytania i jedno zakończenie. W 20 próbach lokalnych sprawdź poprawne wywołania z różnych odległości. W minimum 30 minut nagranej zgody lub symulowanej rozmowy z domownikami, urządzeniem i telewizorem oczekuj zera wysłanych pytań bez jawnego wywołania. Zanotuj faktyczny wynik, odległość i warunki.

## T05 — kamera i lokalne rozpoznawanie twarzy

**Pliki.** `CameraController.kt`, `FaceRecognizer.kt`, `ProfilesStore.kt`, `DomownicyActivity.kt`, `FaceRecognizerTest.kt`.

- [ ] Uruchom jedną przednią kamerę przez CameraX. Współdziel `Preview` i `ImageAnalysis`, użyj `STRATEGY_KEEP_ONLY_LATEST` i zawsze zamykaj `ImageProxy`. Od początku sprawdzaj transformacje współrzędnych po obrocie i lustrzane odbicie podglądu. Kamera wyłącza się w tle lub po wyłączeniu odpowiednich funkcji.
- [ ] Dla pierwszej próby użyj lokalnego detektora ML Kit w wariancie dołączonym do aplikacji oraz sprawdź model OpenCV Zoo SFace do tworzenia wzorców twarzy. Punktem odniesienia dla dopasowania, wejścia i wyrównania twarzy jest implementacja OpenCV. Zapisz konkretne licencje, wersje plików, SHA-256 i zakres przetestowanego użycia w `docs/MODELE.md`. Kalibruj próg i odstęp od drugiego wyniku na A9. Wersja modelu jest częścią zapisu profilu. Próg początkowy jest ustawieniem testowym, a odbiór zależy od trafności.
- [ ] Umożliw rejestrację za zgodą, edycję i usunięcie profilu. Przechowuj lokalnie wyłącznie zaszyfrowane wzorce i wymagane metadane. Początkowa propozycja to 5 pomiarów z dobrego ujęcia i różnych kątów. Dopasowanie wymaga minimum trzech zgodnych kolejnych obserwacji w obrębie jednego śladu i wyraźnej przewagi nad drugim kandydatem. Do testów automatów używaj syntetycznych wzorców. Realne próby wymagają zgody właścicieli profili.
- [ ] Sprawdź rejestrację, odmowę zgody systemowej, obrót tabletu, usuwanie profilu, brakujące punkty twarzy, dwóch kandydatów i wyraźnie słabe ujęcie. W trybie samolotowym rozpoznawanie z zapisanych profili pozostaje lokalne. Rejestracja i rozpoznawanie wysyłają zero klatek.

## T06 — kierunek przejścia i stan każdego domownika

**Pliki.** `DoorCalibrationActivity.kt`, `DoorCrossingTracker.kt`, `PresenceStore.kt`, `DoorCrossingTrackerTest.kt`, `PresenceStoreTest.kt`.

- [ ] Kalibracja zapisuje dwie strefy i przerwę między nimi w znormalizowanym obrazie. W próbie pokaż kierunek wejścia i wyjścia. Ruch tego samego, ciągłego śladu między strefami rozstrzyga kierunek. Migotanie blisko linii, samo otwarcie drzwi i nawrót w jednej strefie nie stanowią przejścia. Pewne rozpoznanie może nastąpić przed progiem albo tuż po nim w obrębie tego samego śladu.
- [ ] Dla każdego profilu zapisz `UNKNOWN`, `INSIDE` albo `OUTSIDE`. Przejście w stronę wnętrza z `UNKNOWN` lub `OUTSIDE` zapisuje `INSIDE` i tworzy jeden rekord powitania z nowym `entryId`. Ponowne pojawienie się przy stanie `INSIDE` nie tworzy zdarzenia. Potwierdzone wyjście ustawia `OUTSIDE`. Brak obrazu, restart, noc, upływ czasu i utrata sieci nie zmieniają stanu.
- [ ] Użyj lokalnej transakcji SQLite do jednoczesnego zapisu stanu i zdarzenia. Zapisany stan ma wrócić po restarcie. Rekord powitania ma termin ważności i stan oczekujący, obsłużony lub wygasły. Wygaszenie nie cofa wejścia. Usunięcie profilu usuwa stan i oczekujące powitania. Przy zgubieniu śladu albo pomyleniu osób odrzuć zdarzenie bez przypisywania drugiego śladu do tej osoby.

| Przebieg testowy | Oczekiwany wynik |
| --- | --- |
| A wchodzi pierwszy raz, krąży, znika z kadru i wraca do przedpokoju | Jedno zdarzenie dla A |
| A po wejściu wychodzi i wraca po kilku sekundach | Dwa wejścia, po jednym zdarzeniu na każde |
| A jest w domu, B wchodzi, wychodzi i wraca | Stan A bez zmian, dwa zdarzenia dla B |
| Drzwi otwierają się, ktoś zatrzymuje się lub cofa przed linią | Zero nowych zdarzeń |
| Przejście wygląda na wyjście, ale bez pewnej osoby | Stan profili bez zmian |
| Powtórzenie identycznego przejścia oraz zamknięcie i otwarcie aplikacji | Istniejący rekord bez drugiego powitania |

**Warunek ukończenia.** Wymienione scenariusze przechodzą na sztucznych sekwencjach stref. Fizyczne przejście oboma kierunkami musi być widoczne na stanowisku montażu. Jeżeli wyjścia nie można rozpoznać, udokumentuj ten przypadek jako blokadę odbioru.

## T07 — powitania OpenAI i godziny ciszy

**Pliki.** `GreetingController.kt`, `GreetingPolicy.kt`, `GreetingPolicyTest.kt`, `service/src/greeting.mjs`, `service/test/greeting.test.mjs`.

- [ ] Zamień zdarzenie wejścia na oddzielne polecenie OpenAI z `entryId`. Poza ciszą uruchom odrębną odpowiedź Realtime z `conversation: "none"`, buforuj krótkie audio i jego napis do końca odpowiedzi i sprawdź obecność preferowanej formy imienia przed prezentacją. Dla czasu ciszy użyj wyłącznie tekstowego wywołania narzędzia wyboru ekspresji, bez żądania audio. Przy błędnym wyniku dopuszczalne jest jedno ponowienie w ramach tego samego zdarzenia. Pierwsze ustawienie ważności to 15 sekund od wejścia, do sprawdzenia w przedpokoju.
- [ ] Użyj dotychczasowej strefy i przedziału ciszy. Przedział obejmujący północ ma działać poprawnie. W ciszy żądaj tylko ekspresji z kontraktu i odrzucaj wszystkie inne typy wyjścia. Przed prezentacją ponownie sprawdź godzinę. Jeżeli w międzyczasie zaczęła się cisza, zmień trwające powitanie na ekspresję pod tym samym `entryId`, zatrzymując jego audio i usuwając jego napis. Wariant mimiczny może zastąpić wariant słowny tylko raz. Ręczne wyciszenie poza ciszą dopuszcza sam napis.
- [ ] Traktuj `entryId` jako pojedyncze powitanie. Przy pierwszej prezentacji zajmij to ID trwale, żeby rekonekt lub restart nie odtworzył go ponownie. Nie obiecuj w raporcie dostarczenia dźwięku przy przerwaniu zasilania w chwili odtwarzania. Wejście obsłużone mimiką zostaje obsłużone także po zakończeniu ciszy.
- [ ] Sprawdź poza ciszą, wewnątrz ciszy, na granicy początku i końca, przy przejściu przez północ, po ręcznym wyciszeniu, po upływie ważności i po zduplikowanej odpowiedzi. Test w ciszy ma policzyć jedną ekspresję, zero odtworzeń dźwięku, zero napisów, zero powiadomień i brak zaległego powitania rano.

## T08 — „ISKRA, co to jest, co trzymam?”

**Pliki.** `ObjectVisionController.kt`, `ObjectVisionControllerTest.kt`, `vision.mjs`, `service/test/vision.test.mjs`.

- [ ] Udostępnij modelowi `request_object_view` tylko dla bieżącej tury użytkownika. Jedynymi prawidłowymi źródłami autoryzacji klatki są wyraźne polecenie w bieżącym tekście lub transkrypcji albo potwierdzenie podglądu przez użytkownika. Przy braku pewności wyświetl prośbę o potwierdzenie. Przycisk potwierdza obraz i nie rozpoczyna rozmowy głosowej.
- [ ] Użyj jednej świeżej klatki z istniejącej kamery. Kadruj obszar przedmiotu, maskuj wykryte twarze i w warunkach niepewności poproś o inne ujęcie. Po wysłaniu jednej klatki oznacz `turnId` jako wykorzystany. Usuń klatkę z pamięci po akceptacji, anulowaniu lub rozłączeniu.
- [ ] Najpierw sprawdź obraz jako `input_image` w aktywnej sesji Realtime. Jeżeli oficjalny model odrzuca obraz albo próbny przebieg jest niestabilny, wybierz zaplanowaną ścieżkę przez OpenAI Responses i dołącz zwrócony opis do tej samej rozmowy. W jednej próbie użytkownika używaj jednej ścieżki analizy. Jeśli wynik nie jest wiarygodny, model prosi o przybliżenie, zmianę strony lub potwierdzenie następnego ujęcia.
- [ ] Sprawdź pytanie bez odniesienia do kamery („co to jest zorza polarna”), zdjęcie lub etykietę z dwoma możliwymi odpowiedziami, nieostre ujęcie, odmowę zgody, anulowanie, zdarzenie z drzwi oraz duplikat narzędzia. Atrapa ma widzieć zero obrazów bez zgody i maksymalnie jeden po jej udzieleniu. Na A9 sprawdź rozmowę z kontekstem „ISKRA, a do czego to służy?” i potwierdź, że samo pytanie uzupełniające nie wysyła następnej klatki.

## T09 — integracja na prawdziwym A9

- [ ] Uruchom ponownie bazowe `node --test` w projekcie nadrzędnym, komplet `node --test` w `service/` i `.\gradlew.bat --offline :app:testDebugUnitTest :app:assembleDebug` w `android/`. Po zatwierdzeniu instalacji użyj testowego APK na konkretnym A9 i uruchom `.\gradlew.bat --offline :app:connectedDebugAndroidTest`, jeśli tablet jest dostępny przez ADB. Zapisz wersję systemu, APK, modelu i warunki każdej próby.
- [ ] Na zamontowanym urządzeniu przeprowadź macierz z T01, T04, T06, T07 i T08. Dla co najmniej dwóch profili wykonaj po 10 kontrolowanych wejść w typowym świetle i 20 prób z gośćmi lub trudnym kadrem. Kryterium z PLAN.md to minimum 9 poprawnych dopasowań na 10 dla każdego z dwóch profili i zero błędnych przypisań w 20 próbach. Każde potwierdzone wejście przy dostępnym OpenAI ma dokładnie jedną reakcję właściwego typu. Sprawdź również możliwość przypisania wyjścia, kiedy osoba idzie plecami do kamery.
- [ ] Przetestuj świeżą instalację, aktualizację APK tym samym podpisem, restart, uprawnienia, brak internetu, utratę połączenia z usługą i cofnięcie parowania. W 30 minut pracy na zamontowanym A9 zmierz responsywność twarzy, obciążenie i baterię przy aktywnej detekcji. Zapisz czas od hasła do pierwszej części odpowiedzi, od wejścia do powitania i od zaakceptowania obrazu do opisu. Wskazuj zaobserwowane wartości oraz warunki pomiaru.

## T10 — APK i przekazanie

- [ ] Przygotuj podpisany APK testowy po uzgodnieniu sposobu podpisu. Klucz podpisu i hasła są dostarczane poza repozytorium. Weryfikuj podpis narzędziem `apksigner verify --verbose --print-certs` z lokalnego SDK. W PowerShell policz `Get-FileHash -Algorithm SHA256` dla gotowego APK. Zachowaj ten sam identyfikator pakietu i podpis przy próbie aktualizacji.
- [ ] Dostarcz APK, SHA-256, `docs/INSTALACJA.md` z pierwszym parowaniem, kluczem, kalibracją drzwi i aktywacją „ISKRA” oraz `docs/ODBIOR-A9.md` z konkretnymi wynikami. Instrukcja ma wymieniać adres usługi właściciela lub sposób jego podania, sposób cofnięcia parowania i usunięcia danych. Dane klientów i klucze nie są częścią pakietu.
- [ ] W raporcie sprawdź wszystkie pozycje PLAN.md i podaj ścieżki do dowodów. Jeżeli nie ma fizycznego A9, rozpoznawalnego progu, zgody na potrzebny komponent albo zatwierdzonego dostępu do OpenAI, zapisz odpowiednie próby jako **NIEWYKONANE**. APK z zaliczonymi testami automatycznymi można przekazać jako wersję testową z podaniem pozostałych prób.

## Źródła implementacyjne

- Realtime korzysta z osobnych komunikatów audio i odpowiedzi. [OpenAI Realtime client events](https://developers.openai.com/api/reference/resources/realtime/client-events), [OpenAI Realtime server events](https://developers.openai.com/api/reference/resources/realtime/server-events), [obraz w rozmowie Realtime](https://developers.openai.com/api/docs/guides/realtime-conversations#image-inputs).
- Kamera i interfejs są osadzone w Androidzie. [CameraX ImageAnalysis](https://developer.android.com/media/camera/camerax/analyze), [lokalne zasoby WebView](https://developer.android.com/develop/ui/views/layout/webapps/load-local-content), [podpisywanie aplikacji](https://developer.android.com/studio/publish/app-signing).
- Kandydaci do lokalnych modeli wymagają pomiaru na A9. [Polski model Vosk](https://alphacephei.com/vosk/models), [detektor twarzy ML Kit na Androidzie](https://developers.google.com/ml-kit/vision/face-detection/android), [model SFace i licencja OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models/face_recognition_sface).
