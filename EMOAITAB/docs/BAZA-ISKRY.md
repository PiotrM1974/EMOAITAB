# Baza ISKRY dla EMOAITAB

## Punkt odniesienia

- Repozytorium: projekt nadrzędny `AI w pudełku`.
- Rewizja: `277b5a3`.
- Oryginalny projekt: `PiotrM1974/EMOAI`, `main` przy ostatniej kontroli: `1d4b8c4557b5e97dfb076933b224bc8e18863929` (2026-12-05, „Make AI the only voice of ISKRA”). Commit usuwa gotowe odpowiedzi trybu demonstracyjnego i wzmacnia charakter oraz zasady odpowiedzi AI. Te poprawki zostały przeniesione: tabletowy podgląd nie podaje gotowych odpowiedzi, a prompt EMOAITAB zachowuje nową osobowość z dodatkową ochroną tożsamości i obrazów. Przycisk mikrofonu i spontaniczna mowa z oryginalnego symulatora nie zostały przeniesione, bo dla tabletu wybrano aktywację wyłącznie lokalnym słowem „ISKRA” oraz usunięcie przycisku rozmowy.
- Referencyjny pakiet Android z osobnego projektu: Gradle 8.13, AGP 8.13.2, Kotlin 2.2.20, JDK 21, JVM 17, Android SDK 36, Build Tools 35.0.0, `minSdk 28` i `targetSdk 35`. To istniejące narzędzia z innego projektu, a nie zatwierdzona konfiguracja EMOAITAB.
- Pierwszy pomiar `node --test` w tym zadaniu wykazał 17 zaliczonych i 3 niezaliczone, gdy testy oczekiwały nieobecnego jeszcze `simulator/public/storage.mjs`. Bieżący pomiar nadrzędnego repozytorium z 2026-12-05 wyniósł 26/26. Moduły ustawień, trwałego zapisu i testy odzyskiwania zostały następnie skopiowane do EMOAITAB.
- Stan roboczy repozytorium zawiera niezapisane zmiany innych plików. Zachować je w całości. Praca EMOAITAB pozostaje w katalogu `EMOAITAB`.

## Skróty SHA-256 źródeł

| Źródło | SHA-256 |
| --- | --- |
| `contracts/iskra.json` | `09b4569db554ceb2d6be29fbeeed3d972efc69a2bd5d268b7217581ad5c2206a` |
| `simulator/public/index.html` | `29b56906628d1a0e3ba9257558b6bf8c5a46efa624bcacc02c26393e1485867e` |
| `simulator/public/app.mjs` | `f3ba855ba2a048fbb3c4a28c73cbfc82cabbf5c0c9406563cca4fd9709b10311` |
| `simulator/public/emo.css` | `e1a2d935d0a261df57ad268af9b557685a8c4a75e2d5425e26f1cbb8a38ef80f` |
| `simulator/public/styles.css` | `94672552b3c7c10984d01cf59e5083b2690df1f65adcb2d02584753339bbf060` |
| `simulator/public/effects.mjs` | `7eeb4b59c2c0b683da2d46b1e7baf98689d6c3d4b4a6286d5f316b598b7d5c6` |
| `simulator/public/preferences.mjs` | `a23c36bb268d675a125f0abf7a0934714a21a9bd76a0ea284fc3a55b51963729` |
| `simulator/public/storage.mjs` | `6d87d82a1cd63bfd96750ea595ded3346c68ea46c23c58dce057ab68b8dc1fb5` |
| `simulator/home.mjs` | `54cf27717409c9ab584ffba211df9909a72b1807e2d21363297335a39a6ee004` |
| `simulator/behavior.mjs` | `828746543337ce6d5c3fc129ca8f3815e78d9d99f151fa8f7a1acbaba9916f20` |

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

- Kod i stan repozytorium sprawdzono 2026-12-05. `styles.css`, `effects.mjs`, `preferences.mjs`, `storage.mjs`, `home.mjs`, `behavior.mjs` i `iskra.json` są zgodne hashami źródło→kopia. `index.html` i `app.mjs` zostały dostosowane do tabletu i mają odrębne skróty.
- Po bazowym porównaniu sprawdzono commit `1d4b8c4`; poprawki tekstu demonstracyjnego, nazwy „Podgląd” i zasad osobowości AI wdrożono. Aktualizacje przycisku mikrofonu, skrótu spacji i spontanicznej wypowiedzi świadomie odrzucono, ponieważ naruszałyby regułę aktywacji ISKRA.
- Ostatni pomiar testów bazowych wyniósł 26/26. Katalog nadrzędny zawiera niezapisane zmiany. Bieżące źródła należy kopiować według ich SHA-256, bez przenoszenia pozostałych zmian projektu nadrzędnego.
- Przed kompilacją Androida może być potrzebna zgoda użytkownika na pobranie Gradle albo zależności, jeśli istniejąca instalacja lokalna nie zawiera wymaganych plików.

