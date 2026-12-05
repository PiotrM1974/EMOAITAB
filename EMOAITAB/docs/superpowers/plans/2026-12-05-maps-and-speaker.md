# Mapy i rozmówca — plan realizacji

Cel: obsłużyć zatwierdzone polecenia tras, miejsc, godzin i zdjęć przez zainstalowane Mapy Google, z pierwszeństwem osoby mówiącej.

Architektura: MapsNavigator otwiera oficjalne adresy Maps URL, usługa dostępności czyta ekran i wykonuje wąsko określone operacje odczytu. Brak płatnego Maps Platform API i nowych zależności. Adres domu i praca danego rozmówcy pozostają w prywatnych ustawieniach tabletu.

- [x] Narzędzia tras: driving lub transit, wybór z kontekstu. Transit obejmuje wszystkie kategorie, także metro i kolej. Nazwy firm i ulic obsługuje wyszukiwanie.
- [x] Narzędzia godzin i zdjęć miejsca. Nie wybierać losowo między oddziałami. Obraz wyłącznie okna Map może być wysłany do OpenAI przy odczycie godzin niedostępnych tekstowo; bez zapisu na dysku.
- [x] Po mowie pozostawić widok 10 sekund, potem wrócić do twarzy. Nowe zapytanie unieważnia stary timer.
- [x] Głos bieżącej wypowiedzi ustala rozmówcę; kamera nigdy nie przypisuje tożsamości osoby stojącej obok. Niepewny głos oznacza brak identyfikacji. Prywatne wiadomości wymagają zgodnego głosu, twarzy i zgody.
- [x] Ograniczyć kontekst do 3 wymian/4500 znaków/2 minut, oddzielać rozmówców. Deduplikować tekst Map, ograniczyć do 10000 znaków z jawną flagą ucięcia. Mierzyć liczby tokenów bez zapisywania treści.
- [ ] Sprawdzić na tablecie samochód, komunikację, godziny, zdjęcia i powrót po 10 sekundach. Sprawdzić regresję testami lokalnymi.
- [ ] Zsynchronizować kod i instrukcje; nie wysyłać adresów, kluczy, modeli, APK ani zrzutów testowych.

Ryzyka do sprawdzenia: zmiany interfejsu Map, brak internetu lub godzin, wieloznaczne placówki, różny głos i twarz, brak pewnego głosu, niedostępna usługa sterowania, zmiana ekranu przez użytkownika podczas odczytu. Nie przedstawiać braku danych jako wyniku zerowego.
