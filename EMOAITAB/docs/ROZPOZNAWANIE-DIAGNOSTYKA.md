# Diagnostyka rozpoznawania — 2026-12-05

Na tablecie sprawdzono wskazany profil przez debug profile_presence: oba zaszyfrowane wzorce istnieją i można je odczytać lokalnie. Baza biometryczna ani wzorce nie zostały pobrane na komputer. Próba wykonania kopii bazy została zablokowana przez kontrolę bezpieczeństwa; zastosowano bezpieczniejszy odczyt metadanych w aplikacji.

Ustawienia Androida: CAMERA i RECORD_AUDIO przyznane, mikrofon niewyciszony, sesja audio silenced=false, low_power=0, aplikacja aktywna i niesuspendowana. W obserwowanej rozmowie kamera analizowała klatki i potwierdzała znajomą twarz po około 1,3–1,6 s. To nie jest problem nieuruchomionego modelu.

Dodano do dump IskraVoiceService metadane ostatniej próbki i próbki przekazanej z pytaniem: liczba klatek, liczba profili, podobieństwo i wynik dopasowania. Brak nagrania, transkrypcji i wektorów w diagnostyce. Próbka kontrolna była wystarczająco długa, ale nie osiągnęła progu dopasowania głosu; inna próbka była za krótka. Nie obniżono progu, nie zmieniono wzorca ani nie uruchomiono ponownej nauki bez zgody.

DoorPresenceService.dump pokazuje aktualny rozpoznany profil twarzy. AI otrzymuje teraz osobny wynik lokalnego rozpoznania widocznej twarzy. Nie wolno zastępować nim identyfikacji rozmówcy po głosie ani autoryzacji wiadomości. Pytanie o twarz nie powinno skutkować zaprzeczeniem rozpoznania kamery wyłącznie dlatego, że głos pozostaje nierozpoznany.

Weryfikacja: kompilacja APK i 35 testów Node przeszły. Praktyczne potwierdzenie poprawionej odpowiedzi oraz rozpoznawanie głosu po ewentualnej ponownej nauce wymagają udziału użytkownika.

Dodatkowy odczyt na tablecie potwierdził faceRecognized=true i zgodność widocznego profilu z oczekiwanym domownikiem. Nie publikujemy danych biometrycznych ani wyników podobieństwa konkretnych profili.

## Pytanie o tożsamość i krótkie próbki

Dodano lokalne rozróżnienie „kim jestem” (tożsamość rozmówcy) od „kim jesteś” (przedstawienie ISKRY). Odpowiedź korzysta z VoiceIdentity i oddzielnie z rozpoznania widocznej twarzy. Przy zbyt krótkiej próbce prosi o dłuższe zdanie, bez sugerowania utraty wzorca ani przedstawiania ISKRY. Nie zachowuje tożsamości poprzedniego mówcy jako zamiennika brakującego rozpoznania.

Diagnostyka mierzy podobieństwo także krótkich próbek, ale nie obniża dotychczasowego progu długości ani podobieństwa. W dwóch kolejnych dłuższych próbach głos został dopasowany; użytkownik potwierdził poprawną odpowiedź w obu przypadkach. LocalCommandPolicyTest i 35 testów Node przeszły. Test instrumentation local_commands nie zakończył się w bieżącym trybie HOME i został przerwany; nie przedstawiać go jako udanej weryfikacji urządzenia. Po przerwaniu przywrócono aplikację i przeprowadzono powyższe rzeczywiste rozmowy.

## Zmiana progu na polecenie użytkownika

Na wyraźne polecenie użytkownika próg podobieństwa głosu zmieniono z 0,78 na 0,70. Przewaga nad drugim profilem pozostaje 0,12, a minimalna długość próbki 150 klatek. Nie zmieniano zapisanych wzorców. VoiceMatchPolicyTest obejmuje akceptację granicy 0,70 oraz wyniku 0,761, odrzucenie 0,699 i niejednoznacznego dopasowania. Przeszło 10 sprawdzeń tej polityki oraz 35 testów Node. Niższy próg zwiększa tolerancję i może zwiększać liczbę błędnych akceptacji; nie jest to potwierdzenie skuteczności dla wszystkich domowników ani bardzo krótkich wypowiedzi.
