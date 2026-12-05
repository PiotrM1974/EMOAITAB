# Baza ISKRY dla EMOAITAB

## Punkt odniesienia

- Repozytorium: projekt nadrzędny `AI w pudełku`.
- Rewizja: `277b5a3`.
- Referencyjny pakiet Android z osobnego projektu: Gradle 8.13, AGP 8.13.2, Kotlin 2.2.20, JDK 21, JVM 17, Android SDK 36, Build Tools 35.0.0, `minSdk 28` i `targetSdk 35`. To istniejące narzędzia z innego projektu, a nie zatwierdzona konfiguracja EMOAITAB.
- Pierwszy pomiar `node --test` w tym zadaniu wykazał 17 zaliczonych i 3 niezaliczone, gdy testy oczekiwały nieobecnego jeszcze `simulator/public/storage.mjs`. Po pojawieniu się modułu i testów odzyskiwania historii w bieżącym stanie roboczym pomiar 2026-12-05 wyniósł 26/26 zaliczonych. Ta zmiana istnieje poza katalogiem EMOAITAB i nie została skopiowana do nowego projektu.
- Stan roboczy repozytorium zawiera niezapisane zmiany innych plików. Zachować je w całości. Praca EMOAITAB pozostaje w katalogu `EMOAITAB`.

## Skróty SHA-256 źródeł

| Źródło | SHA-256 |
| --- | --- |
| `contracts/iskra.json` | `09b4569db554ceb2d6be29fbeeed3d972efc69a2bd5d268b7217581ad5c2206a` |
| `simulator/public/index.html` | `97fa3abb9b1d4200ba22b9e0ce300ef4a5f474f877e0b09362c5f8df7cb6e827` |
| `simulator/public/app.mjs` | `478fb750e29eaeb7d56eb58aa65282b82f72756c57604014de9845d3b9aa25f6` |
| `simulator/public/emo.css` | `e1a2d935d0a261df57ad268af9b557685a8c4a75e2d5425e26f1cbb8a38ef80f` |
| `simulator/public/styles.css` | `5a6a523b4f7e95d31c6ed42210e55cbe8bbe1f82ee5957af2731f3bd7eae0ad4` |
| `simulator/public/effects.mjs` | `7eeb4b59c2c0b683da2d46b1e7baf98689d6c3d4b4a6286d5f316b598b7d5c6` |
| `simulator/public/preferences.mjs` | `a23c36bb268d675a125f0abf7a0934714a21a9bd76a0ea284fc3a55b51963729` |
| `simulator/home.mjs` | `54cf27717409c9ab584ffba211df9909a72b1807e2d21363297335a39a6ee004` |
| `simulator/behavior.mjs` | `ad2891ecf617a67f4516adc435c11371065c1af66ba3ccdffa769cf2208b3cdc` |

## Macierz bazowej zgodności

| Funkcja | Źródło | Próba po przeniesieniu |
| --- | --- | --- |
| Osiem ekspresji i stany twarzy | `simulator/public/index.html`, `simulator/public/emo.css`, `simulator/public/app.mjs` | Uruchomić każdą ekspresję i animowane stany pracy. |
| Siedemnaście efektów, w tym pogoda | `simulator/public/index.html`, `simulator/public/effects.mjs`, `simulator/public/emo.css` | Uruchomić każdy efekt i sprawdzić widoczność twarzy. |
| Sześć gestów ruchu, dotyk i mocne potrząśnięcie | `simulator/public/app.mjs`, `simulator/public/emo.css` | Sprawdzić reakcję gestu, sekwencję oczu i zakończenie efektu. |
| Ustawienia i odporność na uszkodzony zapis | `simulator/public/preferences.mjs`, `simulator/public/app.mjs` | Przywrócić poprawne, wadliwe i niepełne ustawienia. |
| Wirtualny salon i walidacja akcji | `simulator/home.mjs`, `simulator/public/app.mjs` | Scena filmowa, urządzenie offline, błędna akcja i powtórzone ID. |
| Cisza nocna, spontaniczne wypowiedzi i wiadomości | `simulator/behavior.mjs`, `tests/behavior.test.mjs` | Granice ciszy, ograniczenia dzienne i dwa okna wiadomości. |
| Pogoda, wiadomości i połączenie Realtime | `simulator/openai.mjs`, `simulator/public/conversation.mjs` | Późniejszy etap z atrapą API. |

## Uwagi operacyjne

- Kod i stan repozytorium sprawdzono 2026-12-05. Skróty źródeł należy przeliczyć przed ich kopiowaniem.
- Ostatni pomiar testów bazowych wyniósł 26/26. Katalog nadrzędny zawiera niezapisane zmiany. Bieżące źródła należy kopiować według ich SHA-256, bez przenoszenia pozostałych zmian projektu nadrzędnego.
- Przed kompilacją Androida może być potrzebna zgoda użytkownika na pobranie Gradle albo zależności, jeśli istniejąca instalacja lokalna nie zawiera wymaganych plików.
