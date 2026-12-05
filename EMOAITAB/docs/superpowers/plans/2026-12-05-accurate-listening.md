# Dokładniejszy odsłuch — plan wdrożenia

**Goal:** Redukcja szumu na A9 i transkrypcja OpenAI dla poleceń, z lokalnym czuwaniem i nauką głosu.

**Architecture:** Jeden AudioRecord mono 16 kHz obsługuje Vosk i bufor w RAM. Tylko jawnie otwarte okno po ISKRA lub podczas kontynuacji może oddać PCM do API. Granica słowa aktywującego pochodzi z lokalnych znaczników czasu Vosk; wcześniejsze próbki nigdy nie są wysyłane. NS/AEC są dołączone do sesji, bez obiecywania sprzętowego AGC, którego A9 nie udostępnił.

**Tech Stack:** Android AudioRecord, istniejący Vosk, HTTPS multipart OpenAI audio/transcriptions, bez nowych zależności.

- [x] CommandAudioBuffer: ograniczony bufor i bramka eksportu; testy idle, granicy wake, zakończenia i limitu.
- [x] IskraAudioInput: jedna sesja AudioRecord, kontrola efektów i poziomu bez logowania dźwięku, bezpieczne zamykanie.
- [x] OpenAiTranscription: polski język, WAV w pamięci, stały host TLS, limit i timeout; błędy nie wykonują polecenia z niepewnego tekstu.
- [x] IskraVoiceService: znaczniki wake, kontynuacja, lokalne stop i uczenie głosu bez uploadu; późne wyniki ignorowane.
- [x] Testy urządzenia i rzeczywista transkrypcja; instalacja zachowująca dane, dokumentacja oraz synchronizacja repo.

Użytkownik jawnie zatwierdził płatną transkrypcję dźwięku po ISKRA oraz w aktywnym 10-sekundowym oknie. Nie zatwierdza to wysyłania czuwania ani nauki głosu. Perfekcyjność rozpoznawania nie jest gwarantowana.
