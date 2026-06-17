# Changelog

Wszystkie znaczące zmiany w tym projekcie będą udokumentowane w tym pliku.

## [1.3] - 2026-06-17

### Faza 1: MVP - Rdzeń nagrywania
- Implementacja lokalnej bazy danych Room z encją `RecordingEntity`.
- Stworzenie `RecordingForegroundService` pozwalającego na ciągłe nagrywanie w tle i przy zablokowanym ekranie.
- Rejestrowanie surowego audio w formacie `.wav` przez `AudioRecord`.
- Ekran nagrywania (`RecordingScreen`) w Jetpack Compose z pulsacją amplitudy w czasie rzeczywistym.

### Faza 2: Biblioteka Nagrań i Odtwarzacz
- Dodanie `LibraryScreen` z widokiem listy wszystkich zapisanych nagrań.
- Zintegrowanie `ExoPlayer` do wygodnego odsłuchu nagrań z płynnym paskiem postępu na każdym kafelku.
- *(Pivot: Porzucenie pierwotnie planowanej natywnej, powolnej transkrypcji C++ `Whisper.cpp` na rzecz rozwiązań sieciowych).*

### Faza 3: Integracja z OpenAI API (Transkrypcja i AI)
- Osobny, bezpieczny ekran `SettingsScreen` do wpisywania i trzymania własnego klucza API użytkownika.
- Wdrożenie kryptografii: klucz chroniony przez sprzętowy Keystore (`EncryptedSharedPreferences`).
- Pełna asynchroniczna komunikacja TLS z `api.openai.com/v1` dla generowania transkrypcji audio (Whisper-1) oraz zwięzłych podsumowań (GPT).
- Odporność na problemy formatów: Wymuszenie sztywnego przesyłania `audio.wav` w nagłówkach HTTP OpenAI API, omijające problemy po stronie serwerów.
- Kopiowanie gotowych notatek bezpośrednio do schowka systemowego.

### Faza 4: "Premium" Redesign (Dark Mode)
- Wdrożenie zaawansowanego trybu nocnego (Deep Dark Mode / Glassmorphism) ze stylowymi, neonowymi i cyjanowymi akcentami.
- Nieskończona animacja oscylacyjna (Infinite Transition) pulsująca w trakcie nagrywania audio.

### Faza 5: Bezpieczeństwo i Wydajność (Poprawki po Audycie)
- **Bezpieczeństwo**: Włączono R8/ProGuard (`isMinifyEnabled = true`), zabezpieczono bazę danych przed SQL injection i wyłączono logowanie ciała HTTP w buildach `release` (zapobiegając wyciekowi kluczy i transkrypcji w `logcat`).
- **Stabilność**: Usunięto destrukturalną migrację (zapobiega utracie danych), zabezpieczono przepływ `isTranscribing` przed nieskończonym oczekiwaniem i dodano walidację wpisywanego klucza API (`sk-`).
- **Pamięć i Wydajność**: Zlikwidowano memory leak wyciekających `CoroutineScope` w serwisie audio, poprawiono niezamykane deskryptory plików (przez użycie `.use {}`), i odblokowano UI jank z optymalizacją asynchronicznego wczytywania preferencji szyfrowanych i alokacji DateFormatterów na ekranie listy.
- **Czystość**: Wyczyszczono osierocone klasy z szablonów (DataRepository, MainScreenViewModel) dla czystszego repozytorium.
- Płynne, materialne przejścia pomiędzy ekranami.

### Faza 5 i 6: Trwałe Dane i Refaktor Architektury
- Zaktualizowanie Room by na stałe trzymał uzyskane od AI teksty (odcięcie kosztownych ponownych wywołań API przy ponownym otwarciu notatki).
- Pełen audyt bezpieczeństwa pamięci i cyklu życia:
  - Usunięcie globalnych CoroutineScope na rzecz powiązanych z życiem Usługi.
  - Zapobieganie podwójnym rezerwacjom sprzętu (AudioRecord `@Synchronized`).
  - Czyszczenie niedokończonych, "śmieciowych" plików WAV po ewentualnych błędach.

### Faza 7: System Tagowania
- Implementacja zarządzania kolorowymi tagami dla poszczególnych notatek (bezpośrednio na karcie nagrania).
- Zastosowanie dynamicznej palety 11 kolorów za pomocą `FilterChips` Jetpack Compose.
- Interaktywny pasek u góry "Moich Nagrań" pozwalający sortować bibliotekę według wybranych tagów.

### Faza 8: Baza Danych Tagów i Ekran Zarządzania
- Przeniesienie tagów z pliku statycznego do bazy danych Room (`TagEntity`, `TagDao`).
- Stworzenie nowego ekranu `TagsSettingsScreen` pozwalającego na globalne zarządzanie swoimi tagami (dodawanie/usuwanie).

### Faza 9: Poprawa UI/UX i Lepsze Promptowanie AI
- Umożliwienie swobodnej edycji już istniejących tagów (zmiana nazwy i przypisanego koloru) poprzez nowy dialog.
- Przebudowa inżynierii promptu (Prompt Engineering) w celu uzyskania znacznie czytelniejszych podsumowań (tytuł, punktowanie, wyciąganie akcji do wykonania).
- Gruntowny redesign ekranu szczegółów notatki głosowej poprzez wdrożenie eleganckich Zakładek (Tabs), rozdzielając Podsumowanie od Surowej Transkrypcji.
### Faza 10: Szlify UX, Personalizacja i Bezpieczeństwo
- Całkowity redesign ekranu Ustawień (`SettingsScreen`) poprzez przejście na czytelny i nowoczesny układ kart.
- Zaimplementowanie przełącznika (Toggle) z użyciem systemowego `BiometricPrompt` pozwalającego na wymaganie odcisku palca/FaceID przed załadowaniem aplikacji.
- Dodanie funkcjonalności udostępniania (Share/Eksport) dla transkrypcji i podsumowania.
- Zastosowanie dynamicznych parametrów języka oraz wybranego modelu w zapytaniach do API OpenAI (wybór pomiędzy szybkim `GPT-3.5` a mądrzejszym `GPT-4o`).
- Drobne usprawnienia czytelności UI (padding pod listą z FAB, zabezpieczenie nazw zakładek przed łamaniem wiersza).

### Faza 11: Audyt Bezpieczeństwa, Stabilności i Wydajności
- Zabezpieczenie zasobów sprzętowych: Dodano gwarantowane zwalnianie mikrofonu (`audioRecorder.stopRecording()`) podczas awaryjnego zabicia `RecordingForegroundService`, aby uniknąć systemowych wycieków sprzętowych.
- Optymalizacja użycia baterii: Przeniesienie cyklu życia animacji pulsowania do bloku aktywnego nagrywania, zapobiegające pustym rekompozycjom Compose'a w tle.
- Audyt użycia `EncryptedSharedPreferences`: Potwierdzono poprawne użycie protokołu AES256_GCM dla bezpiecznego magazynowania klucza OpenAI API.
