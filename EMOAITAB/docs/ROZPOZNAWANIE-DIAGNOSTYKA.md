# Diagnostyka rozpoznawania — 2026-12-05

Na tablecie sprawdzono wskazany profil przez debug profile_presence: oba zaszyfrowane wzorce istnieją i można je odczytać lokalnie. Baza biometryczna ani wzorce nie zostały pobrane na komputer. Próba wykonania kopii bazy została zablokowana przez kontrolę bezpieczeństwa; zastosowano bezpieczniejszy odczyt metadanych w aplikacji.

Ustawienia Androida: CAMERA i RECORD_AUDIO przyznane, mikrofon niewyciszony, sesja audio silenced=false, low_power=0, aplikacja aktywna i niesuspendowana. W obserwowanej rozmowie kamera analizowała klatki i potwierdzała znajomą twarz po około 1,3–1,6 s. To nie jest problem nieuruchomionego modelu.

Dodano do dump IskraVoiceService metadane ostatniej próbki i próbki przekazanej z pytaniem: liczba klatek, liczba profili, podobieństwo i wynik dopasowania. Brak nagrania, transkrypcji i wektorów w diagnostyce. Próbka kontrolna była wystarczająco długa, ale nie osiągnęła progu dopasowania głosu; inna próbka była za krótka. Nie obniżono progu, nie zmieniono wzorca ani nie uruchomiono ponownej nauki bez zgody.

DoorPresenceService.dump pokazuje aktualny rozpoznany profil twarzy. AI otrzymuje teraz osobny wynik lokalnego rozpoznania widocznej twarzy. Nie wolno zastępować nim identyfikacji rozmówcy po głosie ani autoryzacji wiadomości. Pytanie o twarz nie powinno skutkować zaprzeczeniem rozpoznania kamery wyłącznie dlatego, że głos pozostaje nierozpoznany.

Weryfikacja: kompilacja APK i 35 testów Node przeszły. Praktyczne potwierdzenie poprawionej odpowiedzi oraz rozpoznawanie głosu po ewentualnej ponownej nauce wymagają udziału użytkownika.

Dodatkowy odczyt na tablecie potwierdził faceRecognized=true i zgodność widocznego profilu z oczekiwanym domownikiem. Nie publikujemy danych biometrycznych ani wyników podobieństwa konkretnych profili.
