# Postęp wdrożenia EMOAITAB

## T00 — baza i repozytorium

**Status: zakończone.** Stan źródeł i SHA-256 zapisano w `BAZA-ISKRY.md`. Rewizja bazowa nadrzędnego repozytorium to `277b5a3`. Najnowszy test bazowy uruchomiony 2026-12-05 poleceniem `node --test` zakończył się wynikiem 26/26 zaliczonych.

**GitHub.** Repozytorium `PiotrM1974/EMOAITAB` ma na `main` pełny `PLAN.md`, `PLAN-WDROZENIA.md`, `docs/BAZA-ISKRY.md` i `docs/POSTEP.md`; do zsynchronizowania pozostało README. Oryginalny projekt to `PiotrM1974/EMOAI`; bieżące źródło sprawdzone w commicie `8a765fb4540aab8161a9f57bc55207150df60dce`.

## T01 — niezależny APK i tryb Demo

**Status: w realizacji.** Skopiowano kontrakt ISKRY, stronę, style, animacje, efekty, ustawienia, trwały zapis, salon i reguły zachowania. Przeniesiono też najnowsze poprawki arkusza stylów dla panelu ustawień oraz wydłużenia efektu śmiechu. Dodałem szkielet aplikacji Android z lokalnymi zasobami WebView, odrębnym identyfikatorem pakietu i ikoną. Strona tabletowa nie ma przycisku ani skrótu głosowego, nie pobiera obrazu i nie dzwoni do tras symulatora. Dodałem jawne działanie „Pokaż przedmiot”.

**Weryfikacja: ZALICZONE** — `node --test EMOAITAB/tests/*.test.mjs`: 26/26. `node --check` dla skopiowanych modułów JS: bez błędów. Testy obejmują 21 przeniesionych przypadków ISKRY i 5 reguł tabletu. **NIEWYKONANE** — Gradle nie skompilował APK; lokalne SDK 36, JDK 21 i Gradle 8.13 nie mają wtyczek Android Gradle Plugin 8.13.2 ani Kotlin Android 2.2.20. Do budowania potrzebny jest download zależności z Google Maven, Maven Central i Gradle Plugin Portal. Instalacja SDK, Gradle, pluginów ani modeli nie została wykonana.

**Zachowanie tabletowe.** Wyłączyłem spontaniczne głosowe zaczepki i automatyczne wypowiedzi o wiadomościach. Zostaną dostępne tylko za zgodą po haśle „ISKRA” albo jako powitanie po wejściu domownika.

**Logika wejścia.** Dodano czystą maszynę stanów `UNKNOWN/INSIDE/OUTSIDE` oraz regułę ciszy `FACE_ONLY/SPOKEN`. `EntryPresenceStore` zapisuje osobę, zdarzenie o unikatowym ID i status pojedynczego powitania w transakcjach SQLite; zdjęć ani klatek nie zapisuje. Test JDK `EntryPolicyTest` przeszedł 7 asercji. Baza nie jest jeszcze połączona z kamerą ani modułem powitań.

## Kolejne zadania

T02–T10 nie rozpoczęto. T01 wymaga jeszcze zgody na pobranie zależności Androida i kompilacji kontrolnej.
