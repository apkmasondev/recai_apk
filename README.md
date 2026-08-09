# RecAI - Prywatny Dyktafon AI na Androida

**RecAI** to nowoczesna, napisana od podstaw w Kotlinie i Jetpack Compose aplikacja mobilna na system Android, służąca do nagrywania dźwięku, transkrypcji mowy na tekst (Whisper) oraz automatycznego generowania ustrukturyzowanych podsumowań (GPT-3.5 Turbo lub GPT-4o — do wyboru w ustawieniach).

Głównym wyróżnikiem (USP) projektu jest **100% prywatności** i **architektura bezserwerowa**. Aplikacja nie posiada żadnego pośredniczącego serwera chmurowego ani bazy danych po stronie twórców – łączy się bezpośrednio z oficjalnymi serwerami OpenAI TLS z poziomu Twojego telefonu, wykorzystując Twój własny klucz API OpenAI.

---

## 🚀 Główne Funkcje Aplikacji

1. **Stabilne nagrywanie w tle**: Wykorzystanie systemu Android `Foreground Service` z wymaganym typem usługi `microphone` oraz powiadomieniem. Aplikacja nagrywa stabilnie nawet przy zablokowanym ekranie.
2. **Lokalny zapis**: Wszystkie pliki dźwiękowe są zapisywane lokalnie jako bezstratne pliki WAV (PCM 16kHz mono), a dane tekstowe, podsumowania i tagi trafiają do lokalnej bazy danych SQLite (Room DB).
3. **Bezpieczeństwo klucza API**: Klucz API OpenAI użytkownika jest szyfrowany algorytmem AES-256-GCM kluczem trzymanym w systemowym `AndroidKeyStore`. Materiał klucza nigdy nie opuszcza Keystore, a na urządzeniach z odpowiednim sprzętem operacje wykonuje TEE.
4. **Transkrypcja Whisper & Podsumowanie GPT**: Użytkownik płaci groszowe stawki bezpośrednio OpenAI za przetworzony czas (Whisper: ~$0.006/min; GPT: ułamki centa za podsumowanie). Wyniki są zapisywane trwale, by uniknąć ponownych kosztów.
5. **System Tagowania**: Możliwość organizowania nagrań przy pomocy kolorowych, w pełni konfigurowalnych tagów oraz natychmiastowe filtrowanie w bibliotece nagrań.
6. **Premium Cyberpunk Neon UI**: Luksusowa, ciemna szata graficzna z płynnymi animacjami (w tym pulsacja visualizera audio) i nowoczesnym stylem premium.
7. **Optymalizacja buildu release (R8/ProGuard)**: Wersja release jest minifikowana i obfuskowana przez R8, z regułami `keep` dla modeli DTO (Gson czyta je refleksyjnie) i warstwy prezentacji. Odczyt bazy i klucza API odbywa się poza wątkiem głównym.

> **Uwaga o wersjach ≤ 1.3**: audyt z sierpnia 2026 wykazał, że wcześniejsze buildy release były wadliwe — pusty `proguard-rules.pro` powodował, że R8 usuwał z APK warstwę sieciową i część ekranów, a plik `releases/RecAI_v1.3.apk` był w ogóle niepodpisany. Szczegóły i pełna lista poprawek: [CHANGELOG.md](CHANGELOG.md). Używaj wersji **1.5 lub nowszej**.

---

## 📂 Struktura Projektu

```
RecAI/
 ├── app/                      # Kod źródłowy aplikacji Android (Kotlin, Compose)
 │    ├── src/main/java/       # Logika w architekturze MVVM + Clean Architecture
 │    ├── src/main/res/        # Zasoby graficzne, motyw, teksty, ikony launcher
 │    ├── src/test/            # Testy jednostkowe (JVM)
 │    └── proguard-rules.pro   # Reguły R8 dla buildu release
 ├── releases/                 # Gotowe pliki APK kolejnych wydań
 ├── landing-page/             # Osobne repozytorium strony (wykluczone z tego repo)
 ├── CHANGELOG.md              # Rejestr zmian w projekcie Android
 └── README.md                 # Niniejszy dokument
```

---

## 🔐 Budowanie wersji release

Podpisywanie jest konfigurowane przez plik `keystore.properties` w katalogu głównym
projektu. Plik ten oraz sam keystore są w `.gitignore` — **nie trafiają do repozytorium**:

```properties
storeFile=recai-release.jks
storePassword=...
keyAlias=recai
keyPassword=...
```

```bash
./gradlew assembleRelease
```

Gotowy plik trafia do `app/build/outputs/apk/release/app-release.apk`. Przy braku
`keystore.properties` build kończy się powodzeniem, ale APK pozostaje niepodpisany.

> Utrata keystore'a uniemożliwia wydanie aktualizacji instalowalnej „na wierzch"
> istniejących instalacji. Zrób kopię zapasową.

---

## 🛠️ Jak uruchomić aplikację Android

1. Otwórz projekt w programie **Android Studio**.
2. Podłącz telefon z systemem Android (Min SDK 26 - Android 8.0) lub uruchom emulator.
3. Zbuduj i uruchom aplikację przy użyciu ikony *Run* (zielona strzałka).

---

## 📄 Licencja

Projekt dystrybuowany na licencji **MIT**. Szczegóły znajdują się w repozytorium.
