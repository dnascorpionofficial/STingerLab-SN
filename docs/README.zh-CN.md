# STingerLab-SN

[English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | **简体中文**

适用于 Magisk、KernelSU 和 APatch 的模块管理器，内置 [KernelSU WebUI](https://kernelsu.org/guide/module-webui.html) 宿主。

## 概览

- **Modules：** 在一个列表中显示所有已安装的模块。可启用、停用、卸载、置顶、隐藏，并打开 WebUI。
- **Store：** 浏览仓库，安装和更新模块。仓库格式：[文件格式](REPOSITORY.zh-CN.md#文件格式)。
- **Installer：** 从仓库、存储空间或链接安装，并实时显示安装日志，日志可导出为 `.log` 文件（Action 运行也支持）。刚安装或更新的模块会标记为 **Reboot required**，在重启之前其 WebUI 和 Action 会保持被阻止状态（参见 [安装之后](REPOSITORY.zh-CN.md#安装之后)）。
- **WebUI：** 每个模块独立的控制台、文件浏览器、编辑器和实时重载。宿主基于我自己的 [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN) 构建。

## 模块脚本

以下变量会导出给安装脚本、`action.sh` 和 WebUI 命令：

| 变量 | 值 |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | 应用版本名，例如 `1.0` |
| `STINGERLAB_VER_CODE` | 应用版本号 |
| `STINGERLAB_WEBUI` | WebUI Activity 组件，例如 `scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity` |

在 `action.sh` 中打开模块自己的 WebUI。`id` 是 `module.prop` 中的 `id=` 行；`name` 为可选项，仅用于设置标题：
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

在 STingerLab-SN 内，组件取自 `STINGERLAB_WEBUI`。在其他环境中则回退到已安装的应用；如果未安装该应用，脚本将直接继续执行。

- `-e id` 的替代写法：`-e modid`、`-e module_id`、`-e MOD_ID`、`-e moduleId`
- `-e name` 的替代写法：`-e modname`、`-e module_name`、`-e MOD_NAME`、`-e moduleName`
- 键名不区分大小写，并忽略 `_`。

请将其放在任何会提前退出的检查之前，例如 `[ -n "$MAGISKTMP" ] || exit 0`

## 横幅和图标

可在每个模块的设置面板中设置，或随模块一起提供：

- 横幅：`module.prop` 中的 `banner=` 或 `cover=`，或模块文件夹或 `webroot` 中的 `banner`/`cover` 图片。
- 图标：`module.prop` 中的 `icon=`，或模块文件夹或 `webroot` 中的 `icon` 图片。

## 翻译

英语（`app/src/main/res/values/strings.xml`）为源语言。所有操作都在一个脚本中完成。

添加语言（或继续未完成的语言）：

```
python3 scripts/language_extension.py --add
```

编辑现有翻译：

```
python3 scripts/language_extension.py --edit
```

检查所有字符串是否正常：

```
python3 scripts/language_extension.py --check
```

不带参数：从菜单中选择 1 / 2 / 3：

```
python3 scripts/language_extension.py
```

CI 会运行 `--check --warn-only`，将问题作为警告报告，而不会导致构建失败。

## 官方构建

所有官方发布版本都使用同一密钥签名。请只从[发布页面](https://github.com/dnascorpionofficial/STingerLab-SN/releases)下载。

**签名密钥 (SHA-256)**

```
6540005f89815bca5e410e18be70a90ca5b5fcfc60328c24fcae1495e8fa2af6
```

<details>
<summary><b>如何验证 APK</b></summary>

1. 运行 `apksigner verify --print-certs "/path/to/app.apk"`。
2. 将 `certificate SHA-256 digest` 行与上面的签名密钥进行比较。
3. 如果不一致，则不是官方构建。

</details>
