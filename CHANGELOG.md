# Changelog

Wszystkie znaczące zmiany w tym projekcie będą udokumentowane w tym pliku.

## [1.5] - 2026-08-09

Domknięcie długu technologicznego zgłoszonego jako „znane ograniczenia" w 1.4.
Aplikacja nie była jeszcze dystrybuowana (jedyne pliki w `releases/` były
niesprawne), więc obie zaległości dało się usunąć u źródła zamiast je obchodzić.

### Changed — szyfrowanie klucza API

- Zastąpiono `androidx.security:security-crypto` (wersja `1.1.0-alpha06`,
  biblioteka wycofywana przez Google) własną implementacją opartą wprost
  o **AndroidKeyStore**: AES-256-GCM, losowy 96-bitowy IV na każdy zapis,
  128-bitowy tag uwierzytelniający. Materiał klucza nigdy nie opuszcza
  Keystore, a na wspieranym sprzęcie operacje wykonuje TEE.
- Szyfrowany jest **wyłącznie klucz API**. Język, model AI i flaga biometrii
  to zwykłe preferencje — ich szyfrowanie nic nie wnosiło, a wymuszało
  trzymanie całego pliku w `EncryptedSharedPreferences`.
- Uszkodzony lub nieodszyfrowywalny wpis (np. po unieważnieniu klucza Keystore)
  jest teraz po prostu kasowany i zwracany jako `null`, zamiast rzucać wyjątkiem
  przy każdym odczycie.
- Gdy Keystore zawiedzie przy zapisie, klucz **nie jest** zapisywany otwartym
  tekstem — wpis zostaje usunięty.
- Plik preferencji zmienił nazwę z `secret_shared_prefs` na `recai_settings`;
  reguły kopii zapasowej zaktualizowane.
- Efekt uboczny: usunięcie tranzytywnej zależności Tink zmniejszyło APK
  o **439 KB** (3 086 737 → 2 647 665 bajtów).

### Changed — schemat bazy danych

- **Zresetowano wersję Room z 6 do 1.** Migracje istniały dopiero od wersji 3
  w górę, więc aktualizacja z 1 lub 2 kończyła się `IllegalStateException`
  i awarią przy starcie. Zamiast dopisywać migracje do schematu, którego nikt
  nie używa, historia została zwinięta do czystego stanu początkowego.
- Domyślna paleta 11 tagów była wstawiana w migracji 5→6, więc **czysta
  instalacja dostawała pustą tabelę tagów**, mimo że interfejs zakładał
  istnienie predefiniowanych kategorii. Teraz wstawia je `RoomDatabase.Callback`
  przy tworzeniu bazy.
- Włączono eksport schematu do `app/schemas` — każda kolejna zmiana wymaga już
  prawdziwej migracji.
- `fallbackToDestructiveMigration(dropAllTables = true)` zabezpiecza urządzenia
  deweloperskie ze starym schematem.

### Changed — warstwa dostępu do danych

- Wszystkie metody DAO poza zwracającymi `Flow` są teraz `suspend`. Wcześniej
  były zwykłymi funkcjami blokującymi — Room rzuca wtedy `IllegalStateException`
  przy wywołaniu z wątku głównego, a poprawność zależała od tego, czy każde
  miejsce wywołania pamiętało o `withContext(Dispatchers.IO)`. Room wykonuje
  wersje `suspend` na własnym executorze zapytań, więc zbędne opakowania
  zostały usunięte z ViewModeli.

### Changed — zależności

- Room `2.6.1` → `2.8.4`. Wersja 2.6.1 nie współpracuje z KSP2 na Kotlinie 2.0 —
  `suspend` zwracające `Unit` wywracały procesor adnotacji błędem
  `IllegalStateException: unexpected jvm signature V`.
- Media3 (ExoPlayer) `1.5.1` → `1.11.0` — sześć wersji minor zaległości.
- Navigation Compose `2.8.5` → `2.9.8`.
- Usunięto `androidx.security:security-crypto`.
- Zastąpiono przestarzałe API: `TabRow` → `PrimaryTabRow`,
  `LocalClipboardManager` → `LocalClipboard`, jawny cel adnotacji
  `@param:ApplicationContext`.
- **Build kompiluje się bez żadnego ostrzeżenia z kodu projektu.**

### Nie zaktualizowano (wymaga osobnej decyzji)

`androidx.core` 1.19.0, `androidx.lifecycle` 2.11.0 i `androidx.hilt` 1.4.0
wymagają `compileSdk 37` oraz AGP 9.1.0+. To zmiana platformy budowania,
nie biblioteki — zostawiona jako świadoma decyzja na osobno.

## [1.4] - 2026-08-09

Wydanie w całości poświęcone audytowi kodu. Nie dodano nowych funkcji — naprawiono
błędy funkcji istniejących.

### Krytyczne

- **Build release nie zawierał znacznej części aplikacji.** Plik `proguard-rules.pro`
  był pusty, mimo że `isMinifyEnabled = true`. R8 w trybie *full mode* usuwał kod
  uznany za nieosiągalny i obfuskował nazwy pól DTO, które Gson odczytuje
  refleksyjnie. Analiza puli stringów `classes.dex` wydanego APK wykazała brak
  `whisper-1`, `v1/audio/transcriptions`, `Bearer `, `audio/wav`, pól `messages`
  i `choices` oraz wszystkich napisów z ekranów biblioteki, szczegółów i tagów.
  `OpenAiRepository` figurował w `mapping.txt` jako `R8$$REMOVED$$CLASS$$529`.
  W praktyce wydany build nie potrafił wykonać transkrypcji ani podsumowania.
  Po dodaniu reguł pula stringów wzrosła z 15 318 do 27 445.
- **`releases/RecAI_v1.3.apk` był niepodpisany** — to bajt w bajt
  `app-release-unsigned.apk` po zmianie nazwy. `apksigner` odrzucał go
  komunikatem *„Missing META-INF/MANIFEST.MF"*; pliku nie dało się zainstalować
  na żadnym urządzeniu. `RecAI_v1.2.apk` był z kolei podpisany kluczem debugowym
  Androida (`CN=Android Debug`). Dodano `signingConfig` czytany z
  `keystore.properties` (plik i keystore poza repozytorium).

### Bezpieczeństwo

- Manifest nie odwoływał się do `backup_rules.xml` ani `data_extraction_rules.xml` —
  oba pliki były osierocone, a `allowBackup="true"` oznaczał backup wszystkiego.
  Zaszyfrowany klucz API trafiał do chmury bez klucza z Keystore, więc po
  przywróceniu na nowym urządzeniu każdy odczyt kończył się `AEADBadTagException`
  i pętlą awarii przy starcie. Reguły wykluczają teraz klucz, bazę i nagrania.
- Blokadę biometryczną dało się całkowicie ominąć: gdy `canAuthenticate()` zwracało
  wartość inną niż `BIOMETRIC_SUCCESS`, aplikacja wpuszczała użytkownika bez
  weryfikacji. Wystarczyło włączyć blokadę, a potem usunąć odcisk w ustawieniach
  systemu.
- Jedna nietrafiona próba odcisku (`onAuthenticationFailed`) trwale blokowała
  dostęp bez możliwości ponowienia. Dodano fallback do PIN-u/wzoru/hasła.
- `HttpLoggingInterceptor` na poziomie `BODY` wypisywał do logcata pełną
  transkrypcję i treść podsumowania. Interceptor jest teraz tworzony wyłącznie
  w buildach debug i na poziomie `BASIC`.
- Pole klucza API nie wyłączało autokorekty — klawiatura zapisywała klucz
  w słowniku użytkownika. Dodano też podgląd wpisywanej wartości.
- Powiadomienie usługi nagrywania ustawione jako `VISIBILITY_PRIVATE`.
- Wymuszony `ConnectionSpec.MODERN_TLS`.

### Stabilność i współbieżność

- `AudioRecorder.stopRecording()` anulował korutynę i natychmiast wywoływał
  `release()`, podczas gdy wątek zapisu wisiał w blokującym `AudioRecord.read()` —
  use-after-release na obiekcie natywnym.
- Nagłówek WAV był poprawiany przez `RandomAccessFile` wewnątrz bloku
  `FileOutputStream.use`, czyli na drugim otwartym uchwycie do tego samego pliku.
- `getMinBufferSize()` może zwrócić -1/-2; brak sprawdzenia dawał
  `NegativeArraySizeException` już przy inicjalizacji klasy.
- Wyjątek w trakcie zapisu zostawiał flagę nagrywania w stanie `true` na zawsze,
  blokując kolejne nagrania aż do restartu procesu.
- Zatrzymanie tuż po starcie mogło wyprzedzić asynchroniczny zapis do bazy, przez
  co nagranie na stałe zostawało w statusie `RECORDING` z długością 0.
- `onStartCommand` z nieznaną akcją nie wywoływał `startForeground()`, co przy
  restarcie usługi kończyło się `ForegroundServiceDidNotStartInTimeException`.
- Dodano jawny `FOREGROUND_SERVICE_TYPE_MICROPHONE` (wymagany od API 34).
- `AUDIOFOCUS_LOSS_TRANSIENT` i `CAN_DUCK` przerywały nagranie — zwykłe
  powiadomienie systemowe kasowało długie nagrywanie.
- `catch (Exception)` w warstwie sieciowej połykał `CancellationException`,
  przez co anulowane żądanie zostawiało UI w stanie „przetwarzanie" na zawsze.
- Długość nagrania liczona z faktycznych próbek PCM zamiast z zegara ściennego.

### Utrata danych i błędy logiczne

- Transkrypcja trafiała do bazy dopiero razem z podsumowaniem, więc błąd zapytania
  GPT kasował opłacony wynik Whisper. Zapis jest teraz dwuetapowy, doszło też
  ponowienie samego podsumowania.
- Usunięcie nagrania i tagu było natychmiastowe po jednym dotknięciu, bez
  potwierdzenia i bez cofnięcia. Dodano dialogi potwierdzenia.
- Suwak postępu na dowolnym kafelku przewijał aktualnie odtwarzane, zupełnie inne
  nagranie.
- Zmiana nazwy tagu aktualizowała tylko tabelę `tags`, więc nagrania traciły
  przypisanie i kolor.
- `Color.parseColor` był wołany bez zabezpieczenia w czterech miejscach — jeden
  uszkodzony wpis w tabeli `tags` wywracał całą kompozycję ekranu.
- Odmowa `POST_NOTIFICATIONS` całkowicie blokowała nagrywanie, mimo że to
  uprawnienie nie jest wymagane do działania usługi pierwszoplanowej.
- Trwała odmowa `RECORD_AUDIO` nie dawała żadnej ścieżki wyjścia.
- Nieprawidłowy klucz API i duplikat tagu były odrzucane bez żadnego komunikatu.
- Błąd podsumowania nie był w ogóle pokazywany, gdy transkrypcja już istniała.
- Filtr tagów porównywał się z zaszytym napisem „Wszystkie".
- `file_paths.xml` wskazywał `external-files-path`, a nagrania leżą w `filesDir`.

### Wydajność i UX

- `themes.xml` dziedziczył po `Theme.Material.Light` — białe mrugnięcie przy
  każdym zimnym starcie mimo ciemnego motywu Compose.
- `EncryptedSharedPreferences` inicjalizowało `MasterKey` w konstruktorze
  `@Singleton`, a `SettingsViewModel` czytał preferencje w inicjalizatorach pól —
  odszyfrowanie przez Keystore odbywało się na wątku głównym.
- Timeouty 30 s były za krótkie dla uploadu kilkunastu megabajtów; podniesione do
  180 s. Dodano kontrolę limitu 25 MB przed wysyłką.
- Błędy sieciowe raportowane były jako sama nazwa klasy wyjątku. Teraz 401/413/429,
  5xx, timeout i brak sieci mają osobne komunikaty.
- Odtwarzanie leciało dalej po opuszczeniu ekranu biblioteki.
- Usunięto zaszyte kolory (`0xFF121212`, `0xFF1E1E1E`, `Color.White`, `Color.Gray`)
  odstające od motywu Cyberpunk Neon; podniesiono kontrast tekstu drugorzędnego.
- Włączono `isShrinkResources`.

### Dostępność

- Przycisk nagrywania nie miał żadnego opisu dla czytnika ekranu (był tylko
  rysowanym kółkiem), a pauza była tekstem `"||"`.
- Wiersze wyboru języka i modelu były klikalne wyłącznie w obszarze samego kółka.
- Cele dotyku podniesione do 48 dp.
- Licznik czasu nagrywania ogłaszany jako `liveRegion`.
- Zaznaczenie koloru tagu robione półprzezroczystą bielą było niewidoczne na
  jasnych próbkach — zastąpione obramowaniem i ikoną.

### Dług technologiczny

- Usunięto `MainScreenTest`, który odwoływał się do nieistniejącego
  `MainScreen(FAKE_DATA)` — źródło `androidTest` w ogóle się nie kompilowało.
- Dodano pierwsze testy jednostkowe (11 testów: nagłówek WAV, parsowanie tagów).
- Wszystkie napisy interfejsu przeniesione z kodu Kotlin do `res/values/strings.xml`.
- Usunięto nieużywany plugin `kotlin.plugin.serialization` (projekt używa Gson).
- Wydzielono wspólne `parseTagColor`/`splitTags`/`tagColorFor` zamiast
  pięciokrotnie powielonej logiki.
- Uzupełniono typografię — wcześniej nadpisany był wyłącznie `bodyLarge`.

### Znane ograniczenia

- Brak migracji Room 1→2 i 2→3 (baza jest w wersji 6, migracje zaczynają się od 3).
  Użytkownicy bardzo starych wersji nadal doświadczą awarii przy aktualizacji.
- `androidx.security:security-crypto` pozostaje w wersji `1.1.0-alpha06`;
  biblioteka jest oznaczona przez Google jako wycofywana i wymaga osobnej decyzji
  o migracji.
- APK v1.4 jest podpisany **nowym** kluczem. Instalacja „na wierzch" wersji 1.2
  (klucz debugowy) nie zadziała — trzeba odinstalować starą wersję.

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
