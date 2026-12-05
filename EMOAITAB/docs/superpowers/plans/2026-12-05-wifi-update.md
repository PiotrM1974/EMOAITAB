# Aktualizacje EMOAITAB w lokalnym Wi-Fi

Projekt na polecenie użytkownika: ukryte menu → Aktualizacja przez Wi-Fi → tablet pokazuje adres i jednorazowy kod. Inny komputer w tej samej sieci otwiera adres w przeglądarce, wpisuje kod i wysyła APK. Tablet sprawdza pakiet pl.emoaitab.app, ten sam certyfikat podpisu oraz brak obniżenia versionCode. Instalację zatwierdza użytkownik w Androidzie.

Bez nowych zależności: Kotlin ServerSocket, lokalny HTTP do transferu podpisanego APK, ContentProvider tylko do odczytu jednego zaakceptowanego pliku, natywny instalator. Odbiornik wyłącznie na interfejsie Wi-Fi, przez 10 minut lub do zamknięcia ekranu. Limit 5 złych kodów, 250 MiB APK, 16 KiB nagłówków, 150 s transferu. Host i Origin ograniczone do adresu tabletu. Nie udostępnia klucza OpenAI, obrazów ani danych aplikacji.

Realizacja: serwer i walidacja APK; ekran aktualizacji + provider; wejście przez ukryte menu; testy odrzucania i prawidłowego transferu w sieci; instrukcja podpisywania na innym komputerze i synchronizacja GitHub.
