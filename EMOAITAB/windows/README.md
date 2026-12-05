# Panel Windows — konfiguracja ISKRY przez USB

Uruchom **ISKRA-USB.cmd**. Nie wymaga instalacji. Korzysta z Windows PowerShell, WinForms oraz istniejącego ADB (PATH lub lokalne narzędzia projektu Gnomek).

1. Podłącz A9 przez USB i zaakceptuj debugowanie USB na tablecie.
2. Wybierz urządzenie i kliknij **Uruchom ISKRĘ na tablecie**.
3. Przytrzymaj oczy na tablecie przez 1,5 sekundy i wybierz **OpenAI / API**. Przepisz sześciocyfrowy kod z tabletu. Wklej klucz OpenAI API w maskowane pole Windows.
4. Kliknij **Prześlij i zapisz na tablecie**. Poczekaj na potwierdzenie.
5. Na tablecie wybierz **Wróć do ISKRY**. Można odłączyć komputer.

Po pięciu minutach lub pięciu próbach włącz odbiór ponownie na tablecie, aby otrzymać nowy kod. Klucz nie jest zapisywany przez panel na Windows ani przekazywany jako argument ADB. Na tablecie zapisuje go Android Keystore/AES-GCM. Potwierdzenie zapisu nie oznacza potwierdzenia poprawności klucza przez OpenAI — sprawdź to pytaniem po haśle ISKRA.

API OpenAI rozlicza się oddzielnie od abonamentu ChatGPT. Panel uruchamia skrypt z ExecutionPolicy Bypass wyłącznie dla własnego procesu; nie zmienia systemowej polityki Windows.
