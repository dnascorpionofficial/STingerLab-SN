# STingerLab-SN

**English** | [العربية](docs/README.ar.md) | [Français](docs/README.fr.md) | [日本語](docs/README.ja.md) | [Polski](docs/README.pl.md) | [Português (Brasil)](docs/README.pt-BR.md) | [Português (Portugal)](docs/README.pt-PT.md) | [简体中文](docs/README.zh-CN.md)

A module manager for Magisk, KernelSU and APatch with a built-in [KernelSU WebUI](https://kernelsu.org/guide/module-webui.html) host.

## Overview

- **Modules:** all installed modules in one list. Enable, disable, uninstall, pin, hide, and open the WebUI.
- **Store:** browse repositories, install and update modules. Repository format: [File format](docs/REPOSITORY.md#file-format).
- **Installer:** install from a repository, from storage or from a link, with a live install log that you can export as a `.log` file (Action runs too). A freshly installed or updated module is marked **Reboot required** and its WebUI and Action stay blocked until you reboot (see [After installing](docs/REPOSITORY.md#after-installing)).
- **WebUI:** per-module console, file browser, editor and live reload. The host is built from my own [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN).

## Module scripts

These variables are exported to install scripts, `action.sh` and WebUI commands:

| Variable | Value |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | app version name, e.g. `1.0` |
| `STINGERLAB_VER_CODE` | app version code |
| `STINGERLAB_WEBUI` | WebUI activity component, e.g. `scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity` |

Open a module's own WebUI from `action.sh`. `id` is the `id=` line of `module.prop`; `name` is optional and only sets the title:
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

Inside STingerLab-SN the component comes from `STINGERLAB_WEBUI`. From anywhere else it falls back to the installed app, and if the app isn't installed the script simply continues.

- Alternatives to `-e id`: `-e modid`, `-e module_id`, `-e MOD_ID`, `-e moduleId`
- Alternatives to `-e name`: `-e modname`, `-e module_name`, `-e MOD_NAME`, `-e moduleName`
- Keys are case-insensitive and `_` is ignored.

Put this before any check that exits early such as `[ -n "$MAGISKTMP" ] || exit 0`

## Banner and icon

Set per module in its settings sheet, or ship them with the module:

- Banner: `banner=` or `cover=` in `module.prop`, or a `banner`/`cover` image in the module folder or `webroot`.
- Icon: `icon=` in `module.prop`, or an `icon` image in the module folder or `webroot`.

## Translating

English (`app/src/main/res/values/strings.xml`) is the source. Everything lives in one script.

Add a language (or continue an unfinished one):

```
python3 scripts/language_extension.py --add
```

Edit an existing translation:

```
python3 scripts/language_extension.py --edit
```

Verify all strings are okay:

```
python3 scripts/language_extension.py --check
```

No flag: pick 1 / 2 / 3 from a menu:

```
python3 scripts/language_extension.py
```

CI runs `--check --warn-only`, which reports problems as warnings without failing the build.

## Official builds

Every official release is signed with the same key. Get releases only from the [Releases page](https://github.com/dnascorpionofficial/STingerLab-SN/releases).

**Signing key (SHA-256)**

```
6540005f89815bca5e410e18be70a90ca5b5fcfc60328c24fcae1495e8fa2af6
```

<details>
<summary><b>How to verify an APK</b></summary>

1. Run `apksigner verify --print-certs "/path/to/app.apk"`.
2. Compare the `certificate SHA-256 digest` line with the signing key above.
3. If it does not match, it is not an official build.

</details>
