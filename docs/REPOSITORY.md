# Repositories

README: [English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

REPOSITORY: **English** | [العربية](REPOSITORY.ar.md) | [Français](REPOSITORY.fr.md) | [日本語](REPOSITORY.ja.md) | [Polski](REPOSITORY.pl.md) | [Português (Brasil)](REPOSITORY.pt-BR.md) | [Português (Portugal)](REPOSITORY.pt-PT.md) | [简体中文](REPOSITORY.zh-CN.md)

The **Store** tab of STingerLab-SN lists modules from one or more repositories. This page describes what the app reads, how it merges repositories, and what happens when you install, update or remove a module. It is written from the app source (`app/src/main/java/scorpion/stingerlab/sn/store/`).

## Default repository

STingerLab-SN ships with one repository built in:

| Name | Link |
| --- | --- |
| STingerLab-SN Store | `https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json` |

- It is always the first entry in **Store → Repositories** and is marked **Default**.
- It cannot be removed. You can switch it off with its toggle, and switch it back on at any time.
- Adding the same link again (the `blob` link, the raw link or the plain GitHub repository link) is rejected with "Already added".
- Switching it off only hides its modules from the Store. Modules you already installed stay installed.

## Adding a repository

Open **Store → Repositories**, paste a link and tap **Add repository**. The app downloads and checks the link first and only saves it if at least one module is found. Accepted links:

| Link | What the app does |
| --- | --- |
| Direct link to a JSON file, e.g. `https://example.com/modules.json` | Reads that file. |
| GitHub file link, `https://github.com/user/repo/blob/branch/path/modules.json` | Converted to the matching `raw.githubusercontent.com` link. |
| GitHub repository link, `https://github.com/user/repo` | Reads `modules.json` from the default branch. If there is none, treats the repository as a **single module** and reads its latest GitHub release (see [below](#single-module-github-repositories)). |

Links without `https://` get it added. Only `http` and `https` links work. Each repository has its own toggle and a remove button (except the default one).

## File format

A repository is one JSON file, usually named `modules.json`. It is limited to 8 MB.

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

### Repository fields

| Field | Notes |
| --- | --- |
| `name` | Shown in the repository list and on each module's detail page. Falls back to the link's host name. |
| `modules` | Array of modules. A bare JSON array of modules (no wrapper object) is accepted too. |

### Module fields

| Field | Required | Notes |
| --- | --- | --- |
| `id` | yes | Must match the `id` in the module's `module.prop`. Letters, digits, `.`, `_` and `-`, up to 128 characters. Modules with another id are skipped. The app matches installed modules to the Store by this id. |
| `name` | no | Defaults to `id`. |
| `author` | no | |
| `description` | no | `desc` is accepted as well. |
| `icon` | no | Image link. While it loads, the card shows the module's initials. |
| `homepage` | no | `website` is accepted as well. Opens from the detail page. |
| `license` | no | Shown on the detail page. |
| `category` | no | Shown as a chip on the card and used by search. |
| `stars` | no | Number shown with a star on the card. |
| `updateJson` | no | Standard Magisk update JSON (see [below](#updatejson)). Used when `versions` is empty. |
| `versions` | no | List of versions. |

A module can also be written flat, with `version`, `versionCode` and `zipUrl` (or `url`) directly on the module instead of in `versions`.

### Version fields

| Field | Required | Notes |
| --- | --- | --- |
| `zipUrl` | yes | Link to the module zip. `url` is accepted as well. A version without a link is ignored. |
| `versionCode` | recommended | Integer. It decides which version is the latest and whether an update is available. If it is missing it counts as `0`. |
| `version` | no | Text shown to the user. Defaults to the `versionCode`. |
| `changelog` | no | Either the text itself or a link to a text/Markdown file. A link is shown as a link, text is shown on the detail page as GitHub-flavoured Markdown: headings, lists, task lists, tables, code blocks, quotes, alerts such as `> [!TIP]`, collapsible `<details>` sections, images, `@user` and `#123` links and `:emoji:` codes. Relative links and images are resolved against `homepage` when it is a GitHub repository. |
| `changelogUrl` | no | Link to the full changelog, for example the release page. |
| `size` | no | Zip size in bytes. Shown on the card. |
| `sha256` | no | Lowercase hex checksum. If set, the downloaded file is checked and discarded when it does not match; the install stops with a checksum error. |
| `timestamp` | no | Release time. Both milliseconds and seconds work. Shown as the date on the card. |

Relative links (`icon`, `homepage`, `zipUrl`, `changelog`, `changelogUrl`, `updateJson`) are resolved against the address of the repository file.

### `updateJson`

If a module has no `versions` but has an `updateJson` link, the app reads the latest version from that file when the Store loads (short timeout, 256 KB limit). It uses the same fields as a version: `version`, `versionCode`, `zipUrl`, `changelog`. If the link cannot be read the module has no installable version.

## Single-module GitHub repositories

If a GitHub link has no `modules.json`, the app builds a one-module catalogue from the repository's **latest release**:

- the `.zip` asset that fits the device's ABI is the download (the release needs one): an ABI in the file name (`arm64`, `aarch64`, `armv7`, `armv7a`, `armeabi`, `arm32`, `x86_64`, `x86-64`, `x64`, `amd64`, `x86`, `i386`, `i686`, `riscv64`) is matched against the device, a zip without one counts as universal, other ABIs come last and `debug` builds after release builds;
- an ABI name is matched only as a separate word in the file name, ignoring case, with a non-alphanumeric character (such as `-`, `_` or `.`) or the start or end of the name on each side: `module-arm64-v8a.zip` matches, `module-arm64v8a.zip` does not;
- `id`, `name`, `author`, `description`, `version`, `versionCode` and `updateJson` are read from `module.prop` at the release tag (or the default branch);
- the release notes become the changelog, the publish time the date, and GitHub's asset digest the `sha256` when available.

The module `id` falls back to the repository name when `module.prop` cannot be read.

## How repositories are combined

- Only enabled repositories are loaded, all at the same time.
- If the same `id` appears in more than one repository, the entry with the highest `versionCode` wins.
- The list is sorted by name.
- Each repository is cached on the device after a successful load. If a repository cannot be reached the cached copy is used and the app says so; if there is no cache the repository is counted as failed.
- Pull down in the Store to reload. Search looks at the name, id, author, description and category.

## Store list

Filters: **All**, **Installed**, **Updates**. Chips on each card:

| Chip | Meaning |
| --- | --- |
| Category, size | From the repository. |
| **Installed** (blue) | A module with that id is installed and up to date. |
| **Update** (green) | The repository has a higher `versionCode` than the installed one. |
| **Reboot required** (amber) | Installed or updated since the last boot; not active yet. |

The detail page shows the installed and latest versions and offers **Install**, **Update**, **Reinstall** or **Downgrade** (downgrades and reinstalls ask for confirmation) plus **Uninstall**.

## Installing and updating

1. The zip is downloaded to the app's cache, with progress, and checked against `sha256` if one is given.
2. The zip must contain a `module.prop`, otherwise the install stops.
3. The app detects the root manager and installs with it: Magisk (its `install_module` function, run through Magisk's BusyBox), KernelSU (`ksud module install`) or APatch (`apd module install`). The live install log is shown, and **Export log** saves it to `Download/STingerLab-SN`.
4. A zip can also be installed from storage with the install button on the Modules tab, or by opening a `.zip` file with the app (it asks for confirmation first).

### After installing

Installing or updating a module does not activate it. The module is staged and only starts working after a reboot. So, until the device is rebooted:

- the module is marked **Reboot required** in the Modules list (list and grid view, in every tab), in the Store and on its detail page;
- its **WebUI** and **Action** are blocked. Opening either one shows a "Reboot required" message with a **Reboot now** option. This also covers home-screen shortcuts and a WebUI opened from another module's `action.sh`;
- the install screen has a **Reboot** button.

The mark clears by itself after the next boot. It is read from the `update` file the module manager puts in the module folder (and the staged copy in `/data/adb/modules_update`); nothing has to be added to `module.prop` or `modules.json`. A marker older than the current boot is ignored.

If your module has a WebUI or an `action.sh`, say in its description or changelog that a reboot is needed after the first install and after every update.

### Removing

**Uninstall** only schedules the removal: the module shows as pending removal and is deleted on the next reboot, and you can cancel it before then. For a module that was installed but never rebooted the dialog says it hasn't been activated yet and will be removed on the next reboot.

Enabling or disabling a module also needs a reboot to take effect, but the module keeps working as before until you reboot.

## Module scripts

Install scripts, `action.sh` and WebUI commands get the `STINGERLAB*` variables listed in the [README](../README.md#module-scripts). A module can ship its own banner and icon, see [Banner and icon](../README.md#banner-and-icon).

## Making a store repository

The default [STingerLab-SN Store](https://github.com/dnascorpionofficial/STingerLab-SN-Store) is generated by a GitHub Action from a plain list (`repos.txt`) of GitHub repositories, one per line, with an optional category after a `|`. It fills in versions, sizes, checksums and the release notes from each repository's releases, so `modules.json` is never edited by hand. You can use the same approach for your own store, or write `modules.json` yourself following the format above.

## Rules of thumb

- Keep `id` identical to `module.prop` and bump `versionCode` on every release, otherwise the update chip never shows.
- Always give `sha256` for zips you host yourself.
- Use direct download links to the zip. Redirects are followed.
- Keep the file small: it is downloaded in full every time the Store loads.
