# Aktualizowanie ISKRY z innego komputera

1. Podłącz komputer i tablet do tej samej sieci Wi-Fi.
2. Przytrzymaj oczy ISKRY przez około 1,5 sekundy. W menu wybierz **Aktualizacja przez Wi-Fi**.
3. Na komputerze otwórz w przeglądarce adres wyświetlony na tablecie, wraz z numerem portu. Adres i kod zmieniają się przy nowej sesji.
4. Wpisz sześciocyfrowy kod i wybierz nowy plik APK. Kliknij **Prześlij aktualizację**.
5. Po sprawdzeniu pliku dotknij na tablecie **Zainstaluj sprawdzoną aktualizację**, a następnie potwierdź w Androidzie. Przy pierwszym użyciu Android wymaga zgody na instalowanie aplikacji z tego źródła.
6. Otwórz ISKRĘ po instalacji. Aktualizacja tego samego pakietu zachowuje ustawienia i zapisany klucz OpenAI; nie odinstalowuj starej aplikacji.

Do przesyłania wystarczy przeglądarka, bez USB, ADB i programu Windows. Jest to przesyłanie gotowego APK, a nie zdalna edycja kodu ani automatyczne pobieranie z GitHub. Sieć musi pozwalać urządzeniom komunikować się ze sobą (sieci gościnne mogą to blokować).

## Przygotowanie APK na drugim komputerze

Kod jest w repozytorium PiotrM1974/EMOAITAB. APK musi mieć identyfikator `pl.emoaitab.app`, ten sam certyfikat podpisu i versionCode nie mniejszy niż zainstalowana wersja. Przy kolejnych wydaniach zwiększaj versionCode.

Obecna wersja 0.2.0 (2) jest wersją debug podpisaną lokalnym kluczem z `C:\Users\lordd\.android\debug.keystore`. Samo sklonowanie repozytorium na drugi komputer nie wystarczy do uzyskania tego samego podpisu. Aby budować zgodne aktualizacje, należy bezpiecznie przenieść dotychczasowy magazyn podpisu i użyć go w konfiguracji Gradle. Nie umieszczaj magazynu podpisu ani klucza OpenAI w GitHub. Alternatywnie prześlij z drugiego komputera APK już zbudowany i podpisany na dotychczasowym komputerze. Produkcyjny proces podpisywania pozostaje do przygotowania.

## Ochrona odbioru

Odbiornik działa tylko po otwarciu ekranu aktualizacji, maksymalnie 10 minut. Zamknięcie ekranu kończy odbiór. Limit: 5 błędnych kodów, APK do 250 MiB, transfer do 150 sekund. Sprawdzane są pakiet, wersja i podpis; Android dodatkowo weryfikuje instalację. Transfer odbywa się lokalnym HTTP, bez szyfrowania, dlatego używaj zaufanej sieci. Odbiornik nie udostępnia klucza OpenAI ani danych domowników.

## Weryfikacja 2026-12-05

Zbudowano APK offline. Na Galaxy Tab A9 strona zwróciła HTTP 200, błędny plik został odrzucony (400), a prawidłowy APK przesłany przez Wi-Fi został zaakceptowany (200) z potwierdzeniem zgodnego podpisu i SHA-256. Próba złego kodu nie przyjęła pliku; klient PowerShell otrzymał reset połączenia zamiast czytelnej odpowiedzi 403. Testy JS: 35 zaliczonych. Nie wykonano pełnej macierzy testów alternatywnych podpisów, starszych wersji i wszystkich przerwań sieci.
