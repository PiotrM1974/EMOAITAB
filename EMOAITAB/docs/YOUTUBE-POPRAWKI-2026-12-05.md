# YouTube na tablecie — poprawki i weryfikacja 2026-12-05

Wersja robocza APK: 0.7.0 (9). Aktualizacja zachowuje dane użytkownika.

## Naprawione przyczyny

- Sam przycisk „Odtwórz film” w starym mini-odtwarzaczu był uznawany za wynik wyszukiwania. Wyniki muszą mieć opis karty filmu; test odrzuca same przyciski odtwarzania.
- Nowe wyszukiwanie czeka na zgodną treść pola search_query i załadowanie listy, pauzuje stare odtwarzanie i zamyka mini-odtwarzacz.
- Uruchomienie i wznowienie wymagają pełnego ekranu. Nie zgłaszamy sukcesu, gdy pozostał mini-odtwarzacz.
- Po naturalnym końcu: pauza, wyjście z pełnego ekranu, zamknięcie mini-odtwarzacza, powrót do ISKRY. Nie jest to wymuszenie zatrzymania procesu Androida.
- Przycisk pomijania reklamy może mieć clickable=false. Akcja pomijania dopuszcza dotknięcie środka aktualnie widocznego, dokładnie rozpoznanego przycisku Pomiń/Pomiń reklamę. Nie klika linków reklamodawcy.

## Potwierdzone na Galaxy Tab A9

- Wyszukanie filmu o Warszawie: wybrano „WARSZAWA — spacer po Stolicy Polski”; pełny ekran także po wznowieniu.
- „Me at the zoo”, 19 sekund: naturalne zakończenie bez przewijania, powrót do ISKRY, po ponownym wejściu do YouTube brak starego odtwarzacza.
- Natywna procedura wywołania ISKRY pauzuje i wraca do twarzy. Test nie jest testem akustycznym prawdziwego słowa wywołującego.
- YouTubePolicyTest, LocalCommandPolicyTest, TransitSelectionStateTest oraz 35 testów Node przeszły.

## Ustawienia konkretnego tabletu

- YouTube PICTURE_IN_PICTURE=ignore: zapobiega systemowemu pływającemu oknu nad ISKRĄ. Na nowym tablecie trzeba wyłączyć dla YouTube tryb obrazu w obrazie w ustawieniach Androida.
- policy_control: immersive.full=com.google.android.apps.maps,pl.emoaitab.app,com.google.android.youtube
- Dostępność ISKRY musi być włączona. Nie instalowano nowych zależności.

## Otwarte sprawdzenia

- Wynik oddzielnego testu rzeczywistej reklamy zostanie dopisany poniżej. Sam brak reklamy nie potwierdza pomijania.
- Wcześniejszy test alternatyw tras zakończył się transit_options_unreadable. Nie deklarować potwierdzonej obsługi alternatyw tylko na podstawie kompilacji.
- Automatyzacja zależy od aktualnego interfejsu YouTube; nie ma gwarancji zgodności ze wszystkimi przyszłymi wersjami aplikacji.

Diagnostyka debug: mode=youtube, natural_end=true + end_test=true dla naturalnego końca; query pozwala wybrać krótki film; ads_test=true obserwuje reklamę do 90 sekund. Raporty mogą zawierać tytuły filmów; nie publikować prywatnych raportów, kluczy ani danych domowników.

## Wynik testu reklamy

Test na tablecie 2026-12-05: observed_ad=true, skip_actions=1, po akcji ad=false i odtwarzanie właściwego filmu „WARSZAWA — spacer po Stolicy Polski” na pełnym ekranie. Naciśnięcie wykonał lokalny nadzór ISKRY, bez ręcznego klikania testera. Pomijane są tylko reklamy z widocznym przyciskiem; reklamy bez przycisku trzeba odczekać.

## Muzyka — 2026-12-05

Polecenia „puść/włącz/odtwórz muzykę…” wymuszają jako pierwszy krok search_youtube. AI wybiera utwór z rzeczywistych wyników, a nie uruchamia tylko poprzedni ekran aplikacji. Dla tej intencji list_apps/open_app są niedozwolone; instrukcje narzędzi obejmują muzykę i teledyski. Samo odtworzenie nie obiecuje playlist ani działania w tle.

Test debug mode=youtube_ai używa rzeczywistego API i dokładnego polecenia „Puść muzykę relaksującą”, sprawdza flagę uruchomienia, pełny ekran i wznowienie. Tymczasowe logi diagnostyczne usunięto po analizie; klient API nie zapisuje logów.
