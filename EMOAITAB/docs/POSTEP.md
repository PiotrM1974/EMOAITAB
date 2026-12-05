# Postęp wdrożenia EMOAITAB

## T00 — baza i repozytorium

**Status: zakończone.** Stan źródeł i SHA-256 zapisano w `BAZA-ISKRY.md`. Rewizja bazowa nadrzędnego repozytorium to `277b5a3`. Najnowszy test bazowy uruchomiony 2026-12-05 poleceniem `node --test` zakończył się wynikiem 26/26 zaliczonych.

**GitHub.** Repozytorium `PiotrM1974/EMOAITAB` zsynchronizowano do commita `9b423cd712b5b5ce0d7509df68f1af6b96388ffd`. Ponowny przegląd oryginalnego `PiotrM1974/EMOAI` wykazał commity `fb51a5ccf9a06c733cb8d73c8945d308cdbb0d2b` i `d4c1126902ade350f99913373d29b240f6dfd3b0`. Zastosowałem właściwą dla tabletu poprawkę: połączenie z kanałem rozmowy jest inicjowane dopiero przy wysłaniu pytania, a nie przy starcie, wyborze trybu OpenAI ani dodaniu klucza. Zachowałem lokalne ograniczenie rozmowy głosowej do słowa „ISKRA” oraz wyłączyłem spontaniczną mowę, przycisk mikrofonu i klawiaturowy skrót. Zmiany kosmetyczne usuwające końcowe puste wiersze pominięto. Ulepszeń wiadomości ze źródłami nie przeniesiono: aplikacja tabletowa nie ma jeszcze usługi pobierania i weryfikacji wiadomości, a mówienie bez wywołania „ISKRA” byłoby sprzeczne z wymaganiami.

## T01 — niezależny APK i tryb Demo

**Status: w realizacji.** Skopiowano kontrakt ISKRY, stronę, style, animacje, efekty, ustawienia, trwały zapis, salon i reguły zachowania. Przeniesiono też najnowsze poprawki arkusza stylów dla panelu ustawień oraz wydłużenia efektu śmiechu. Dodałem szkielet aplikacji Android z lokalnymi zasobami WebView, odrębnym identyfikatorem pakietu i ikoną. Strona tabletowa nie ma przycisku ani skrótu głosowego, nie pobiera obrazu i nie dzwoni do tras symulatora. Dodałem jawne działanie „Pokaż przedmiot”.

**Weryfikacja: BUILD DEBUG ZALICZONY** — po zgodzie na pobranie wtyczek Android Gradle 8.13.2 i Kotlin 2.2.20 skompilowano APK przez Gradle 8.13, JDK 21 i SDK 36. Package `pl.emoaitab.app`, `minSdk 28`, `targetSdk 35`; 2 568 652 bajty; SHA-256 `23201F987DA4551C90D0061530FEFDEA35167F241991024D636F9985D85311F5`. Podpis debugowy zweryfikowany `apksigner` (APK Signature Scheme v2). Build zawiera najnowsze przeniesione poprawki oryginalnego EMOAI. APK nadaje się do instalacji testowej; build wymaga `android.overridePathCheck=true`, bo katalog nadrzędny zawiera polski znak. Ostrzeżenie dotyczy eksperymentalnej opcji AGP. Nie instalowano na A9; build debug nie jest podpisem wydaniowym.

**Weryfikacja JS** — `node --check` dla ostatnio zmienionych modułów i parsowanie manifestu XML: bez błędów. Wcześniejszy stan miał 30/30 testów Node oraz 22 asercje Java dla reguł wejścia. Po zmianach z ostatniego commita oryginalnego EMOAI zestaw testów nie był ponownie uruchamiany.

**Zachowanie tabletowe.** Wyłączyłem spontaniczne głosowe zaczepki i automatyczne wypowiedzi o wiadomościach. Zostaną dostępne tylko za zgodą po haśle „ISKRA” albo jako powitanie po wejściu domownika.

**Logika wejścia.** Dodano czystą maszynę stanów `UNKNOWN/INSIDE/OUTSIDE` oraz regułę ciszy `FACE_ONLY/SPOKEN`. `EntryPresenceStore` zapisuje osobę, zdarzenie o unikatowym ID i status pojedynczego powitania w transakcjach SQLite; zdjęć ani klatek nie zapisuje. Test JDK `EntryPolicyTest` przeszedł 7 asercji. Baza nie jest jeszcze połączona z kamerą ani modułem powitań.

## T02 — klucz OpenAI i parowanie

**Status: serwer bazowy zaimplementowany; parowanie nieuruchomione.** Dodano natywny ekran parowania i klucza. Aplikacja przyjmuje wyłącznie adres HTTPS, wyłącza przekierowania, maskuje pole klucza i czyści je po próbie. Klucz nie jest zapisywany lokalnie ani przekazywany do WebView. Token urządzenia i adres usługi zapisuje szyfrowane AES-GCM kluczem z Android Keystore.

Prywatna usługa Node używa wyłącznie wbudowanych modułów Node 20+: TLS 1.2+, jednorazowego kodu z limitem prób i czasu, losowego tokenu urządzenia, jego skrótu SHA-256 oraz magazynu klucza OpenAI szyfrowanego AES-256-GCM. Tekstowe pytania są przekazywane do OpenAI Responses API przez usługę; `store:false`, a klucz pozostaje wyłącznie po stronie usługi. Model zwraca weryfikowane pola JSON: tekst, mimikę i dozwolony efekt wizualny. Przyciski „Demo” nie zwracają już udawanych odpowiedzi AI. Dodano instrukcję hostowania oraz trasy zgodne z ekranem aplikacji.

Dodano też jednorazowe zdjęcie przedmiotu przez Android Camera2. Użytkownik klika „Pokaż przedmiot”, potwierdza dialog o wysłaniu zdjęcia do OpenAI, a system prosi o zgodę na kamerę. Wysyłana jest jedna klatka JPEG przez HTTPS; ciągły podgląd ani zdjęcia obecności nie są wysyłane. To nie jest jeszcze rozpoznawanie domowników ani kamera wejściowa.

**Weryfikacja:** 4 wcześniejsze asercje ustawień i testy szyfrowania/parowania (4 przypadki) przechodziły. Dwa testy HTTP nie mogły połączyć się z serwerem, bo środowisko blokuje `localhost` (`EACCES`); parowanie z prawdziwym urządzeniem ani hostem TLS nie wykonano. Ostatnie zmiany przechodzą `node --check` i parsowanie manifestu XML. Odpowiedzi OpenAI, zdjęcie i camera flow nie zostały uruchomione. APK nadal nie został skompilowany.

## Kolejne zadania

T01 wymaga jeszcze zgody na pobranie pluginów Android Gradle i kompilacji kontrolnej. T02 wymaga weryfikacji HTTP/TLS na hoście oraz próby camera flow. T03–T10 pozostają otwarte: Realtime/audio i lokalne słowo aktywujące ISKRA, lokalne rozpoznawanie osób, profile domowników, sterowanie wejściem, przekazywanie reakcji AI do mimiki, twarde egzekwowanie ciszy, instalacyjny APK oraz próba na A9. Do rozpoznawania nazwanych osób i mowy offline mogą być wymagane dodatkowe biblioteki i modele; przed ich pobraniem poproszę osobno o zgodę.

