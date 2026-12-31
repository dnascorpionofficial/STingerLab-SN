# STingerLab-SN

[English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | **日本語** | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

Magisk、KernelSU、APatch 向けのモジュールマネージャーです。[KernelSU WebUI](https://kernelsu.org/guide/module-webui.html) ホストを内蔵しています。

## 概要

- **Modules:** インストール済みのすべてのモジュールを 1 つのリストで表示。有効化、無効化、アンインストール、ピン留め、非表示、WebUI の起動ができます。
- **Store:** リポジトリを閲覧し、モジュールをインストール・更新できます。リポジトリの形式: [ファイル形式](REPOSITORY.ja.md#ファイル形式)。
- **Installer:** リポジトリ、ストレージ、またはリンクからインストールでき、インストールログをリアルタイムで表示し、`.log` ファイルとしてエクスポートできます（Action の実行も対象）。インストールまたは更新直後のモジュールには **Reboot required** と表示され、再起動するまで WebUI と Action はブロックされます（[インストール後](REPOSITORY.ja.md#インストール後) を参照）。
- **WebUI:** モジュールごとのコンソール、ファイルブラウザ、エディタ、ライブリロード。ホストは私自身の [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN) からビルドされています。

## モジュールスクリプト

これらの変数は、インストールスクリプト、`action.sh`、および WebUI コマンドにエクスポートされます:

| 変数 | 値 |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | アプリのバージョン名（例: `1.0`） |
| `STINGERLAB_VER_CODE` | アプリのバージョンコード |
| `STINGERLAB_WEBUI` | WebUI アクティビティのコンポーネント（例: `scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity`） |

`action.sh` からモジュール自身の WebUI を開きます。`id` は `module.prop` の `id=` 行です。`name` は省略可能で、タイトルのみを設定します:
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

STingerLab-SN 内ではコンポーネントは `STINGERLAB_WEBUI` から取得されます。それ以外の環境ではインストール済みのアプリにフォールバックし、アプリがインストールされていない場合はスクリプトがそのまま続行されます。

- `-e id` の代わりに使えるもの: `-e modid`、`-e module_id`、`-e MOD_ID`、`-e moduleId`
- `-e name` の代わりに使えるもの: `-e modname`、`-e module_name`、`-e MOD_NAME`、`-e moduleName`
- キーは大文字小文字を区別せず、`_` は無視されます。

`[ -n "$MAGISKTMP" ] || exit 0` のように早期終了するチェックより前に、これを記述してください。

## バナーとアイコン

モジュールごとに設定シートで設定するか、モジュールに同梱します:

- バナー: `module.prop` の `banner=` または `cover=`、もしくはモジュールフォルダまたは `webroot` 内の `banner`/`cover` 画像。
- アイコン: `module.prop` の `icon=`、もしくはモジュールフォルダまたは `webroot` 内の `icon` 画像。

## 翻訳

英語（`app/src/main/res/values/strings.xml`）が原文です。すべて 1 つのスクリプトで行います。

言語を追加（または未完成の言語を続行）:

```
python3 scripts/language_extension.py --add
```

既存の翻訳を編集:

```
python3 scripts/language_extension.py --edit
```

すべての文字列が問題ないか確認:

```
python3 scripts/language_extension.py --check
```

フラグなし: メニューから 1 / 2 / 3 を選択:

```
python3 scripts/language_extension.py
```

CI は `--check --warn-only` を実行し、問題をビルドを失敗させずに警告として報告します。

## 公式ビルド

公式リリースはすべて同じ鍵で署名されています。リリースは[リリースページ](https://github.com/dnascorpionofficial/STingerLab-SN/releases)からのみ入手してください。

**署名鍵 (SHA-256)**

```
6540005f89815bca5e410e18be70a90ca5b5fcfc60328c24fcae1495e8fa2af6
```

<details>
<summary><b>APK の確認方法</b></summary>

1. `apksigner verify --print-certs "/path/to/app.apk"` を実行します。
2. `certificate SHA-256 digest` の行を上の署名鍵と比較します。
3. 一致しない場合、公式ビルドではありません。

</details>
