# EMOAITAB

Samodzielna wersja ISKRY przygotowywana do instalacji na Samsung Galaxy Tab A9.

## Założenia

- zachowuje mimikę, efekty, salon, ustawienia, pogodę i wiadomości z aplikacji EMOAI;
- rozpoznaje rozmówcę lokalnie podczas rozmowy, personalizuje odpowiedzi imieniem i pyta o odczyt jego wiadomości; nie obserwuje wejść ani nie wita przy drzwiach;
- w godzinach ciszy AI wybiera wyłącznie mimikę, bez głosu, napisu, powiadomienia i efektów;
- rozmowa głosowa aktywuje się lokalnie wyłącznie po słowie „ISKRA”;
- analizuje obraz tylko po jawnym poleceniu lub potwierdzeniu użytkownika;
- klucz OpenAI jest przechowywany na tablecie w szyfrowanym magazynie Android Keystore; aplikacja łączy się bezpośrednio z OpenAI;
- aktualizacje APK można przesyłać z przeglądarki innego komputera w tym samym Wi-Fi, przez opcję w ukrytym menu.

## Stan

Wersja debug 0.6.0 (8) działa na fizycznym Galaxy Tab A9. Przesłanie aktualizacji przez Wi-Fi i zgodność SHA-256 zainstalowanego APK potwierdzono 2026-12-05. Cały projekt nadal nie spełnia wszystkich założeń — patrz [audyt](docs/AUDYT-2026-12-05.md).

- [Aktualizowanie przez Wi-Fi](docs/AKTUALIZACJE-WIFI.md)
- [Przejęcie projektu przez Codex na innym komputerze](docs/CODEX-PRZEJECIE.md)
- Historyczne plany: [PLAN.md](PLAN.md), [PLAN-WDROZENIA.md](PLAN-WDROZENIA.md). Nowsze decyzje w instrukcji przejęcia zastępują nieaktualne założenia tych planów.

- [Narzędzia tabletu, kalendarz, notatki, zdjęcia i wiadomości — 0.3.0](docs/FUNKCJE-0.3.0.md)

- [Rozpoznawanie tylko podczas rozmowy i test przedniej kamery — 0.4.0](docs/ROZMOWCA-0.4.0.md)

- [Dokładniejszy odsłuch i usuwanie notatek/kalendarza — 0.5.0](docs/ODSLUCH-I-USUWANIE-0.5.0.md)

Po zgodzie użytkownika dźwięk aktywnego polecenia jest transkrybowany przez OpenAI; czuwanie i nauka głosu pozostają lokalne.

- [Mapy, pierwszeństwo głosu i ograniczenie kosztów — 0.6.0; także otwarte problemy](docs/MAPY-I-KOSZTY-0.6.0.md)
