# Mapy, rozmówca i koszty — 0.6.0 (8)

## Zakres

Mapy Google są osobną zainstalowaną aplikacją. MapsNavigator otwiera Maps URL i czyta widok przez zatwierdzoną usługę dostępności. Nie używa Maps Platform API. Własne okna ISKRY pozostają aplikacją Android.

- `get_directions`: driving albo transit, wszystkie kategorie komunikacji. `home` i `work` działają po obu stronach trasy. Jawny początek ma pierwszeństwo. Adresy przechowywane wyłącznie w prywatnych preferencjach tabletu; praca przypisana do ID rozmówcy.
- `find_map_place`: punkt, ulica, firma. Przy wielu pasujących placówkach AI ma doprecyzować cel.
- `get_place_hours`: widoczna wizytówka i próba rozwinięcia godzin. Gdy tekst niedostępny, obraz tylko okna Map trafia do OpenAI; bez zapisu na dysku. Brak danych nie jest informacją o zamknięciu.
- `show_map_photo`: zdjęcie z jednoznacznej wizytówki. Sukces otwarcia jest osobnym polem `photo_opened`; samo znalezienie miejsca nie oznacza pokazania zdjęcia.
- Powrót do ISKRY 10 sekund po zakończeniu głosu; błędy odtwarzania wracają od razu. Nowe wywołanie unieważnia stary timer. Zmiana aplikacji przez użytkownika nie jest cofana.

## Rozmówca

Pierwszeństwo ma pewnie rozpoznany głos bieżącej wypowiedzi. Obca twarz w kamerze nie zmienia rozmówcy. Niepewny lub nieaktualny głos nie otrzymuje tożsamości z kamery. Odczyt prywatnych wiadomości nadal wymaga zgodności głosu z widoczną twarzą oraz zgody adresata. Biometria nie jest gwarancją bezbłędności.

## Ograniczenie kosztów

- Proste, dokładnie dopasowane polecenia głośności/jasności, baterii i powrotu do twarzy wykonują się lokalnie bez modelu czatu. Prośby złożone lub z negacją pozostają z AI.
- Historia: do 3 wymian, 4500 znaków i 2 minut; zmiana rozmówcy czyści historię. Baza notatek, kalendarza i wiadomości nie jest przez to usuwana.
- Etykiety Map są deduplikowane, tekst ma limit 10000 znaków i flagę ucięcia. Obraz pobierany wyłącznie dla pytania o godziny.
- Cache do 6 krótkich, stałych komunikatów TTS w RAM; nie przechowuje wiadomości, notatek ani imion.
- ApiUsage przechowuje lokalnie wyłącznie liczniki żądań i tokenów odpowiedzi czatu, w tym cache wejścia. Nie zawiera treści ani klucza. Transkrypcja i synteza głosu nie są objęte tym licznikiem. Brak zmierzonego procentu oszczędności.
- Dokładniejsza transkrypcja aktywnych poleceń oraz wybrany głos pozostają w OpenAI. Czuwanie, uczenie głosu i rozpoznawanie osób pozostają lokalne.

## Pełny ekran na obecnym tablecie

Właściciel polecił ukryć paski także w Mapach. Na tablecie ustawiono `settings put global policy_control immersive.full=com.google.android.apps.maps,pl.emoaitab.app`. Poprzednia wartość była `null`. Efekt na Mapach sprawdzono zrzutem ekranu. To ustawienie systemowe konkretnego tabletu, nie uprawnienie APK. Na nowym urządzeniu najpierw sprawdzić dotychczasową wartość, nie nadpisywać innych reguł. Przywrócenie pierwotnego stanu tego tabletu: `settings delete global policy_control`. Gest krawędziowy może chwilowo odsłonić pasek.

## Weryfikacja i otwarte problemy

Kompilacja offline przeszła. 35 testów Node oraz testy Java identyfikacji i lokalnych komend przeszły. Na A9 przeszły testy lokalnych komend, tras samochodowej i komunikacji oraz timera powrotu. Podgląd zdjęcia potwierdzono ponownie po włączeniu pełnego ekranu. Odczyt szczegółów komunikacji objął przesiadkę, przystanek wysiadania i końcowy odcinek pieszy. Sprawdzono także kierunek odwrotny: od zapisanej pracy do domu. Odczyt obrazu działa, ale pełna tygodniowa tabela godzin NIE jest niezawodnie otwierana. Test wykazał, że ogólna etykieta rozwijania otwierała adres, więc usunięto takie dopasowanie. Można odpowiadać tylko na podstawie rzeczywiście widocznych godzin, bez dopowiadania reszty.

Zgłoszony błąd wymowy numeru linii (inna liczba niż na ekranie) pozostaje otwarty. Użytkownik następnie potwierdził poprawny numer w kolejnym zapytaniu: błąd jest sporadyczny, a nie odtwarzany za każdym razem. Nie przedstawiać go jako naprawionego. Próba zmiany normalizacji wymowy została zablokowana przez filtr narzędzia; kod tej poprawki nie został zapisany. Konieczne rozróżnienie źródła: tekst z Map, tekst odpowiedzi, wygenerowane audio. Nie zapisywać prywatnych rozmów w logach do tego celu.

Testy instrumentacyjne kończą proces ISKRY i mogą pozostawić usługę dostępności rozłączoną. Po każdym teście uruchomić MainActivity i sprawdzić związanie usługi. Nie usuwać danych aplikacji ani zgód innych usług.
