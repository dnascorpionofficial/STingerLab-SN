# STingerLab-SN

[English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | **Polski** | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

Menedżer modułów dla Magisk, KernelSU i APatch z wbudowanym hostem [KernelSU WebUI](https://kernelsu.org/guide/module-webui.html).

## Przegląd

- **Modules:** wszystkie zainstalowane moduły na jednej liście. Włączaj, wyłączaj, odinstalowuj, przypinaj, ukrywaj i otwieraj WebUI.
- **Store:** przeglądaj repozytoria, instaluj i aktualizuj moduły. Format repozytoriów: [Format pliku](REPOSITORY.pl.md#format-pliku).
- **Installer:** instalacja z repozytorium, z pamięci urządzenia lub z linku, z dziennikiem instalacji na żywo, który można wyeksportować do pliku `.log` (uruchomienia Action również). Świeżo zainstalowany lub zaktualizowany moduł jest oznaczony jako **Reboot required**, a jego WebUI i Action pozostają zablokowane do czasu ponownego uruchomienia (zobacz [Po instalacji](REPOSITORY.pl.md#po-instalacji)).
- **WebUI:** konsola dla każdego modułu, przeglądarka plików, edytor i przeładowanie na żywo. Host jest zbudowany z mojego własnego [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN).

## Skrypty modułów

Te zmienne są eksportowane do skryptów instalacyjnych, `action.sh` i poleceń WebUI:

| Zmienna | Wartość |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | nazwa wersji aplikacji, np. `1.0` |
| `STINGERLAB_VER_CODE` | kod wersji aplikacji |
| `STINGERLAB_WEBUI` | komponent aktywności WebUI, np. `scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity` |

Otwórz własne WebUI modułu z `action.sh`. `id` to linia `id=` w `module.prop`; `name` jest opcjonalne i ustawia tylko tytuł:
```module.prop
id=test_module
name=Black Sheep
version=1
versionCode=1
author=you
description=Just an example
banner=banner.png
```
```sh
MODID="test_module"
MODNAME="Black Sheep"

WEBUI="${STINGERLAB_WEBUI:-scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity}"
am start -n "$WEBUI" -e id "$MODID" -e name "$MODNAME" 2>&1 | grep -q Error || exit 0
```

W STingerLab-SN komponent pochodzi z `STINGERLAB_WEBUI`. W innych miejscach używana jest zainstalowana aplikacja, a jeśli nie jest zainstalowana, skrypt po prostu działa dalej.

- Alternatywy dla `-e id`: `-e modid`, `-e module_id`, `-e MOD_ID`, `-e moduleId`
- Alternatywy dla `-e name`: `-e modname`, `-e module_name`, `-e MOD_NAME`, `-e moduleName`
- Klucze nie rozróżniają wielkości liter, a `_` jest pomijane.

Umieść to przed każdym sprawdzeniem, które kończy skrypt wcześniej, np. `[ -n "$MAGISKTMP" ] || exit 0`

## Baner i ikona

Ustawiane dla każdego modułu w jego arkuszu ustawień lub dołączane do modułu:

- Baner: `banner=` lub `cover=` w `module.prop`, albo obraz `banner`/`cover` w folderze modułu lub w `webroot`.
- Ikona: `icon=` w `module.prop`, albo obraz `icon` w folderze modułu lub w `webroot`.

## Tłumaczenie

Źródłem jest angielski (`app/src/main/res/values/strings.xml`). Wszystko znajduje się w jednym skrypcie.

Dodaj język (lub dokończ niedokończony):

```
python3 scripts/language_extension.py --add
```

Edytuj istniejące tłumaczenie:

```
python3 scripts/language_extension.py --edit
```

Sprawdź, czy wszystkie ciągi są poprawne:

```
python3 scripts/language_extension.py --check
```

Bez flagi: wybierz 1 / 2 / 3 z menu:

```
python3 scripts/language_extension.py
```

CI uruchamia `--check --warn-only`, co zgłasza problemy jako ostrzeżenia bez przerywania kompilacji.

## Oficjalne wersje

Każde oficjalne wydanie jest podpisane tym samym kluczem. Pobieraj wydania wyłącznie ze [strony wydań](https://github.com/dnascorpionofficial/STingerLab-SN/releases).

**Klucz podpisu (SHA-256)**

```
6540005f89815bca5e410e18be70a90ca5b5fcfc60328c24fcae1495e8fa2af6
```

<details>
<summary><b>Jak zweryfikować plik APK</b></summary>

1. Uruchom `apksigner verify --print-certs "/path/to/app.apk"`.
2. Porównaj wiersz `certificate SHA-256 digest` z kluczem podpisu powyżej.
3. Jeśli się nie zgadza, to nie jest oficjalna wersja.

</details>
