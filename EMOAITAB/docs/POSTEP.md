# Postęp wdrożenia EMOAITAB

## T00 — baza i repozytorium

**Status: zakończone.** Stan źródeł i SHA-256 zapisano w `BAZA-ISKRY.md`. Rewizja bazowa nadrzędnego repozytorium to `277b5a3`. Najnowszy test bazowy uruchomiony 2026-12-05 poleceniem `node --test` zakończył się wynikiem 26/26 zaliczonych.

**GitHub.** Repozytorium `PiotrM1974/EMOAITAB` ma na `main` plan wdrożenia i poprzedni stan kodu; nowy serwis, README oraz aktualizacja tego dziennika czekają na synchronizację. Oryginalny projekt `PiotrM1974/EMOAI` sprawdzono ponownie w commicie `f1b15c3de1634d2157fbc5e95ab1c7040cee949d`. Zmiana dotyczy limitów automatycznych wiadomości, więc nie przeniosłem jej do trybu, który ma milczeć bez „ISKRA” lub wejścia domownika.

## T01 — niezależny APK i tryb Demo

**Status: w realizacji.** Skopiowano kontrakt ISKRY, stronę, style, animacje, efekty, ustawienia, trwały zapis, salon i reguły zachowania. Przeniesiono też najnowsze poprawki arkusza stylów dla panelu ustawień oraz wydłużenia efektu śmiechu. Dodałem szkielet aplikacji Android z lokalnymi zasobami WebView, odrębnym identyfikatorem pakietu i ikoną. Strona tabletowa nie ma przycisku ani skrótu głosowego, nie pobiera obrazu i nie dzwoni do tras symulatora. Dodałem jawne działanie „Pokaż przedmiot”.

**Weryfikacja: ZALICZONE** — `node --test EMOAITAB/tests/*.test.mjs`: 30/30. `node --check` dla skopiowanych modułów JS i parsowanie manifestu oraz ikony XML: bez błędów. Testy obejmują 21 przeniesionych przypadków ISKRY i 9 reguł bezpieczeństwa/UI. **NIEWYKONANE** — Gradle nie skompilował APK; lokalne SDK 36, JDK 21 i Gradle 8.13 nie mają wtyczek Android Gradle Plugin 8.13.2 ani Kotlin Android 2.2.20. Oczekuję na zgodę na download zależności z Google Maven, Maven Central i Gradle Plugin Portal. Instalacja SDK, Gradle, pluginów ani modeli nie została wykonana.

**Zachowanie tabletowe.** Wyłączyłem spontaniczne głosowe zaczepki i automatyczne wypowiedzi o wiadomościach. Zostaną dostępne tylko za zgodą po haśle „ISKRA” albo jako powitanie po wejściu domownika.

**Logika wejścia.** Dodano czystą maszynę stanów `UNKNOWN/INSIDE/OUTSIDE` oraz regułę ciszy `FACE_ONLY/SPOKEN`. `EntryPresenceStore` zapisuje osobę, zdarzenie o unikatowym ID i status pojedynczego powitania w transakcjach SQLite; zdjęć ani klatek nie zapisuje. Test JDK `EntryPolicyTest` przeszedł 7 asercji. Baza nie jest jeszcze połączona z kamerą ani modułem powitań.

## T02 — klucz OpenAI i parowanie

**Status: serwer bazowy zaimplementowany; parowanie nieuruchomione.** Dodano natywny ekran parowania i klucza. Aplikacja przyjmuje wyłącznie adres HTTPS, wyłącza przekierowania, maskuje pole klucza i czyści je po próbie. Klucz nie jest zapisywany lokalnie ani przekazywany do WebView. Token urządzenia i adres usługi zapisuje szyfrowane AES-GCM kluczem z Android Keystore.

Prywatna usługa Node używa wyłącznie wbudowanych modułów Node 20+: TLS 1.2+, jednorazowego kodu z limitem prób i czasu, losowego tokenu urządzenia, jego skrótu SHA-256 oraz magazynu klucza OpenAI szyfrowanego AES-256-GCM. Tekstowe pytania są przekazywane do OpenAI Responses API przez usługę; `store:false`, a klucz pozostaje wyłącznie po stronie usługi. Model zwraca weryfikowane pola JSON: tekst, mimikę i dozwolony efekt wizualny. Przyciski „Demo” nie zwracają już udawanych odpowiedzi AI. Dodano instrukcję hostowania oraz trasy zgodne z ekranem aplikacji.

Dodano też jednorazowe zdjęcie przedmiotu przez Android Camera2. Użytkownik klika „Pokaż przedmiot”, potwierdza dialog o wysłaniu zdjęcia do OpenAI, a system prosi o zgodę na kamerę. Wysyłana jest jedna klatka JPEG przez HTTPS; ciągły podgląd ani zdjęcia obecności nie są wysyłane. To nie jest jeszcze rozpoznawanie domowników ani kamera wejściowa.

**Weryfikacja:** 4 wcześniejsze asercje ustawień i testy szyfrowania/parowania (4 przypadki) przechodziły. Dwa testy HTTP nie mogły połączyć się z serwerem, bo środowisko blokuje `localhost` (`EACCES`); parowanie z prawdziwym urządzeniem ani hostem TLS nie wykonano. Ostatnie zmiany przechodzą `node --check` i parsowanie manifestu XML. Odpowiedzi OpenAI, zdjęcie i camera flow nie zostały uruchomione. APK nadal nie został skompilowany.

## Kolejne zadania

T01 wymaga jeszcze zgody na pobranie pluginów Android Gradle i kompilacji kontrolnej. T02 wymaga weryfikacji HTTP/TLS na hoście oraz próby camera flow. T03–T10 pozostają otwarte: Realtime/audio i lokalne słowo aktywujące ISKRA, lokalne rozpoznawanie osób, profile domowników, sterowanie wejściem, przekazywanie reakcji AI do mimiki, twarde egzekwowanie ciszy, instalacyjny APK oraz próba na A9. Do rozpoznawania nazwanych osób i mowy offline mogą być wymagane dodatkowe biblioteki i modele; przed ich pobraniem poproszę osobno o zgodę.
