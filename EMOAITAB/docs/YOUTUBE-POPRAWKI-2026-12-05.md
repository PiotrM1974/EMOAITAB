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

## Reklama zasłaniająca wyniki muzyki

Na rzeczywistym ekranie „muzyka relaksacyjna” reklama OpenArt zajmowała cały obszar listy. Nie było widocznego zwykłego filmu, a przewijanie szukało kontenera wyłącznie nad kartą zwykłego filmu. Poprawka wybiera znany, przewijalny kontener YouTube id/results, także gdy widoczne są tylko reklamy. Wyszukiwanie przegląda do sześciu widoków zamiast uznawać samą reklamę za brak wyników. Diagnostyka youtube_ai najpierw sprawdza tę konkretną frazę, potem wykonuje polecenie przez AI.

Drugi potwierdzony problem: opis karty filmu zmienia się przy przewijaniu (np. znika „Wyświetl kanał”). Dopasowanie całego opisu prowadziło do video_result_no_longer_visible. Dopasowanie używa teraz dokładnego tytułu i czasu nagrania, odrzuca reklamy, wymaga jednej pasującej widocznej karty. Wyniki są deduplikowane tym samym kluczem. Test jednostkowy sprawdza zmianę metadanych i odrzucenie innego tytułu. Limit przewinięć wstecz obejmuje wszystkie zebrane strony.

Po poprawkach wykonano dwa kolejne udane testy youtube_ai na tablecie: wyszukanie „muzyka relaksacyjna” zwróciło 5 wyników, następnie prawdziwe AI wykonało search_youtube -> play_youtube_result dla „Puść muzykę relaksującą”. Wybrany utwór „Flying” odtwarzał się na pełnym ekranie. Potwierdzono ponowne wyszukanie po wcześniejszym odtwarzaniu. YouTubePolicyTest i 35 testów Node przeszły. APK z poprawkami zainstalowano bez usuwania danych.

## Reklama bez przycisku Pomiń i powrót z odpowiedzi głosowej

Na zgłoszonym ekranie reklama była zatrzymana w małym odtwarzaczu z otwartym panelem reklamy. Wznowienie po TTS wymagało istniejącego pełnego ekranu i w przeciwnym razie wykonywało pauzę. MainActivity teraz ponownie doprowadza YouTube do pełnego ekranu przez YouTubeNavigator.control(resume), opcjonalnie zamyka dokładnie rozpoznany panel reklamy, a dopiero potem wznawia. Nasłuch kontynuacji nie jest uruchamiany w trakcie tej operacji. Brak przycisku Pomiń nie wywołuje pauzy; nadzór odtwarzania klika wyłącznie widoczny przycisk, a w innym przypadku pozwala reklamie grać.

Test youtube_ai po poprawce celowo opuszcza pełny ekran przed wznowieniem; przywrócenie pełnego ekranu i odtwarzanie potwierdzone na tablecie. 35 testów Node przeszło.

Autostart: BOOT_COMPLETED obsługuje AgendaReminderReceiver wyłącznie do odtworzenia przypomnień. Obecna wersja nie uruchamia automatycznie MainActivity ani nasłuchu po restarcie tabletu.

Ponowny test rzeczywistej reklamy po poprawce wznowienia: observed_ad=true, skip_actions=1, następnie ad=false i odtwarzanie filmu na pełnym ekranie. Autostart dodano później — aktualny opis znajduje się w AUTOSTART.md.
