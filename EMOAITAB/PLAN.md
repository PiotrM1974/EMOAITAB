# EMOAITAB — plan aplikacji na Galaxy Tab A9

**Stan na 5 grudnia 2026 r.** Plan realizacji. Wynikiem prac ma być oddzielny, podpisany APK do zainstalowania na Samsungu Galaxy Tab A9. Użytkownik uruchomi aplikację z własnej ikony, wpisze klucz w ustawieniach i będzie mógł rozmawiać z ISKRĄ po polsku, pokazać jej przedmiot albo pozwolić jej rozpoznać znanego domownika.

Kolejność zadań, docelowe pliki, komunikaty między modułami i testy opisuje [szczegółowy plan wdrożenia](PLAN-WDROZENIA.md).

**Architektura proponowana w planie.** Aplikacja Android w Kotlinie wykorzysta obecną twarz, animacje i moduły ISKRY jako lokalne zasoby WebView. Android obsłuży kamerę, uprawnienia i rozpoznawanie twarzy. Prywatna usługa Node.js obsłuży połączenie z OpenAI, klucz użytkownika i narzędzia sieciowe. Proponowany identyfikator testowy pakietu to `pl.emoaitab.app`.

**Zasada działania.** W trybie OpenAI model interpretuje wypowiedzi i zdarzenia oraz wybiera słowa, mimikę i efekty. Potwierdzone wejście domownika przez drzwi uruchamia obowiązkowe powitanie przez OpenAI. Na tablecie działają pomiary kamery, logika przejścia przez drzwi, odtwarzanie animacji, zegar, minutnik, reguły ciszy i ręczne elementy sterowania. Tryb Demo zachowuje lokalne, oznaczone przykłady i działa bez klucza.

## 1. Funkcje przenoszone z ISKRY

Punktem odniesienia jest obecny katalog roboczy ISKRY. Przed przeniesieniem trzeba przypiąć jego dokładny stan w projekcie i zapisać zestaw scenariuszy porównawczych. Kod twarzy oraz moduły zachowań i domu trafią do własnego pakietu aplikacji wraz z kontraktem. APK ma działać bez uruchomionego symulatora Windows.

| Obszar | Zakres na tablecie |
| --- | --- |
| Twarz, dotyk i ruch | Kwadratowa twarz, wszystkie osiem ekspresji, tryb pokazu mimiki, animowane stany pracy, reakcja na dotknięcie oraz przyciski demonstracyjne sześciu gestów IMU. Zachować sekwencję mocnego potrząśnięcia z gwiazdami, kołysaniem, zamianą oczu i oszołomieniem. |
| Efekty sytuacyjne | Kwiat, komiksowy śmiech, nuty, wiadomości, sen i pobudka, fajerwerki, gwiazdki, biret, koperta i siedem wariantów pogody. |
| Rozmowa | Wpisywanie po polsku bez mikrofonu, aktywacja głosowa słowem „ISKRA”, głosowa odpowiedź, napisy, wyciszenie i dotychczasowy charakter ISKRY. Domyślny głos `marin`. Opcjonalnie zatwierdzony własny głos, gdy pozwalają na to ustawienia konta i model. |
| Zegar i zachowania | Zegar, minutnik, demonstracyjne żarty, zaczepki, ustawienie częstości i cisza nocna. Zachować strefę Europe/Warsaw jako domyślną, 45 minut minimalnej przerwy oraz progi 0, 1 i 3 zaczepki dziennie zgodnie z ustawieniem. |
| Pogoda i wiadomości | Bieżące dane ze źródłami, pytanie o miejscowość, gdy jej brakuje, animacja pogody, wiadomości Polska i Świat, fakt odrębny od opinii, odświeżanie ręczne i opcjonalne automatyczne raz rano i raz wieczorem podczas działania aplikacji na pierwszym planie. Demo wyświetla oznaczone przykłady. |
| Wirtualny salon i poczta | Symulatory Hue, telewizora Samsung i Play, ręczne polecenia, scena wieczoru filmowego oraz stany niedostępności. Rzeczywista skrzynka, sprzęt domowy i firmware Waveshare wykraczają poza zachowanie obecnej wersji. Koperta pozostaje animacją. |
| Ustawienia i podgląd | Tryby Demo i OpenAI, napisy, ustawienia zachowania, reset ustawień, podgląd efektów oraz ekrany dodawane w tym planie. |

## 2. Ekrany i pierwsze uruchomienie

1. **Twarz i rozmowa.** Twarz, zegar, napisy, pole tekstowe, wyciszenie, przełącznik „Nasłuchuj słowa ISKRA”, stan połączenia i widoczny stan kamery. Sygnalizacja odróżnia czuwanie lokalne od przyjmowania pytania. Układ dostosowany do pionu i poziomu A9.
2. **Kamera.** Osobne ustawienia „Rozpoznawanie domowników” i „Pokazuj przedmioty”. W ustawieniach rozpoznawania dodać podgląd do kalibracji progu, oznaczenia strony wejściowej i strony mieszkania oraz próbę w obu kierunkach. Przy pierwszym użyciu krótka informacja o tym, kiedy obraz opuszcza tablet i prośba o systemowe uprawnienie. Wyłączenie zatrzymuje przechwytywanie.
3. **Domownicy.** Dodaj profil za zgodą osoby, wpisz preferowane imię, pokaż twarz z kilku kątów, zakończ rejestrację, edytuj imię albo usuń profil i wzorce. Rejestracja będzie oddzielona od bieżącego wykrywania obecności.
4. **OpenAI.** Pole maskowane na klucz projektu API. Akcje „Zapisz i sprawdź”, „Zmień” i „Usuń”. Statusy obejmują brak konfiguracji, poprawne połączenie, błędny klucz, brak dostępu lub limit rozliczeń, chwilowy limit, brak sieci i niedostępną usługę. Wpisany sekret jest czyszczony z formularza po przekazaniu i nie jest później pokazywany.
5. **Wiadomości, salon, ustawienia i pokaz.** Obecne funkcje w panelach dostosowanych do dotyku oraz czytelne informacje o trybie Demo.

Pierwsze uruchomienie prowadzi do działającego Demo. Po sparowaniu aplikacji z prywatną usługą można wpisać klucz, sprawdzić połączenie i rozpocząć rozmowę. Aplikacja prosi o dostęp do mikrofonu przy pierwszym włączeniu nasłuchu, a o dostęp do kamery przy pierwszym użyciu funkcji wizualnej.

### Aktywacja rozmowy słowem „ISKRA”

- Tablet rozpoznaje słowo „ISKRA” lokalnie, gdy aplikacja działa na pierwszym planie, nasłuch jest włączony i użytkownik udzielił zgody na mikrofon. Przed aktywacją żadne audio z przedpokoju ani jego transkrypcja nie trafiają do OpenAI. Krótki bufor techniczny pozostaje w pamięci, a dźwięk sprzed końca słowa aktywującego jest odrzucany.
- Działają „ISKRA, jaka jest pogoda?” oraz samo „ISKRA”, po którym tablet przez krótki czas czeka na pytanie. Detektor szuka wywołania na początku wypowiedzi albo wypowiedzianego osobno. Po otwarciu tury wizualna sygnalizacja informuje, że ISKRA słucha. Samo hasło bez dalszej wypowiedzi wygasa bez żądania do OpenAI.
- Słowo „ISKRA” jest jedynym sposobem rozpoczęcia tury głosowej. Aktywacja obejmuje jedną wypowiedź. Po końcu pytania, anulowaniu lub przekroczeniu czasu aplikacja zamyka przekazywanie dźwięku. Kolejne pytanie głosowe, także uzupełniające, znów zaczyna się od „ISKRA”. Kontekst pozostaje w sesji. Przełącznik nasłuchu włącza lub wyłącza lokalne rozpoznawanie hasła. Wysłanie tekstu jest osobnym, jawnym poleceniem.
- Aplikacja wstrzymuje wykrywanie hasła, gdy sama odtwarza głos, aby powitanie lub odpowiedź nie otworzyły następnej tury. Wyłączenie nasłuchu, blokada ekranu lub przejście do tła zamykają tor mikrofonu. Powitania i mimika po rozpoznaniu wejścia pozostają osobnymi zdarzeniami z kamery i nie otwierają mikrofonu.

## 3. Rozpoznawanie domowników przez AI

- Kamera przednia przekazuje klatki do lokalnego detektora twarzy i lekkiego modelu AI tworzącego wzorce twarzy. Porównanie następuje wyłącznie z zapisanymi profilami. Wybór konkretnego modelu zależy od licencji wag, czasu działania i trafności zmierzonej na A9. CameraX odpowiada za przechwytywanie, a lokalny model za dopasowanie.
- Profil zawiera pseudonim lub imię, identyfikator, datę zgody, wersję modelu i zaszyfrowane wzorce. Przykładowe ujęcia są przetwarzane w pamięci. Wzorce są wyłączone z kopii zapasowych i usuwane przy usunięciu profilu. Zmiana modelu wymagająca nowego wzorca kieruje użytkownika do ponownego dodania twarzy.
- Rozpoznanie wymaga zgodności kilku kolejnych klatek, dostatecznej jakości i wyraźnej przewagi nad drugim wynikiem. Każda śledzona osoba jest oceniana oddzielnie. Przy niepewnym dopasowaniu tablet nie przypisuje przejścia do profilu. Obraz i wzorce z rozpoznawania zostają na urządzeniu.

### Powitanie przy drzwiach wejściowych

- **Montaż i kalibracja.** Galaxy Tab A9 wisi w przedpokoju, z przednią kamerą skierowaną na drzwi wejściowe. W podglądzie wyznacza się próg i dwie strefy po jego stronach. Przed odbiorem sprawdzić, czy skrzydło drzwi, podświetlenie z zewnątrz lub kąt widzenia nie uniemożliwiają rozróżnienia kierunku. Aplikacja analizuje ten obszar lokalnie. Podczas pracy przy drzwiach pozostaje na pierwszym planie. Blokada ekranu lub przejście do tła wstrzymuje obserwację.
- **Kierunek i tożsamość.** Wejście oznacza spójny ruch tej samej osoby ze strefy wejściowej na stronę mieszkania. Wyjście przebiega w przeciwnym kierunku. Twarz może zostać rozpoznana przed progiem albo tuż po nim w ramach tego samego ciągłego śledzenia. Przy wyjściu twarz może być odwrócona od kamery, więc należy zachować powiązanie ze śledzoną osobą, jeśli udało się ją pewnie rozpoznać wcześniej. Przy zgubieniu śladu lub pomieszaniu osób stan profilu pozostaje bez zmian.
- **Stan osobno dla każdego domownika.** Początkowy stan to „nieustalony”. Pierwsze potwierdzone wejście ustawia „w domu” i uruchamia jedno powitanie. Przechodzenie po przedpokoju, patrzenie w kamerę, zniknięcie z kadru, samo otwarcie drzwi i niewyraźny ruch przy progu nie zmieniają tego stanu. Potwierdzone wyjście tej osoby ustawia „poza domem” bez powitania. Jej następne potwierdzone wejście znów uruchamia jedno powitanie, choćby wróciła po kilku sekundach. Stan i identyfikator obsłużonego wejścia są zapisywane lokalnie, aby restart ani ponowienie żądania nie uruchamiały kolejnego powitania.
- **Obowiązkowa odpowiedź OpenAI.** Przy potwierdzonym wejściu zapisanego profilu z włączonym powitaniem aplikacja wysyła osobne żądanie. Poza godzinami ciszy OpenAI dostaje preferowane imię i układa krótkie powitanie po polsku. Ręczne wyciszenie pozwala wtedy pokazać powitanie w napisie bez dźwięku. Przy trwającej wypowiedzi powitanie słowne ma pierwszeństwo tuż po niej, o ile wejście jest nadal aktualne. Powitania są niezależne od dziennego limitu zaczepek.
- **Godziny ciszy.** OpenAI wybiera wyłącznie mimikę twarzy. Aplikacja wykonuje samą animację, bez głosu, dźwięku, napisu, powiadomienia i innych efektów. Obowiązuje ustawiony przedział ciszy w strefie aplikacji. Jeśli wejście nastąpi w godzinach ciszy lub cisza zacznie się przed odtworzeniem, obowiązuje mimika. Gdy cisza zacznie się w trakcie powitania słownego, aplikacja zatrzymuje dźwięk i usuwa napis. Mimika zalicza to wejście jako obsłużone. Po zakończeniu ciszy aplikacja nie odtwarza pominiętego powitania słownego.
- **Brak pewności lub połączenia.** Niepewna tożsamość lub kierunek nie wywołują powitania z imieniem. Wyjście, którego kamera nie zarejestrowała, nie resetuje stanu domownika. Przy niedostępnym OpenAI aplikacja nadal aktualizuje potwierdzone przejścia. Może ponowić próbę przez krótki czas pod tym samym identyfikatorem, a po wygaśnięciu zdarzenia nie odtwarza spóźnionego powitania.

## 4. Rozumienie tego, co użytkownik pokazuje

1. Użytkownik mówi „ISKRA, co to jest, co trzymam?”, wpisuje pytanie w aplikacji albo używa przycisku „Pokaż przedmiot”. OpenAI interpretuje polecenie w kontekście rozmowy. Pytanie ogólne, np. „Co to jest zorza polarna?”, nie powoduje pobrania obrazu.
2. Gdy OpenAI poprosi o obraz narzędziem `request_object_view`, aplikacja sprawdza aktualny identyfikator tury, aktywny tryb analizy przedmiotów i zgodę na tę klatkę. Zgodę wyraża przycisk „Pokaż przedmiot” lub jawne polecenie w bieżącym tekście bądź transkrypcji. Jeżeli transkrypcja jest niedostępna albo intencja jest niejasna, aplikacja prosi o potwierdzenie. Jeżeli kamery nie włączono, aplikacja poprosi o jej uruchomienie. Samo wykrycie twarzy lub zdarzenie proaktywne nie pozwala na wysłanie obrazu.
3. Podgląd pomaga umieścić przedmiot w środku. Aplikacja wybiera jedną świeżą klatkę z aktywnej kamery, kadruje ją na przedmiot, maskuje wykryte twarze i wysyła tylko ten obraz. Jeżeli bezpieczny kadr jest niedostępny, prosi o zmianę ujęcia. Domyślnie klatka nie jest zapisywana na urządzeniu ani przez usługę aplikacji.
4. Model opisuje to, co widzi, głosem i w napisach. Przy niewyraźnym lub wieloznacznym obrazie prosi np. „Przybliż etykietę” albo „Pokaż drugą stronę”. Następne ujęcie wymaga potwierdzenia lub kolejnego polecenia. Aplikacja zachowuje kontekst rozmowy, żeby rozumieć kontynuacje typu „A do czego to służy?”.
5. Preferowana jest klatka w tej samej sesji Realtime. Oficjalny katalog wymienia wejście obrazu dla obecnego `gpt-realtime-2.1-mini`. Przed wdrożeniem na A9 należy sprawdzić rzeczywiste przyjęcie zdarzenia `input_image` i czas odpowiedzi. Jeżeli ten przebieg będzie zawodny, wydzielić analizę klatki do OpenAI Responses i przekazać opis do tej samej rozmowy Realtime. Także w tej ścieżce odpowiedź i ekspresję wybiera OpenAI.

## 5. OpenAI, klucz i działanie bez sieci

- Jedna dedykowana konfiguracja OpenAI dla EMOAITAB. Realtime obsługuje rozmowę, interpretację intencji, reakcje i narzędzia animacji. Responses z aktualnymi źródłami obsługuje pogodę i wiadomości oraz, jeśli potrzebna, wydzieloną analizę obrazu. Minutnik i akcje salonu użytkownika są wykonywane lokalnie po zweryfikowaniu nazwy akcji, parametrów i źródła polecenia. Model nie może uruchomić kamery ani zmienić stanu salonu na podstawie przypadkowego zdarzenia.
- Klucz użytkownik wprowadza na tablecie w natywnym ekranie ustawień. Po jednorazowym sparowaniu tablet wysyła go przez HTTPS do prywatnej usługi należącej do użytkownika. Usługa przechowuje klucz zaszyfrowany i zestawia sesję OpenAI Realtime przez WebSocket. Aplikacja łączy się z usługą po WSS i przekazuje dźwięk dopiero po lokalnym wykryciu hasła „ISKRA”. Tablet zachowuje w chronionej pamięci tylko dane parowania. Klucza nie ma w APK, WebView, logach ani kopiach zapasowych aplikacji.
- Do pierwszych prób przewidziano prywatną usługę na komputerze lub innym hoście w sieci domowej. Może później działać na stale dostępnym prywatnym hoście bez zmiany APK. Jej konkretne miejsce uruchomienia pozostaje do ustalenia przed konfiguracją wdrożenia. Usługa ma przyjmować tylko sparowane urządzenia, nakładać limity sesji, zdarzeń i analiz obrazu oraz umożliwiać cofnięcie parowania i usunięcie sekretu.
- Wpisywany jest klucz projektu z platformy OpenAI API. Rozliczenia API są oddzielne od subskrypcji ChatGPT. Panel rozróżnia problem klucza, dostępu do modelu, limitu i sieci. Test klucza jest uruchamiany świadomie przy konfiguracji. Przed płatnymi próbami użyć testowego klucza projektu i ustalonego limitu.
- Przy niedostępnym OpenAI nadal działają Demo, zegar, minutnik i lokalne symulacje. Interfejs pokazuje stan połączenia i umożliwia ponowienie. Spóźniona odpowiedź z poprzedniej sesji nie może uruchomić efektu ani trafić do nowej rozmowy. Po utracie sieci żaden obraz nie czeka w kolejce do wysłania.

## 6. Etapy implementacji

Poniższe ścieżki są planowanymi miejscami kodu w katalogu EMOAITAB. Na etapie planu istnieje tylko ten dokument.

### Etap 1 — podpisywalny Android i zgodność z ISKRĄ

- [ ] Przenieść kontrakt, renderowanie twarzy, efekty, reguły proaktywności i salon do `android/app/src/main/assets/iskra/`. Źródła w obecnym projekcie to `contracts/iskra.json`, `simulator/public/`, `simulator/behavior.mjs` i `simulator/home.mjs`.
- [ ] Dodać `MainActivity.kt` z lokalnym WebView, zasobami przez `WebViewAssetLoader` i ograniczonym mostkiem do ekranu natywnego. Zachować granice pochodzenia zasobów. Tekst i adresy zwrócone przez model mają być traktowane jako dane.
- [ ] Na A9 uruchomić lokalne Demo w trybie samolotowym. Porównać ekspresje, efekty, sześć zdarzeń ruchu, ustawienia, zegar, minutnik i salon z macierzą funkcji z sekcji 1. Sprawdzić orientację, powrót z uśpienia i brak poziomego przewijania.

### Etap 2 — panel klucza, rozmowa i komplet funkcji OpenAI

- [ ] W `service/src/server.mjs` wdrożyć parowanie, status i operacje klucza oraz połączenie WSS do rozmowy, opisane w szczegółowym planie. W `service/src/openai.mjs` zachować kontrakty pogody, wiadomości, głosu i narzędzi animacji. Zestawić szyfrowane połączenie i utrwalanie klucza z możliwością usunięcia.
- [ ] W `OpenAiSettingsActivity.kt` wdrożyć pole, test, zmianę i usuwanie klucza. Tekst ma działać przy odrzuconej zgodzie na mikrofon. W `WakeWordController.kt` dodać lokalną detekcję „ISKRA” oraz nadzorować cykl życia mikrofonu. Do modułu rozmowy przekazywać wyłącznie dźwięk aktywnej tury, zaczynając od próbki po słowie aktywującym. Anulowanie, wyłączenie nasłuchu, blokada lub przejście do tła zamykają otwartą turę.
- [ ] Na A9 sprawdzić „ISKRA, jaka jest pogoda?” bez pauzy, samo hasło, pytanie po krótkiej pauzie, kolejne pytanie z hasłem oraz rozmowę domowników, telewizor i wypowiedź urządzenia bez jawnego wywołania. W zapisie żądań zwykła rozmowa i mowa sprzed hasła dają zero wysłanego audio i zero odpowiedzi. Samo hasło bez pytania nie powoduje wywołania API. Rozmowa po zakończeniu pytania nie trafia do kolejnej tury. Osobno sprawdzić przypadkowe użycie wyrazu „iskra” w środku wypowiedzi i stroić detektor na stanowisku w przedpokoju.
- [ ] Zweryfikować scenariusze tekst/głos, reakcję modelu na dotyk i żart, minutnik, pogodę bez podanej miejscowości, wiadomości PL i Świat ze źródłami, autoaktualizację, przerwę między zaczepkami i wysyłanie poleceń wyłącznie do symulatorów. W teście klucz ma zniknąć po usunięciu bez pojawienia się w APK, logach i odpowiedziach HTTP.

### Etap 3 — kamera, rozpoznawanie AI i powitania przy wejściu

- [ ] Dodać `CameraController.kt` dla cyklu życia i jednej współdzielonej kamery, `FaceRecognizer.kt` dla detekcji i klasyfikacji wyniku dopasowania oraz `ProfilesStore.kt` dla zgody i zaszyfrowanych wzorców.
- [ ] Dodać `DoorCrossingTracker.kt` i kalibrację progu. Śledzić ciągłość ruchu oraz przypisywać potwierdzone przejście do konkretnego profilu. Zapisywać lokalny stan profilu i identyfikator zdarzenia do obsłużenia w jednej operacji. Połączyć wejście z obowiązkowym żądaniem OpenAI w `presence.mjs` i deduplikować odpowiedzi. Przekazywać typ zdarzenia i dozwolone imię.
- [ ] Przetestować pełną sekwencję dla każdego profilu. Pierwsze wejście daje jedno powitanie w formie odpowiedniej dla ustawionych godzin ciszy. Krążenie po przedpokoju, zniknięcie z kadru, ponowne spojrzenie w kamerę, otwarcie drzwi i restart po powitaniu nie dają dodatkowego powitania. Wyjście nie daje powitania, lecz natychmiastowy powrót daje dokładnie jedno nowe. Przejście jednej osoby nie zmienia stanu drugiej. Powtórzenie zdarzenia nie odtwarza powitania ponownie. Sprawdzić ręczne wyciszenie, utratę internetu i anulowanie po wygaśnięciu zdarzenia.
- [ ] Przetestować ciszę z przedziałem obejmującym północ. Wejście w czasie ciszy uruchamia dokładnie jedną mimikę, bez ścieżki audio, napisu, powiadomienia i efektu dodatkowego, nawet gdyby odpowiedź modelu zawierała tekst. Sprawdzić rozpoczęcie ciszy podczas oczekiwania na odpowiedź i podczas odtwarzania. Po zakończeniu ciszy nie może pojawić się zaległe powitanie. Kolejne potwierdzone wyjście i wejście po ciszy pozwalają przywitać się po imieniu.
- [ ] Na zamontowanym A9 sprawdzić przejścia w obie strony, domownika wychodzącego tyłem do kamery, zasłonięcie przez skrzydło drzwi, gościa, dwie osoby, podobne twarze i słabe światło. Dla dwóch profili zachować cel co najmniej 9 poprawnych dopasowań na 10 kontrolowanych wejść przy typowym świetle i zero błędnych przypisań w 20 próbach z gośćmi lub niejednoznacznym kadrem. Dla każdego poprawnie potwierdzonego wejścia przy dostępnym OpenAI oczekiwać jednego powitania po imieniu poza ciszą albo jednej mimiki w godzinach ciszy. Sprawdzić odmowę zgody systemowej i usunięcie profilu. Zapisać czasy reakcji i zużycie baterii.

### Etap 4 — pytania o przedmioty

- [ ] W `vision.mjs` obsłużyć `request_object_view` z limitem jednej klatki na polecenie oraz identyfikatorem tury. W `CameraController.kt` dodać przechwyt świeżej klatki w wybranym trybie kamery. Przy kończeniu tury poczekać na wynik obrazu przed wygenerowaniem odpowiedzi i odrzucać odpowiedzi ze starej tury.
- [ ] Sprawdzić na A9 pytania głosowe i tekstowe o przedmiot, etykietę, dwa przedmioty, nieczytelny kadr, pytanie ogólne bez zdjęcia, anulowanie oraz utratę sieci. Potwierdzić w testowym zapisie żądań, że samo pojawienie się osoby wysyła zero klatek, a jedno jawne polecenie wysyła co najwyżej jedną.

### Etap 5 — odbiór i pakiet do instalacji

- [ ] Uruchomić testy bazowe ISKRY, testy aplikacji Android i usługi z atrapami OpenAI oraz macierz prób na fizycznym A9. Próby z rzeczywistym kluczem wykonać osobno. Sprawdzić aktualizację APK tym samym podpisem, zachowanie ustawień i usuwanie danych.
- [ ] Dostarczyć podpisany APK testowy, sumę SHA-256, krótką instrukcję instalacji i parowania oraz raport z testów rzeczywiście wykonanych na A9. Zmierzyć opóźnienie pierwszej odpowiedzi, powitania i odpowiedzi na pytanie o obraz, płynność animacji przy kamerze oraz baterię w 30-minutowej sesji.
- [ ] Odbiór użytkowy. Na tablecie da się zainstalować i otworzyć EMOAITAB, uruchomić Demo offline, poprawnie zapisać i skasować klucz, porozmawiać po polsku po wywołaniu „ISKRA” i otrzymać odpowiedź na „ISKRA, co to jest, co trzymam?”. Rozmowy domowników bez wywołania nie uruchamiają odpowiedzi ani przesyłania dźwięku. Na ścianie w przedpokoju tablet wita rozpoznanego domownika przy wejściu po imieniu poza godzinami ciszy, a w godzinach ciszy wyłącznie mimiką. Podczas ruchu po domu nie ma kolejnego powitania. Następne powitanie następuje po potwierdzonym wyjściu i kolejnym wejściu. Funkcje z sekcji 1 przechodzą porównanie z ISKRĄ.

## Źródła techniczne

- Dokumentacja Androida. [Zasoby lokalne w WebView](https://developer.android.com/develop/ui/views/layout/webapps/load-local-content), [CameraX](https://developer.android.com/media/camera/camerax), [podpisywanie APK](https://developer.android.com/studio/publish/app-signing).
- Dokumentacja OpenAI. [Bezpieczeństwo klucza API](https://help.openai.com/en/articles/5112595-best-practices-for-api-key-safety), [rozliczenia API i ChatGPT](https://help.openai.com/en/articles/9039756-managing-billing-for-chatgpt-and-the-api-platform), [zdarzenia klienta Realtime](https://developers.openai.com/api/reference/resources/realtime/client-events), [wejście obrazu w Realtime](https://developers.openai.com/api/docs/guides/realtime-conversations#image-inputs), [karta obecnego modelu](https://developers.openai.com/api/docs/models/gpt-realtime-2.1-mini), [analiza zdjęć w Responses](https://developers.openai.com/api/docs/guides/images-vision?api-mode=responses).
