# Responsywność ISKRY — 0.3.1 (4), 2026-12-05

Zgłoszenie użytkownika: aplikacja wyglądała na zawieszoną. Proces i usługi nadal działały, przytrzymanie oczu otwierało menu, Android nie miał zapisanego ANR. Nie potwierdzono całkowitego zawieszenia ani przyczyny każdej pominiętej wypowiedzi.

Zidentyfikowano wysokie obciążenie obliczeniami rozpoznawania twarzy: domyślne pule ONNX zajmowały wiele rdzeni, a przetwarzanie wyników tworzyło duże liczby obiektów Float. W starszym logu z 15:26 był też crash `Asking for inputs from a closed OrtSession`: zatrzymanie usługi zamykało sesję podczas pracy wątku analizy.

Zmiany:
- Dwa wątki obliczeń na sesję, jeden między operacjami, wyłączone aktywne oczekiwanie ONNX.
- Odczyt wyników przez FloatBuffer bez zagnieżdżonych tablic i list obiektów Float.
- Konwersja YUV do obrazu o szerokości maks. 640 z zachowaniem proporcji; aparat nadal pobiera dotychczasowe pole widzenia, próby analizy co 250 ms.
- Analiza w tle i odświeżanie profili co pięć sekund zamiast odszyfrowywania przy każdej klatce.
- Zakończenie kolejki analizy przed zamknięciem modelu, synchronizacja wywołań modelu i zamykania, obsługa spóźnionych callbacków kamery.
- Diagnostyka przez `dumpsys activity service`: stan nasłuchu bez tekstów rozmów i sekretów oraz licznik/czas klatek.

Weryfikacja: build offline i instalacja na A9; test 10 detekcji na syntetycznej klatce średnio 55 ms; próba jednoczesnej analizy i zamknięcia poprawna. Działająca usługa obserwacji raportowała 36 klatek i 93 ms ostatniej analizy. Próbka top: przed poprawką ok. 200% idle z 800% łącznej pojemności CPU, po poprawce 557% idle; to chwilowy pomiar, nie benchmark długotrwały. Nasłuch raportował recognizerReady=true, speakerReady=true, questionPending=false i brak aktywnej rejestracji głosu. W bieżącym procesie brak nowych AndroidRuntime/IskraPresence błędów.

Odpowiedź na prawdziwy głos użytkownika i długotrwała stabilność wymagają obserwacji podczas użytkowania. Nie należy utożsamiać gotowości dekodera z potwierdzeniem trafnego rozpoznania każdej wypowiedzi.
