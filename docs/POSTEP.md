# Postęp wdrożenia EMOAITAB

## T00 — baza i repozytorium

**Status: zakończone.** Stan źródeł i SHA-256 zapisano w `BAZA-ISKRY.md`. Rewizja bazowa nadrzędnego repozytorium to `277b5a3`. Najnowszy test bazowy uruchomiony 2026-12-05 poleceniem `node --test` zakończył się wynikiem 26/26 zaliczonych.

**GitHub.** Repozytorium `PiotrM1974/EMOAITAB` ma na `main` pełny `PLAN.md`, `PLAN-WDROZENIA.md`, `docs/BAZA-ISKRY.md` i `docs/POSTEP.md`; do zsynchronizowania pozostało README. Oryginalny projekt to `PiotrM1974/EMOAI`; bieżące źródło sprawdzone w commicie `8a765fb4540aab8161a9f57bc55207150df60dce`.

## T01 — niezależny APK i tryb Demo

**Status: w realizacji.** Skopiowano kontrakt ISKRY, stronę, style, animacje, efekty, ustawienia, trwały zapis, salon i reguły zachowania. Przeniesiono też najnowsze poprawki arkusza stylów dla panelu ustawień oraz wydłużenia efektu śmiechu. Dodałem szkielet aplikacji Android z lokalnymi zasobami WebView, odrębnym identyfikatorem pakietu i ikoną. Strona tabletowa nie ma przycisku ani skrótu głosowego, nie pobiera obrazu i nie dzwoni do tras symulatora. Dodałem jawne działanie „Pokaż przedmiot”.

**Weryfikacja: ZALICZONE** — `node --test EMOAITAB/tests/*.test.mjs`: 30/30. `node --check` dla skopiowanych modułów JS i parsowanie manifestu oraz ikony XML: bez błędów. Testy obejmują 21 przeniesionych przypadków ISKRY i 9 reguł bezpieczeństwa/UI. **NIEWYKONANE** — Gradle nie skompilował APK; lokalne SDK 36, JDK 21 i Gradle 8.13 nie mają wtyczek Android Gradle Plugin 8.13.2 ani Kotlin Android 2.2.20. Oczekuję na zgodę na download zależności z Google Maven, Maven Central i Gradle Plugin Portal. Instalacja SDK, Gradle, pluginów ani modeli nie została wykonana.

**Zachowanie tabletowe.** Wyłączyłem spontaniczne głosowe zaczepki i automatyczne wypowiedzi o wiadomościach. Zostaną dostępne tylko za zgodą po haśle „ISKRA” albo jako powitanie po wejściu domownika.

**Logika wejścia.** Dodano czystą maszynę stanów `UNKNOWN/INSIDE/OUTSIDE` oraz regułę ciszy `FACE_ONLY/SPOKEN`. `EntryPresenceStore` zapisuje osobę, zdarzenie o unikatowym ID i status pojedynczego powitania w transakcjach SQLite; zdjęć ani klatek nie zapisuje. Test JDK `EntryPolicyTest` przeszedł 7 asercji. Baza nie jest jeszcze połączona z kamerą ani modułem powitań.

## T02 — klucz OpenAI i parowanie

**Status: częściowo wdrożone.** Dodano natywny ekran parowania i klucza. Aplikacja przyjmuje wyłącznie adres HTTPS, wyłącza przekierowania, nie pokazuje treści odpowiedzi usługi, maskuje pole klucza i czyści pole po próbie. Wysyła kod do `POST /v1/pair`, następnie klucz do `PUT /v1/openai-key`; klucza nie zapisuje lokalnie ani nie przekazuje do WebView. Token urządzenia i adres usługi zapisuje szyfrowane AES-GCM kluczem z Android Keystore.

**Weryfikacja: ZALICZONE** — 4 statyczne przypadki polityki ustawień. **NIEWYKONANE** — w EMOAITAB nie ma jeszcze usługi Node, nie wykonano prawdziwego parowania ani zapisu klucza. Do ukończenia potrzebna jest usługa z TLS, limitem jednorazowego kodu, szyfrowanym magazynem klucza i trasami zgodnymi z ekranem Androida.

## Kolejne zadania

T03–T10 nie rozpoczęto. T01 wymaga jeszcze zgody na pobranie zależności Androida i kompilacji kontrolnej. T02 wymaga implementacji oraz uruchomienia prywatnej usługi.
