# 仓库

README: [English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

REPOSITORY: [English](REPOSITORY.md) | [العربية](REPOSITORY.ar.md) | [Français](REPOSITORY.fr.md) | [日本語](REPOSITORY.ja.md) | [Polski](REPOSITORY.pl.md) | [Português (Brasil)](REPOSITORY.pt-BR.md) | [Português (Portugal)](REPOSITORY.pt-PT.md) | **简体中文**

STingerLab-SN 的 **Store** 标签页会列出来自一个或多个仓库的模块。本页说明应用会读取什么、如何合并多个仓库，以及安装、更新或移除模块时会发生什么。内容依据应用源码（`app/src/main/java/scorpion/stingerlab/sn/store/`）编写。

## 默认仓库

STingerLab-SN 内置了一个仓库：

| 名称 | 链接 |
| --- | --- |
| STingerLab-SN Store | `https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json` |

- 它始终是 **Store → Repositories** 中的第一项，并标记为 **Default**。
- 它无法被移除。你可以用开关将其关闭，并随时重新打开。
- 再次添加相同的链接（`blob` 链接、raw 链接或普通的 GitHub 仓库链接）会被拒绝，并提示 “Already added”。
- 关闭它只会在 Store 中隐藏其模块。已安装的模块仍保持已安装状态。

## 添加仓库

打开 **Store → Repositories**，粘贴链接并点按 **Add repository**。应用会先下载并检查该链接，只有在找到至少一个模块时才会保存。接受的链接：

| 链接 | 应用的处理方式 |
| --- | --- |
| JSON 文件的直接链接，例如 `https://example.com/modules.json` | 读取该文件。 |
| GitHub 文件链接，`https://github.com/user/repo/blob/branch/path/modules.json` | 转换为对应的 `raw.githubusercontent.com` 链接。 |
| GitHub 仓库链接，`https://github.com/user/repo` | 读取默认分支上的 `modules.json`。如果没有，则将该仓库视为**单模块**，并读取其最新的 GitHub release（见[下文](#单模块-github-仓库)）。 |

没有 `https://` 的链接会被自动补上。仅支持 `http` 和 `https` 链接。每个仓库都有自己的开关和移除按钮（默认仓库除外）。

## 文件格式

仓库是一个 JSON 文件，通常命名为 `modules.json`，大小限制为 8 MB。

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

### 仓库字段

| 字段 | 说明 |
| --- | --- |
| `name` | 显示在仓库列表和每个模块的详情页中。缺省时使用链接的主机名。 |
| `modules` | 模块数组。也接受仅由模块组成的 JSON 数组（没有外层对象）。 |

### 模块字段

| 字段 | 必需 | 说明 |
| --- | --- | --- |
| `id` | 是 | 必须与模块 `module.prop` 中的 `id` 一致。可使用字母、数字、`.`、`_` 和 `-`，最多 128 个字符。id 不同的模块会被跳过。应用通过该 id 将已安装的模块与 Store 匹配。 |
| `name` | 否 | 默认为 `id`。 |
| `author` | 否 | |
| `description` | 否 | 也接受 `desc`。 |
| `icon` | 否 | 图片链接。加载期间，卡片会显示模块的首字母。 |
| `homepage` | 否 | 也接受 `website`。可从详情页打开。 |
| `license` | 否 | 显示在详情页。 |
| `category` | 否 | 在卡片上显示为标签，并用于搜索。 |
| `stars` | 否 | 在卡片上与星标一同显示的数字。 |
| `updateJson` | 否 | 标准的 Magisk 更新 JSON（见[下文](#updatejson)）。在 `versions` 为空时使用。 |
| `versions` | 否 | 版本列表。 |

模块也可以写成扁平形式，将 `version`、`versionCode` 和 `zipUrl`（或 `url`）直接写在模块上，而不是放在 `versions` 中。

### 版本字段

| 字段 | 必需 | 说明 |
| --- | --- | --- |
| `zipUrl` | 是 | 模块 zip 的链接。也接受 `url`。没有链接的版本会被忽略。 |
| `versionCode` | 建议 | 整数。它决定哪个版本是最新版本以及是否有可用更新。缺失时视为 `0`。 |
| `version` | 否 | 显示给用户的文本。默认为 `versionCode`。 |
| `changelog` | 否 | 可以是文本本身，或指向文本/Markdown 文件的链接。链接以链接形式显示，文本在详情页中按 GitHub 风格的 Markdown 显示：标题、列表、任务列表、表格、代码块、引用、`> [!TIP]` 等提示块、可折叠的 `<details>` 区块、图片、`@user` 和 `#123` 链接以及 `:emoji:` 代码。当 `homepage` 是 GitHub 仓库时，相对链接和图片会基于它解析。 |
| `changelogUrl` | 否 | 完整更新日志的链接，例如 release 页面。 |
| `size` | 否 | zip 大小（字节）。显示在卡片上。 |
| `sha256` | 否 | 小写十六进制校验和。设置后会校验下载的文件，不匹配则丢弃，并以校验和错误终止安装。 |
| `timestamp` | 否 | 发布时间。毫秒和秒均可。在卡片上显示为日期。 |

相对链接（`icon`、`homepage`、`zipUrl`、`changelog`、`changelogUrl`、`updateJson`）会基于仓库文件的地址解析。

### `updateJson`

如果模块没有 `versions` 但有 `updateJson` 链接，应用会在 Store 加载时从该文件读取最新版本（超时较短，限制 256 KB）。它使用与版本相同的字段：`version`、`versionCode`、`zipUrl`、`changelog`。如果无法读取该链接，则该模块没有可安装的版本。

## 单模块 GitHub 仓库

如果 GitHub 链接没有 `modules.json`，应用会根据该仓库的**最新 release** 构建一个只含一个模块的目录：

- release 中与设备 ABI 匹配的 `.zip` 资源即为下载文件（release 必须有一个）：文件名中的 ABI（`arm64`、`aarch64`、`armv7`、`armv7a`、`armeabi`、`arm32`、`x86_64`、`x86-64`、`x64`、`amd64`、`x86`、`i386`、`i686`、`riscv64`）会与设备进行匹配，不含 ABI 的 zip 视为通用包，其他 ABI 排在最后，`debug` 构建排在 release 构建之后；
- ABI 名称只有在文件名中作为独立部分出现时才会被识别（不区分大小写），其两侧必须是非字母数字字符（如 `-`、`_` 或 `.`）或名称的开头/结尾：`module-arm64-v8a.zip` 可以匹配，`module-arm64v8a.zip` 不能；
- `id`、`name`、`author`、`description`、`version`、`versionCode` 和 `updateJson` 从 release 标签（或默认分支）处的 `module.prop` 读取；
- release 说明成为更新日志，发布时间成为日期，GitHub 资源的摘要（digest）在可用时成为 `sha256`。

当无法读取 `module.prop` 时，模块的 `id` 回退为仓库名称。

## 仓库如何合并

- 只加载已启用的仓库，并且同时加载。
- 如果同一个 `id` 出现在多个仓库中，`versionCode` 最高的条目胜出。
- 列表按名称排序。
- 每个仓库在成功加载后会缓存在设备上。如果某个仓库无法访问，则使用缓存副本，并且应用会给出提示；如果没有缓存，则该仓库计为失败。
- 在 Store 中下拉可重新加载。搜索范围包括名称、id、作者、描述和类别。

## Store 列表

筛选：**All**、**Installed**、**Updates**。每张卡片上的标签：

| 标签 | 含义 |
| --- | --- |
| 类别、大小 | 来自仓库。 |
| **Installed**（蓝色） | 已安装该 id 的模块，且为最新。 |
| **Update**（绿色） | 仓库中的 `versionCode` 高于已安装的版本。 |
| **Reboot required**（琥珀色） | 自上次启动以来已安装或更新，尚未生效。 |

详情页显示已安装版本和最新版本，并提供 **Install**、**Update**、**Reinstall** 或 **Downgrade**（降级和重新安装会要求确认）以及 **Uninstall**。

## 安装和更新

1. zip 会带进度地下载到应用缓存，并在提供 `sha256` 时进行校验。
2. zip 必须包含 `module.prop`，否则安装会停止。
3. 应用会检测 root 管理器并使用它进行安装：Magisk（通过 Magisk 的 BusyBox 运行其 `install_module` 函数）、KernelSU（`ksud module install`）或 APatch（`apd module install`）。会实时显示安装日志，**导出日志** 会将其保存到 `Download/STingerLab-SN`。
4. 也可以通过 Modules 标签页的安装按钮从存储空间安装 zip，或用本应用打开 `.zip` 文件进行安装（会先要求确认）。

### 安装之后

安装或更新模块并不会使其生效。模块会被暂存，只有重启后才开始工作。因此，在设备重启之前：

- 该模块会在 Modules 列表（列表和网格视图，所有标签页）、Store 及其详情页中标记为 **Reboot required**；
- 其 **WebUI** 和 **Action** 会被阻止。打开任意一个都会显示 “Reboot required” 消息，并提供 **Reboot now** 选项。这同样适用于主屏幕快捷方式，以及从其他模块的 `action.sh` 打开的 WebUI；
- 安装界面有一个 **Reboot** 按钮。

该标记会在下次启动后自动消失。它读取的是模块管理器放在模块文件夹中的 `update` 文件（以及 `/data/adb/modules_update` 中的暂存副本）；无需向 `module.prop` 或 `modules.json` 添加任何内容。早于当前启动的标记会被忽略。

如果你的模块有 WebUI 或 `action.sh`，请在其描述或更新日志中说明：首次安装后以及每次更新后都需要重启。

### 移除

**Uninstall** 只是安排移除：模块会显示为等待移除，并在下次重启时被删除，在此之前你可以取消。对于已安装但从未重启过的模块，对话框会提示它尚未被激活，并将在下次重启时移除。

启用或停用模块同样需要重启才能生效，但在重启之前，模块会继续像以前一样工作。

## 模块脚本

安装脚本、`action.sh` 和 WebUI 命令会获得 [README](README.zh-CN.md#模块脚本) 中列出的 `STINGERLAB*` 变量。模块可以自带横幅和图标，参见[横幅和图标](README.zh-CN.md#横幅和图标)。

## 创建商店仓库

默认的 [STingerLab-SN Store](https://github.com/dnascorpionofficial/STingerLab-SN-Store) 由 GitHub Action 根据一份简单的 GitHub 仓库列表（`repos.txt`，每行一个，可在 `|` 之后附带可选类别）生成。它会从每个仓库的 release 中填充版本、大小、校验和与 release 说明，因此 `modules.json` 从不需要手动编辑。你可以对自己的商店采用同样的方式，也可以按照上述格式自己编写 `modules.json`。

## 经验法则

- 让 `id` 与 `module.prop` 保持一致，并在每次发布时提高 `versionCode`，否则更新标签永远不会出现。
- 对于自己托管的 zip，务必提供 `sha256`。
- 使用指向 zip 的直接下载链接。重定向会被跟随。
- 保持文件小巧：每次加载 Store 时都会完整下载它。
