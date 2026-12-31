# Repozytoria

README: [English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

REPOSITORY: [English](REPOSITORY.md) | [العربية](REPOSITORY.ar.md) | [Français](REPOSITORY.fr.md) | [日本語](REPOSITORY.ja.md) | **Polski** | [Português (Brasil)](REPOSITORY.pt-BR.md) | [Português (Portugal)](REPOSITORY.pt-PT.md) | [简体中文](REPOSITORY.zh-CN.md)

Karta **Store** w STingerLab-SN wyświetla moduły z jednego lub kilku repozytoriów. Ta strona opisuje, co odczytuje aplikacja, jak łączy repozytoria i co się dzieje podczas instalacji, aktualizacji lub usuwania modułu. Powstała na podstawie kodu źródłowego aplikacji (`app/src/main/java/scorpion/stingerlab/sn/store/`).

## Repozytorium domyślne

STingerLab-SN ma wbudowane jedno repozytorium:

| Nazwa | Link |
| --- | --- |
| STingerLab-SN Store | `https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json` |

- Jest zawsze pierwszą pozycją w **Store → Repositories** i jest oznaczone jako **Default**.
- Nie można go usunąć. Można je wyłączyć przełącznikiem i włączyć z powrotem w dowolnej chwili.
- Ponowne dodanie tego samego linku (linku `blob`, linku raw lub zwykłego linku do repozytorium GitHub) zostanie odrzucone komunikatem „Already added”.
- Wyłączenie go jedynie ukrywa jego moduły w Store. Moduły, które już zainstalowałeś, pozostają zainstalowane.

## Dodawanie repozytorium

Otwórz **Store → Repositories**, wklej link i dotknij **Add repository**. Aplikacja najpierw pobiera i sprawdza link, a zapisuje go tylko wtedy, gdy znajdzie co najmniej jeden moduł. Akceptowane linki:

| Link | Co robi aplikacja |
| --- | --- |
| Bezpośredni link do pliku JSON, np. `https://example.com/modules.json` | Odczytuje ten plik. |
| Link do pliku na GitHubie, `https://github.com/user/repo/blob/branch/path/modules.json` | Zamienia na odpowiedni link `raw.githubusercontent.com`. |
| Link do repozytorium GitHub, `https://github.com/user/repo` | Odczytuje `modules.json` z domyślnej gałęzi. Jeśli go nie ma, traktuje repozytorium jako **pojedynczy moduł** i odczytuje jego najnowsze wydanie (release) na GitHubie (patrz [niżej](#repozytoria-github-z-pojedynczym-modułem)). |

Do linków bez `https://` ten prefiks jest dodawany. Działają tylko linki `http` i `https`. Każde repozytorium ma własny przełącznik i przycisk usuwania (poza domyślnym).

## Format pliku

Repozytorium to jeden plik JSON, zwykle o nazwie `modules.json`. Ma limit 8 MB.

```json
{
  "name": "My modules",
  "modules": [
    {
      "id": "example_module",
      "name": "Example Module",
      "author": "Someone",
      "description": "What the module does.",
      "icon": "https://example.com/icon.png",
      "homepage": "https://example.com",
      "license": "GPL-3.0",
      "category": "Performance",
      "stars": 120,
      "versions": [
        {
          "version": "v1.2",
          "versionCode": 12,
          "zipUrl": "https://example.com/example_module_1.2.zip",
          "changelog": "https://example.com/changelog.md",
          "size": 123456,
          "sha256": "optional lowercase hex checksum",
          "timestamp": 1795052501000
        }
      ]
    }
  ]
}
```

### Pola repozytorium

| Pole | Uwagi |
| --- | --- |
| `name` | Wyświetlana na liście repozytoriów i na stronie szczegółów każdego modułu. Jeśli brak, używana jest nazwa hosta z linku. |
| `modules` | Tablica modułów. Akceptowana jest także sama tablica JSON modułów (bez obiektu nadrzędnego). |

### Pola modułu

| Pole | Wymagane | Uwagi |
| --- | --- | --- |
| `id` | tak | Musi odpowiadać `id` z `module.prop` modułu. Litery, cyfry, `.`, `_` i `-`, do 128 znaków. Moduły z innym id są pomijane. Aplikacja dopasowuje zainstalowane moduły do Store po tym id. |
| `name` | nie | Domyślnie `id`. |
| `author` | nie | |
| `description` | nie | Akceptowane jest także `desc`. |
| `icon` | nie | Link do obrazu. Podczas ładowania karta pokazuje inicjały modułu. |
| `homepage` | nie | Akceptowane jest także `website`. Otwiera się ze strony szczegółów. |
| `license` | nie | Wyświetlana na stronie szczegółów. |
| `category` | nie | Wyświetlana jako chip na karcie i używana przez wyszukiwanie. |
| `stars` | nie | Liczba wyświetlana z gwiazdką na karcie. |
| `updateJson` | nie | Standardowy plik JSON aktualizacji Magisk (patrz [niżej](#updatejson)). Używany, gdy `versions` jest puste. |
| `versions` | nie | Lista wersji. |

Moduł można też zapisać płasko, z `version`, `versionCode` i `zipUrl` (lub `url`) bezpośrednio w module zamiast w `versions`.

### Pola wersji

| Pole | Wymagane | Uwagi |
| --- | --- | --- |
| `zipUrl` | tak | Link do pliku zip modułu. Akceptowane jest także `url`. Wersja bez linku jest ignorowana. |
| `versionCode` | zalecane | Liczba całkowita. Decyduje, która wersja jest najnowsza i czy jest dostępna aktualizacja. Jeśli brakuje, liczy się jako `0`. |
| `version` | nie | Tekst pokazywany użytkownikowi. Domyślnie `versionCode`. |
| `changelog` | nie | Sam tekst albo link do pliku tekstowego/Markdown. Link jest pokazywany jako link; tekst jest wyświetlany na stronie szczegółów jako Markdown w stylu GitHub: nagłówki, listy, listy zadań, tabele, bloki kodu, cytaty, alerty takie jak `> [!TIP]`, zwijane sekcje `<details>`, obrazy, linki `@user` i `#123` oraz kody `:emoji:`. Linki i obrazy względne są rozwiązywane względem `homepage`, jeśli jest to repozytorium GitHub. |
| `changelogUrl` | nie | Link do pełnego dziennika zmian, na przykład strona wydania. |
| `size` | nie | Rozmiar pliku zip w bajtach. Wyświetlany na karcie. |
| `sha256` | nie | Suma kontrolna w postaci szesnastkowej, małymi literami. Jeśli jest ustawiona, pobrany plik jest sprawdzany i odrzucany, gdy się nie zgadza; instalacja kończy się błędem sumy kontrolnej. |
| `timestamp` | nie | Czas wydania. Działają zarówno milisekundy, jak i sekundy. Wyświetlany jako data na karcie. |

Linki względne (`icon`, `homepage`, `zipUrl`, `changelog`, `changelogUrl`, `updateJson`) są rozwiązywane względem adresu pliku repozytorium.

### `updateJson`

Jeśli moduł nie ma `versions`, ale ma link `updateJson`, aplikacja odczytuje najnowszą wersję z tego pliku podczas ładowania Store (krótki limit czasu, limit 256 KB). Używa tych samych pól co wersja: `version`, `versionCode`, `zipUrl`, `changelog`. Jeśli linku nie da się odczytać, moduł nie ma wersji do zainstalowania.

## Repozytoria GitHub z pojedynczym modułem

Jeśli link do GitHuba nie ma `modules.json`, aplikacja buduje jednomodułowy katalog z **najnowszego wydania** repozytorium:

- plik `.zip` z wydania pasujący do ABI urządzenia jest plikiem do pobrania (wydanie musi go mieć): ABI w nazwie pliku (`arm64`, `aarch64`, `armv7`, `armv7a`, `armeabi`, `arm32`, `x86_64`, `x86-64`, `x64`, `amd64`, `x86`, `i386`, `i686`, `riscv64`) jest porównywane z urządzeniem, zip bez ABI jest traktowany jako uniwersalny, pozostałe ABI są na końcu, a buildy `debug` po buildach release;
- nazwa ABI jest rozpoznawana tylko wtedy, gdy występuje w nazwie pliku jako osobny człon, bez rozróżniania wielkości liter, a po obu jej stronach stoi znak niebędący literą ani cyfrą (np. `-`, `_` lub `.`) albo początek lub koniec nazwy: `module-arm64-v8a.zip` pasuje, `module-arm64v8a.zip` nie;
- `id`, `name`, `author`, `description`, `version`, `versionCode` i `updateJson` są odczytywane z `module.prop` w tagu wydania (lub w domyślnej gałęzi);
- notatki do wydania stają się dziennikiem zmian, czas publikacji  -  datą, a skrót (digest) zasobu z GitHuba  -  `sha256`, jeśli jest dostępny.

Jeśli `module.prop` nie da się odczytać, `id` modułu przyjmuje nazwę repozytorium.

## Jak łączone są repozytoria

- Ładowane są tylko włączone repozytoria, wszystkie jednocześnie.
- Jeśli to samo `id` występuje w więcej niż jednym repozytorium, wygrywa wpis z najwyższym `versionCode`.
- Lista jest sortowana po nazwie.
- Każde repozytorium jest buforowane na urządzeniu po udanym załadowaniu. Jeśli repozytorium jest nieosiągalne, używana jest kopia z bufora, a aplikacja o tym informuje; jeśli bufora nie ma, repozytorium jest liczone jako nieudane.
- Pociągnij w dół w Store, aby przeładować. Wyszukiwanie obejmuje nazwę, id, autora, opis i kategorię.

## Lista Store

Filtry: **All**, **Installed**, **Updates**. Chipy na każdej karcie:

| Chip | Znaczenie |
| --- | --- |
| Kategoria, rozmiar | Z repozytorium. |
| **Installed** (niebieski) | Moduł o tym id jest zainstalowany i aktualny. |
| **Update** (zielony) | Repozytorium ma wyższy `versionCode` niż zainstalowany. |
| **Reboot required** (bursztynowy) | Zainstalowany lub zaktualizowany od ostatniego uruchomienia; jeszcze nieaktywny. |

Strona szczegółów pokazuje wersję zainstalowaną i najnowszą oraz oferuje **Install**, **Update**, **Reinstall** lub **Downgrade** (obniżenie wersji i ponowna instalacja wymagają potwierdzenia), a także **Uninstall**.

## Instalacja i aktualizacja

1. Plik zip jest pobierany do pamięci podręcznej aplikacji, z postępem, i sprawdzany względem `sha256`, jeśli podano.
2. Plik zip musi zawierać `module.prop`, w przeciwnym razie instalacja zostaje przerwana.
3. Aplikacja wykrywa menedżera roota i instaluje za jego pomocą: Magisk (jego funkcja `install_module` uruchamiana przez BusyBox Magiska), KernelSU (`ksud module install`) lub APatch (`apd module install`). Wyświetlany jest dziennik instalacji na żywo, a **Eksportuj log** zapisuje go w `Download/STingerLab-SN`.
4. Plik zip można też zainstalować z pamięci urządzenia przyciskiem instalacji na karcie Modules lub otwierając plik `.zip` w aplikacji (najpierw prosi o potwierdzenie).

### Po instalacji

Instalacja lub aktualizacja modułu go nie aktywuje. Moduł jest przygotowany (staged) i zaczyna działać dopiero po ponownym uruchomieniu. Zatem do czasu restartu urządzenia:

- moduł jest oznaczony jako **Reboot required** na liście Modules (widok listy i siatki, na każdej karcie), w Store i na swojej stronie szczegółów;
- jego **WebUI** i **Action** są zablokowane. Otwarcie któregokolwiek pokazuje komunikat „Reboot required” z opcją **Reboot now**. Dotyczy to także skrótów na ekranie głównym oraz WebUI otwieranego z `action.sh` innego modułu;
- ekran instalacji ma przycisk **Reboot**.

Oznaczenie znika samo po następnym uruchomieniu. Jest odczytywane z pliku `update`, który menedżer modułów umieszcza w folderze modułu (oraz z przygotowanej kopii w `/data/adb/modules_update`); nie trzeba niczego dodawać do `module.prop` ani `modules.json`. Znacznik starszy niż bieżące uruchomienie jest ignorowany.

Jeśli Twój moduł ma WebUI lub `action.sh`, napisz w jego opisie lub dzienniku zmian, że po pierwszej instalacji i po każdej aktualizacji potrzebne jest ponowne uruchomienie.

### Usuwanie

**Uninstall** jedynie planuje usunięcie: moduł jest pokazywany jako oczekujący na usunięcie i zostaje skasowany przy następnym uruchomieniu, a do tego czasu można to anulować. Dla modułu, który został zainstalowany, ale nigdy nie był restartowany, okno dialogowe informuje, że nie został jeszcze aktywowany i zostanie usunięty przy następnym uruchomieniu.

Włączenie lub wyłączenie modułu również wymaga ponownego uruchomienia, aby zadziałało, ale moduł działa jak dotąd do czasu restartu.

## Skrypty modułów

Skrypty instalacyjne, `action.sh` i polecenia WebUI otrzymują zmienne `STINGERLAB*` wymienione w [README](README.pl.md#skrypty-modułów). Moduł może dostarczać własny baner i ikonę, zobacz [Baner i ikona](README.pl.md#baner-i-ikona).

## Tworzenie repozytorium sklepu

Domyślny [STingerLab-SN Store](https://github.com/dnascorpionofficial/STingerLab-SN-Store) jest generowany przez GitHub Action z prostej listy (`repos.txt`) repozytoriów GitHub, po jednym w wierszu, z opcjonalną kategorią po znaku `|`. Uzupełnia wersje, rozmiary, sumy kontrolne i notatki do wydań na podstawie wydań każdego repozytorium, więc `modules.json` nigdy nie jest edytowany ręcznie. Możesz użyć tego samego podejścia dla własnego sklepu albo napisać `modules.json` samodzielnie według powyższego formatu.

## Praktyczne zasady

- Zachowaj `id` identyczne z `module.prop` i zwiększaj `versionCode` przy każdym wydaniu, inaczej chip aktualizacji nigdy się nie pojawi.
- Zawsze podawaj `sha256` dla plików zip, które hostujesz sam.
- Używaj bezpośrednich linków do pobrania pliku zip. Przekierowania są obsługiwane.
- Utrzymuj plik małym: jest pobierany w całości przy każdym ładowaniu Store.
