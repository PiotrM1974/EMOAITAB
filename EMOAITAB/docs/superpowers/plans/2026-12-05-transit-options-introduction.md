# Warianty komunikacji i przedstawienie ISKRY

Wymagania zatwierdzone w rozmowie: sprawdzać wielość wariantów, domyślnie pierwszy; następne na prośbę z zachowaniem początku i celu. Przed wypowiedzią pozostawić wybraną trasę na mapie. Zachować powrót po 10 sekundach od końca wypowiedzi. Przedstawienie rozpoznanemu rozmówcy: „Jestem Iskra, wasza osobista asystentka i opiekun domu”. Nierozpoznanemu: „Jestem Iskra, miło mi poznać”. Ograniczenie dla obcego głosu dotyczy tylko przedstawienia.

Podejście: lokalne stałe odpowiedzi zamiast generowania tekstu przez AI; istniejąca integracja Map z wyborem rzeczywistych kart wariantów zamiast zgadywania alternatywy. Bez nowych zależności.

- [x] Testy żądań przedstawienia, obu dokładnych odpowiedzi i odrzucania negacji/obcych kontekstów.
- [x] LocalCommandPolicy/LocalCommands: odpowiedź zależna od bieżącego pewnego głosu, bez modelu czatu. Narzędzie dla parafraz rozpoznanych przez AI zwraca tę samą stałą odpowiedź.
- [x] TabletAccessibilityService: czytanie osobnych kart wariantów i wybór po ich podpisie; przewijanie kontenera listy natywną akcją bez gestów po mapie.
- [x] MapsNavigator: krótkotrwały kontekst ostatniej trasy przypisany rozmówcy, narzędzie wyboru kolejnej/wskazanej opcji, jawna liczba znalezionych opcji bez udawania pełnej liczby ukrytych wyników.
- [x] Po odczycie szczegółów ponownie otworzyć wybrany wariant. Oddzielić tekst wybranego wariantu od alternatyw w kontekście modelu.
- [ ] Testy lokalne, build offline, instalacja bez kasowania danych i test na A9. Uaktualnić dokumentację i zsynchronizować wyłącznie pliki zadania.

Przypadki brzegowe: brak poprzedniej trasy, inny rozmówca, przedawniony kontekst, tylko jeden widoczny wariant, zmieniona lista odjazdów, niedostępna opcja, niewidoczny kontener przewijania. Błąd nie może być przedstawiany jako potwierdzony brak innych połączeń.

Stan weryfikacji: testy lokalne i build przeszły. Test fizyczny wariantów tras zgłosił transit_options_unreadable, więc ten zakres pozostaje otwarty. Aktualne wyniki pozostałych funkcji są w docs/YOUTUBE-POPRAWKI-2026-12-05.md.
