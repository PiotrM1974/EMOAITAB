# Autostart ISKRY na tablecie

ISKRA obsługuje systemową rolę HOME. Gdy zostanie wybrana jako domyślny ekran główny, Android uruchamia MainActivity po starcie/odblokowaniu urządzenia. MainActivity uruchamia dotychczasowy lokalny nasłuch, jeżeli mikrofon ma już przyznaną zgodę. Nie uruchamiamy mikrofonu z BOOT_COMPLETED ani nie obchodzimy blokady ekranu.

Konfiguracja nowego tabletu: zainstaluj aktualizację APK z zachowaniem danych, otwórz ustawienia ISKRY i wybierz „Autostart / wybór ekranu głównego”, następnie EMOAITAB. Można to też ustawić przez Ustawienia Androida > Aplikacje > Aplikacje domyślne > Ekran główny. Aktualizacja przez Wi-Fi zachowuje tę rolę; samo pobranie APK nie wybiera jej na nowym urządzeniu.

Na obecnym Galaxy Tab A9 poprzedni ekran główny to com.sec.android.app.launcher/.activities.LauncherActivity. Przywracanie: wybierz One UI Home w systemowym wyborze ekranu głównego. Nie usunięto launchera Samsunga ani aplikacji użytkownika.

Dla Codex przez autoryzowany ADB:
- odczyt: cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
- ustawienie: cmd package set-home-activity pl.emoaitab.app/.MainActivity
- po restarcie sprawdź sys.boot_completed, aktywną MainActivity i IskraVoiceService, nie uruchamiaj MainActivity ręcznie przed oceną autostartu.

Źródło mechanizmu: https://developer.android.com/reference/android/content/Intent#CATEGORY_HOME

Weryfikacja 2026-12-05: po ustawieniu HOME wykonano rzeczywisty restart. Tablet zatrzymał się na ekranie blokady. Użytkownik odblokował urządzenie i potwierdził: „ISKRA uruchomiła się sama”. To potwierdza autostart ekranu po odblokowaniu; nie obiecywać pracy przed pierwszym odblokowaniem po restarcie.
Odczyt ADB po odblokowaniu dodatkowo potwierdził aktywną pl.emoaitab.app/.MainActivity oraz IskraVoiceService z isForeground=true. Nie wykonano ręcznego am start po restarcie.
