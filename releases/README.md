# Wydania RecAI

Konwencja nazewnictwa: `RecAI_v<wersja>.apk`

| Plik | Podpis | Status |
|---|---|---|
| `RecAI_v1.4.apk` | v2 + v3, RSA 4096 | ✅ aktualne wydanie |

## Instalacja

1. Pobierz `RecAI_v1.4.apk` na telefon z Androidem 8.0 (API 26) lub nowszym.
2. Zezwól przeglądarce na instalowanie aplikacji z nieznanych źródeł.
3. Otwórz pobrany plik i potwierdź instalację.

Weryfikacja podpisu przed instalacją (opcjonalna):

```bash
apksigner verify --print-certs RecAI_v1.4.apk
```

Oczekiwany odcisk certyfikatu SHA-256:

```
653f0b69c0cf9db94496b7201c326fefffa96c062a844f872de554c70897c74c
```

## Wersje wycofane

Pliki `RecAI_v1.2.apk` i `RecAI_v1.3.apk` zostały usunięte z tego katalogu
podczas audytu z 9 sierpnia 2026:

- **v1.3** — plik był w rzeczywistości niepodpisanym wynikiem builda
  (`app-release-unsigned.apk` po zmianie nazwy). `apksigner` odrzucał go
  komunikatem *„Missing META-INF/MANIFEST.MF"*; **nie dało się go zainstalować
  na żadnym urządzeniu**. Dodatkowo, z powodu pustego `proguard-rules.pro`,
  R8 usunął z niego całą warstwę sieciową — nawet po podpisaniu nie potrafiłby
  wykonać transkrypcji.
- **v1.2** — podpisany kluczem debugowym Androida (`CN=Android Debug`),
  co nie nadaje się do dystrybucji.

Oba pliki pozostają dostępne w historii repozytorium.
Szczegóły w [CHANGELOG.md](../CHANGELOG.md).

## Uwaga o aktualizacji

Wersja 1.4 jest podpisana **nowym kluczem wydawniczym**. Instalacja „na wierzch"
wersji 1.2 nie zadziała — najpierw odinstaluj starą aplikację. Kopie nagrań
i klucz API zostaną przy tym usunięte, więc zapisz je wcześniej, jeśli są Ci
potrzebne.
