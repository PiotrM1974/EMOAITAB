# Postęp wdrożenia EMOAITAB

## T00 — baza i repozytorium

**Status: zakończone.** Stan źródeł i SHA-256 zapisano w `BAZA-ISKRY.md`. Rewizja bazowa nadrzędnego repozytorium to `277b5a3`. Najnowszy test bazowy uruchomiony 2026-12-05 poleceniem `node --test` zakończył się wynikiem 26/26 zaliczonych.

**GitHub.** Repozytorium `PiotrM1974/EMOAITAB` ma na `main` krótki README. Pełne pliki planu i bazy zostały przygotowane do pierwszej synchronizacji. Oryginalny projekt to `PiotrM1974/EMOAI`; bieżące źródło sprawdzone w commicie `8a765fb4540aab8161a9f57bc55207150df60dce`.

## T01 — niezależny APK i tryb Demo

**Status: rozpoczęcie.** Nie utworzono jeszcze aplikacji Android ani nie skopiowano interfejsu. Oryginalne EMOAI zostało zweryfikowane na GitHubie; jego bieżący katalog źródeł zawiera też moduły ustawień, trwałego zapisu i testy odzyskiwania. Lokalny projekt nadrzędny ma dodatkowe niezapisane zmiany. Przed kopiowaniem trzeba porównać je z rewizją EMOAI i użyć źródła o nowszej zawartości. Krok kompilacji będzie zależał od dostępu do Gradle i pobierania zależności. W środowisku jest istniejące SDK Android 36, Build Tools 35.0.0, JDK 21, Gradle 8.13 i ADB pod sąsiednim projektem. Żadne narzędzia ani pakiety nie zostały zainstalowane.

## Kolejne zadania

T02–T10 nie rozpoczęto.
