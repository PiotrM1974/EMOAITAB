# Rozpoznawanie rozmówcy — 0.4.0 (versionCode 5)

Decyzja użytkownika z 2026-12-05 zastępuje wcześniejszy projekt obserwowania drzwi i powitań: twarz rozpoznawana jest tylko podczas rozmowy. Nie przywracać automatycznych powitań przy wejściu.

- Kamera przednia startuje po lokalnym wykryciu ISKRA, równolegle ze słuchaniem pytania. Działa podczas odpowiedzi i 10-sekundowej kontynuacji. Stan ready/error, koniec rozmowy oraz rejestracja wzorca zamykają sesję.
- Brak pytania przez 12 sekund po wywołaniu kończy sesję. Trzy kolejne dopasowania jednej twarzy potwierdzają rozmówcę; pozostają próg 0.42 i przewaga 0.08 nad drugim kandydatem. Progi wymagają prób z domownikami.
- ConversationFace wiąże wynik z generacją rozmowy, odrzuca spóźnione klatki i zeruje tożsamość oraz zgodę na prywatne wiadomości po zakończeniu. Nazwa DoorPresenceService pozostała technicznie dla zgodności aktualizacji; kod nie analizuje już przekroczeń drzwi.
- AI otrzymuje lokalnie rozpoznane imię i liczbę oczekujących wiadomości, bez zdjęć wzorcowych. Instrukcja wymaga naturalnego wołacza (np. Piotrek → Piotrku), bez zgadywania. Maksymalne dodatkowe oczekiwanie przed żądaniem AI: 1.8 s; kamera zwykle pracuje już podczas pytania.
- get_my_messages zwraca liczbę, nie treść. Brak rozpoznania nie jest zerem wiadomości. AI może zapytać o odczyt; natywna zgoda jest aktywowana dopiero przy rozpoczęciu wypowiedzi z ofertą. Odczyt nadal wymaga potwierdzenia i widoczności właściwego odbiorcy.
- Ekran wzorca umożliwia wybór kamery. Domyślna tylna zachowana; użytkownik zatwierdził test przedniej. Ręczny przycisk wykonuje zdjęcie, zapisuje wyłącznie szyfrowany wektor lokalnie. Podgląd ma transformację obrotu i proporcji; JPEG i klatki rozpoznawania są obracane zgodnie z sensorem i pozycją ekranu.

## Test i pomiary

Na A9 zbudowano i zainstalowano APK bez kasowania danych. 35 testów Node przeszło. Instrumentacja `-e mode conversation` potwierdziła odrzucanie wyników poza sesją i ze starej generacji oraz wycofanie zgody po zmianie osoby i zakończeniu rozmowy. Po instrumentacji zawsze uruchomić MainActivity.

Log `IskraTiming` zawiera wyłącznie zdarzenia, numer sesji, czasy i flagi, bez kluczy, zdjęć, wektorów i tekstów rozmów:

- conversation_start — początek po wywołaniu;
- face_confirmed / wake_to_face_ms — pierwsza stabilna tożsamość;
- ai_context / face_known / wake_to_context_ms — tożsamość dostępna przy wysłaniu pytania;
- answer_ready / question_to_answer_ms — gotowa odpowiedź;
- speech_started / wake_to_speech_ms — początek odtwarzania;
- enrollment_complete — wynik ręcznego zapisu wzorca.

Do próby użytkownik ma zapisać wzorzec z przedniej kamery, a potem poprosić o krótki dowcip bez podawania imienia. Osobno potwierdzić, czy odpowiedź zawiera właściwy wołacz. Sam wynik `face_known=true` nie dowodzi poprawnego imienia w wypowiedzi ani trafnej identyfikacji. Próba z drugim domownikiem, słabym światłem oraz różnymi odległościami pozostaje konieczna do oceny niezawodności.

Debug-only alias `.DebugEnrollment --es name IMIE --ez front true` otwiera ekran ręcznego zapisu; nie wykonuje sam zdjęcia. Nie istnieje w wydaniu release. Aktualizacje Wi-Fi i podpis pozostają zgodne z wcześniejszym wydaniem.

## Wynik próby z użytkownikiem

Pierwsze odrzucenie było spowodowane dwoma wzorcami tej samej osoby, których wyniki 0.933 i 0.902 nie spełniały wymaganej przewagi 0.08. Użytkownik potwierdził tożsamość obu profili i zgodę na połączenie. Połączono je, zachowując nowy wzorzec; nie było wiadomości ani głosu do przeniesienia. Nie obniżono progu dopasowania. Narzędzie debug merge_profiles wymaga jawnego wskazania dwóch nazw, przenosi odbiorcę wpisów przed usunięciem duplikatu, zachowuje historię i głos; odmawia automatycznego rozstrzygnięcia dwóch wzorców głosu.

Dwie próby po połączeniu: wykrycie słowa ISKRA → stabilne rozpoznanie 1498 ms / 1409 ms; → kontekst AI z rozpoznanym imieniem 2241 ms / 2437 ms; → początek odtwarzania 6708 ms / 5301 ms. Czas od wywołania obejmuje wypowiadanie pytania. Użytkownik potwierdził poprawne użycie wołacza w odpowiedzi. Jest to test jednej osoby w bieżących warunkach, nie kalibracja niezawodności dla wszystkich domowników.
