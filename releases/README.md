# Wydania RecAI

Konwencja nazewnictwa: `RecAI_v<wersja>.apk`

| Plik | Podpis | Status |
|---|---|---|
| `RecAI_v1.5.apk` | v2 + v3, RSA 4096 | ✅ aktualne wydanie |

## Instalacja

1. Pobierz `RecAI_v1.5.apk` na telefon z Androidem 8.0 (API 26) lub nowszym.
2. Zezwól przeglądarce na instalowanie aplikacji z nieznanych źródeł.
3. Otwórz pobrany plik i potwierdź instalację.

Weryfikacja podpisu przed instalacją (opcjonalna):

```bash
apksigner verify --print-certs RecAI_v1.5.apk
```

Oczekiwany odcisk certyfikatu SHA-256:

```
653f0b69c0cf9db94496b7201c326fefffa96c062a844f872de554c70897c74c
```

## Wersje wycofane

Pliki `RecAI_v1.2.apk`, `RecAI_v1.3.apk` i `RecAI_v1.4.apk` zostały usunięte
z tego katalogu podczas audytu z 9 sierpnia 2026:

- **v1.3** — plik był w rzeczywistości niepodpisanym wynikiem builda
  (`app-release-unsigned.apk` po zmianie nazwy). `apksigner` odrzucał go
  komunikatem *„Missing META-INF/MANIFEST.MF"*; **nie dało się go zainstalować
  na żadnym urządzeniu**. Dodatkowo, z powodu pustego `proguard-rules.pro`,
  R8 usunął z niego całą warstwę sieciową — nawet po podpisaniu nie potrafiłby
  wykonać transkrypcji.
- **v1.2** — podpisany kluczem debugowym Androida (`CN=Android Debug`),
  co nie nadaje się do dystrybucji.
- **v1.4** — pierwsze poprawnie podpisane wydanie, zastąpione przez 1.5 w ramach
  tego samego audytu (wymiana wycofanej biblioteki szyfrującej i reset schematu
  bazy). Podpisane tym samym kluczem co 1.5, więc aktualizacja „na wierzch"
  działa normalnie.

Wszystkie te pliki pozostają dostępne w historii repozytorium.
Szczegóły w [CHANGELOG.md](../CHANGELOG.md).

## Uwaga o aktualizacji

Wersje 1.4 i 1.5 są podpisane tym samym kluczem wydawniczym, więc aktualizacja
z 1.4 na 1.5 przebiega normalnie. Uwaga: 1.5 resetuje schemat bazy i zmienia
sposób przechowywania klucza API, więc po aktualizacji trzeba **wpisać klucz
OpenAI ponownie**, a wcześniejsze nagrania zostaną usunięte.

Instalacja „na wierzch" wersji **1.2** nie zadziała (inny klucz podpisu) —
najpierw odinstaluj starą aplikację.
