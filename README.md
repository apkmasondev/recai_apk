# RecAI - Prywatny Dyktafon AI na Androida

**RecAI** to nowoczesna, napisana od podstaw w Kotlinie i Jetpack Compose aplikacja mobilna na system Android, służąca do nagrywania dźwięku, transkrypcji mowy na tekst (Whisper) oraz automatycznego generowania ustrukturyzowanych podsumowań (GPT-4o mini).

Głównym wyróżnikiem (USP) projektu jest **100% prywatności** i **architektura bezserwerowa**. Aplikacja nie posiada żadnego pośredniczącego serwera chmurowego ani bazy danych po stronie twórców – łączy się bezpośrednio z oficjalnymi serwerami OpenAI TLS z poziomu Twojego telefonu, wykorzystując Twój własny klucz API OpenAI.

---

## 🚀 Główne Funkcje Aplikacji

1. **Stabilne nagrywanie w tle**: Wykorzystanie systemu Android `Foreground Service` z wymaganym typem usługi `microphone` oraz powiadomieniem. Aplikacja nagrywa stabilnie nawet przy zablokowanym ekranie.
2. **Lokalny zapis**: Wszystkie pliki dźwiękowe są zapisywane lokalnie jako bezstratne pliki WAV (PCM 16kHz mono), a dane tekstowe, podsumowania i tagi trafiają do lokalnej bazy danych SQLite (Room DB).
3. **Bezpieczeństwo klucza API**: Klucz API OpenAI użytkownika jest bezpiecznie przechowywany i szyfrowany przy użyciu biblioteki `androidx.security:security-crypto` w sprzętowym module Keystore urządzenia (`EncryptedSharedPreferences`).
4. **Transkrypcja Whisper & Podsumowanie GPT**: Użytkownik płaci groszowe stawki bezpośrednio OpenAI za przetworzony czas (Whisper: ~$0.006/min; GPT: ułamki centa za podsumowanie). Wyniki są zapisywane trwale, by uniknąć ponownych kosztów.
5. **System Tagowania**: Możliwość organizowania nagrań przy pomocy kolorowych, w pełni konfigurowalnych tagów oraz natychmiastowe filtrowanie w bibliotece nagrań.
6. **Premium Cyberpunk Neon UI**: Luksusowa, ciemna szata graficzna z płynnymi animacjami (w tym pulsacja visualizera audio) i nowoczesnym stylem premium.
7. **Wysoka Wydajność i Bezpieczeństwo (R8/ProGuard)**: Aplikacja jest zoptymalizowana pod kątem braku memory leaków, posiada w pełni asynchroniczne i bezpieczne dla głównego wątku przetwarzanie bazy danych i kluczy, a wersja release jest rygorystycznie obfuskowana (R8).

---

## 📂 Struktura Projektu

```
RecAI/
 ├── app/                      # Kod źródłowy aplikacji Android (Kotlin, Compose)
 │    ├── src/main/java/       # Logika w architekturze MVVM + Clean Architecture
 │    └── src/main/res/        # Zasoby graficzne, motyw, ikony launcher
 ├── landing-page/             # Folder zawierający dedykowany Landing Page projektu
 ├── CHANGELOG.md              # Rejestr zmian w projekcie Android
 ├── plan-aplikacji-ai-voice-recorder.md # Brief techniczny i etapy rozwoju
 └── README.md                 # Niniejszy dokument
```

---

## 🛠️ Jak uruchomić aplikację Android

1. Otwórz projekt w programie **Android Studio**.
2. Podłącz telefon z systemem Android (Min SDK 26 - Android 8.0) lub uruchom emulator.
3. Zbuduj i uruchom aplikację przy użyciu ikony *Run* (zielona strzałka).

---

## 📄 Licencja

Projekt dystrybuowany na licencji **MIT**. Szczegóły znajdują się w repozytorium.
