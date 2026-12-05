# Modele offline EMOAITAB

Przed budową APK uruchom `powershell -ExecutionPolicy Bypass -File android/fetch-models.ps1`. Skrypt pobiera lub sprawdza pliki w `android/models/`; katalog jest wykluczony z Git, a SHA-256 jest weryfikowany przed użyciem.

| Plik | Przeznaczenie | Źródło i licencja | SHA-256 |
|---|---|---|---|
| `vosk-model-small-pl-0.22.zip` | Lokalny polski ASR i słowo aktywujące ISKRA | [Vosk models](https://alphacephei.com/vosk/models), Apache 2.0 | `c4cd16498ea544f446f9e9a55cbd602b71cfe5a2b6f2b0834d81e1b6fce15f0d` |
| `face_detection_yunet_2023mar.onnx` | Lokalna detekcja twarzy | [OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet), Apache 2.0 | `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4` |
| `face_recognition_sface_2021dec.onnx` | Lokalny embedding twarzy | [OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models/face_recognition_sface), Apache 2.0 | `0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79` |

OpenCV Zoo publikuje kod i modele na licencji Apache 2.0; w przypadku SFace pozostaje pytanie otwarte o pochodzenie danych treningowych. Użycie identyfikacji wymaga świadomego dodania profili domowników i nie wysyła klatek obecności do OpenAI.

