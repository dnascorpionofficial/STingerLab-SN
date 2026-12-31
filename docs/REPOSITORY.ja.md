# リポジトリ

README: [English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

REPOSITORY: [English](REPOSITORY.md) | [العربية](REPOSITORY.ar.md) | [Français](REPOSITORY.fr.md) | **日本語** | [Polski](REPOSITORY.pl.md) | [Português (Brasil)](REPOSITORY.pt-BR.md) | [Português (Portugal)](REPOSITORY.pt-PT.md) | [简体中文](REPOSITORY.zh-CN.md)

STingerLab-SN の **Store** タブには、1 つ以上のリポジトリのモジュールが一覧表示されます。このページでは、アプリが何を読み込むか、リポジトリをどのように統合するか、モジュールのインストール・更新・削除時に何が起こるかを説明します。アプリのソース（`app/src/main/java/scorpion/stingerlab/sn/store/`）をもとに書かれています。

## デフォルトのリポジトリ

STingerLab-SN には 1 つのリポジトリが組み込まれています:

| 名前 | リンク |
| --- | --- |
| STingerLab-SN Store | `https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json` |

- **Store → Repositories** の先頭に常に表示され、**Default** と表示されます。
- 削除はできません。トグルでオフにでき、いつでもオンに戻せます。
- 同じリンク（`blob` リンク、raw リンク、または GitHub リポジトリのリンク）を再度追加しようとすると、「Already added」で拒否されます。
- オフにしても Store からそのモジュールが非表示になるだけです。すでにインストールしたモジュールはそのまま残ります。

## リポジトリの追加

**Store → Repositories** を開き、リンクを貼り付けて **Add repository** をタップします。アプリはまずリンクをダウンロードして確認し、モジュールが 1 つ以上見つかった場合にのみ保存します。受け付けるリンク:

| リンク | アプリの動作 |
| --- | --- |
| JSON ファイルへの直接リンク（例: `https://example.com/modules.json`） | そのファイルを読み込みます。 |
| GitHub のファイルリンク `https://github.com/user/repo/blob/branch/path/modules.json` | 対応する `raw.githubusercontent.com` のリンクに変換します。 |
| GitHub のリポジトリリンク `https://github.com/user/repo` | デフォルトブランチの `modules.json` を読み込みます。なければ、リポジトリを**単一モジュール**として扱い、最新の GitHub リリースを読み込みます（[下記](#単一モジュールの-github-リポジトリ)参照）。 |

`https://` のないリンクには自動で付加されます。`http` と `https` のリンクのみ有効です。各リポジトリには専用のトグルと削除ボタンがあります（デフォルトのものを除く）。

## ファイル形式

リポジトリは 1 つの JSON ファイルで、通常は `modules.json` という名前です。サイズは 8 MB までです。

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

### リポジトリのフィールド

| フィールド | 備考 |
| --- | --- |
| `name` | リポジトリ一覧と各モジュールの詳細ページに表示されます。指定がなければリンクのホスト名になります。 |
| `modules` | モジュールの配列。モジュールだけの JSON 配列（ラッパーオブジェクトなし）も受け付けます。 |

### モジュールのフィールド

| フィールド | 必須 | 備考 |
| --- | --- | --- |
| `id` | はい | モジュールの `module.prop` の `id` と一致する必要があります。英字、数字、`.`、`_`、`-` で最大 128 文字。別の id のモジュールはスキップされます。アプリはこの id でインストール済みモジュールを Store と照合します。 |
| `name` | いいえ | 省略時は `id`。 |
| `author` | いいえ | |
| `description` | いいえ | `desc` も使えます。 |
| `icon` | いいえ | 画像のリンク。読み込み中、カードにはモジュールのイニシャルが表示されます。 |
| `homepage` | いいえ | `website` も使えます。詳細ページから開きます。 |
| `license` | いいえ | 詳細ページに表示されます。 |
| `category` | いいえ | カードにチップとして表示され、検索にも使われます。 |
| `stars` | いいえ | カードに星アイコン付きで表示される数値。 |
| `updateJson` | いいえ | 標準的な Magisk の更新 JSON（[下記](#updatejson)参照）。`versions` が空のときに使われます。 |
| `versions` | いいえ | バージョンのリスト。 |

モジュールは、`versions` を使わず、`version`、`versionCode`、`zipUrl`（または `url`）をモジュール直下に置くフラットな形式でも記述できます。

### バージョンのフィールド

| フィールド | 必須 | 備考 |
| --- | --- | --- |
| `zipUrl` | はい | モジュール zip へのリンク。`url` も使えます。リンクのないバージョンは無視されます。 |
| `versionCode` | 推奨 | 整数。どれが最新バージョンか、更新があるかを決定します。ない場合は `0` として扱われます。 |
| `version` | いいえ | ユーザーに表示されるテキスト。省略時は `versionCode`。 |
| `changelog` | いいえ | テキスト本体、またはテキスト/Markdown ファイルへのリンク。リンクはリンクとして表示され、テキストは詳細ページで GitHub 風 Markdown として表示されます: 見出し、リスト、タスクリスト、表、コードブロック、引用、`> [!TIP]` などのアラート、折りたたみ可能な `<details>` セクション、画像、`@user` や `#123` のリンク、`:emoji:` コード。相対リンクと画像は、`homepage` が GitHub リポジトリの場合、それを基準に解決されます。 |
| `changelogUrl` | いいえ | 完全な変更履歴へのリンク（例: リリースページ）。 |
| `size` | いいえ | zip のサイズ（バイト）。カードに表示されます。 |
| `sha256` | いいえ | 小文字 16 進のチェックサム。設定すると、ダウンロードしたファイルが検証され、一致しない場合は破棄されてチェックサムエラーでインストールが停止します。 |
| `timestamp` | いいえ | リリース日時。ミリ秒でも秒でも可。カードに日付として表示されます。 |

相対リンク（`icon`、`homepage`、`zipUrl`、`changelog`、`changelogUrl`、`updateJson`）は、リポジトリファイルのアドレスを基準に解決されます。

### `updateJson`

モジュールに `versions` がなく `updateJson` のリンクがある場合、Store の読み込み時にそのファイルから最新バージョンを読み取ります（短いタイムアウト、256 KB 制限）。バージョンと同じフィールド `version`、`versionCode`、`zipUrl`、`changelog` を使います。リンクが読み取れない場合、そのモジュールにはインストール可能なバージョンがありません。

## 単一モジュールの GitHub リポジトリ

GitHub のリンクに `modules.json` がない場合、アプリはリポジトリの**最新リリース**から 1 モジュールのカタログを作成します:

- デバイスの ABI に合うリリースの `.zip` アセットがダウンロード対象です（リリースに 1 つ必要です）。ファイル名の ABI（`arm64`、`aarch64`、`armv7`、`armv7a`、`armeabi`、`arm32`、`x86_64`、`x86-64`、`x64`、`amd64`、`x86`、`i386`、`i686`、`riscv64`）がデバイスと照合され、ABI のない zip はユニバーサルとして扱われ、他の ABI は最後になり、`debug` ビルドは release ビルドの後になります。
- ABI 名は、ファイル名の中で独立した部分として現れる場合にのみ認識されます（大文字・小文字は区別しません）。両側が英数字以外の文字（`-`、`_`、`.` など）または名前の先頭・末尾である必要があります。`module-arm64-v8a.zip` は一致しますが、`module-arm64v8a.zip` は一致しません。
- `id`、`name`、`author`、`description`、`version`、`versionCode`、`updateJson` は、リリースタグ（またはデフォルトブランチ）の `module.prop` から読み取られます。
- リリースノートが変更履歴に、公開日時が日付になり、GitHub のアセットダイジェストがあればそれが `sha256` になります。

`module.prop` を読み取れない場合、モジュールの `id` はリポジトリ名になります。

## リポジトリの統合方法

- 有効なリポジトリのみが、すべて同時に読み込まれます。
- 同じ `id` が複数のリポジトリにある場合、`versionCode` が最も大きいエントリが採用されます。
- リストは名前順に並びます。
- 各リポジトリは、読み込みに成功するとデバイスにキャッシュされます。リポジトリに接続できない場合はキャッシュのコピーが使われ、アプリがその旨を表示します。キャッシュがない場合、そのリポジトリは失敗としてカウントされます。
- Store で下に引っ張ると再読み込みします。検索は名前、id、作者、説明、カテゴリが対象です。

## Store の一覧

フィルター: **All**、**Installed**、**Updates**。各カードのチップ:

| チップ | 意味 |
| --- | --- |
| カテゴリ、サイズ | リポジトリ由来。 |
| **Installed**（青） | その id のモジュールがインストール済みで最新です。 |
| **Update**（緑） | リポジトリの `versionCode` がインストール済みのものより大きいです。 |
| **Reboot required**（琥珀色） | 前回の起動以降にインストールまたは更新され、まだ有効になっていません。 |

詳細ページにはインストール済みバージョンと最新バージョンが表示され、**Install**、**Update**、**Reinstall**、**Downgrade**（ダウングレードと再インストールは確認あり）、および **Uninstall** が利用できます。

## インストールと更新

1. zip はアプリのキャッシュに進捗付きでダウンロードされ、`sha256` があればそれと照合されます。
2. zip には `module.prop` が含まれている必要があり、ない場合はインストールが停止します。
3. アプリは root マネージャーを検出し、それを使ってインストールします: Magisk（Magisk の BusyBox で実行する `install_module` 関数）、KernelSU（`ksud module install`）、APatch（`apd module install`）。インストールログがリアルタイムで表示され、**ログをエクスポート** で `Download/STingerLab-SN` に保存できます。
4. zip は、Modules タブのインストールボタンからストレージ経由で、または `.zip` ファイルをアプリで開いてインストールすることもできます（先に確認が表示されます）。

### インストール後

モジュールのインストールや更新だけでは有効になりません。モジュールはステージングされ、再起動後に初めて動作します。そのため、デバイスを再起動するまでは:

- モジュールは Modules リスト（リスト表示・グリッド表示、すべてのタブ）、Store、詳細ページで **Reboot required** と表示されます。
- その **WebUI** と **Action** はブロックされます。どちらを開いても「Reboot required」メッセージと **Reboot now** のオプションが表示されます。これはホーム画面のショートカットや、別のモジュールの `action.sh` から開く WebUI にも適用されます。
- インストール画面には **Reboot** ボタンがあります。

この表示は次回の起動後に自動で消えます。モジュールマネージャーがモジュールフォルダに置く `update` ファイル（および `/data/adb/modules_update` 内のステージングされたコピー）から読み取られるため、`module.prop` や `modules.json` に何かを追加する必要はありません。現在の起動より古いマーカーは無視されます。

モジュールに WebUI や `action.sh` がある場合は、初回インストール後および更新のたびに再起動が必要であることを、説明または変更履歴に記載してください。

### 削除

**Uninstall** は削除を予約するだけです。モジュールは削除待ちと表示され、次回の再起動時に削除されます。それまではキャンセルできます。インストール後に一度も再起動していないモジュールの場合、ダイアログにはまだ有効化されておらず次回の再起動時に削除されると表示されます。

モジュールの有効化・無効化も反映には再起動が必要ですが、再起動するまでモジュールはこれまでどおり動作し続けます。

## モジュールスクリプト

インストールスクリプト、`action.sh`、WebUI コマンドには、[README](README.ja.md#モジュールスクリプト) に記載されている `STINGERLAB*` 変数が渡されます。モジュールは独自のバナーとアイコンを同梱できます。[バナーとアイコン](README.ja.md#バナーとアイコン)を参照してください。

## ストアリポジトリの作成

デフォルトの [STingerLab-SN Store](https://github.com/dnascorpionofficial/STingerLab-SN-Store) は、GitHub リポジトリを 1 行に 1 つ記したシンプルなリスト（`repos.txt`、`|` の後ろにカテゴリを任意で指定可能）から GitHub Action によって生成されます。各リポジトリのリリースからバージョン、サイズ、チェックサム、リリースノートを取得して埋めるため、`modules.json` を手作業で編集することはありません。独自のストアでも同じ方法を使えますし、上記の形式に従って `modules.json` を自分で書くこともできます。

## 経験則

- `id` は `module.prop` と同一に保ち、リリースごとに `versionCode` を上げてください。そうしないと更新チップが表示されません。
- 自分でホストする zip には必ず `sha256` を指定してください。
- zip への直接ダウンロードリンクを使ってください。リダイレクトは追跡されます。
- ファイルは小さく保ってください。Store の読み込みのたびに全体がダウンロードされます。
