# STingerLab-SN

[English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | **Português (Brasil)** | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

Um gerenciador de módulos para Magisk, KernelSU e APatch com um host de [KernelSU WebUI](https://kernelsu.org/guide/module-webui.html) integrado.

## Visão geral

- **Modules:** todos os módulos instalados em uma única lista. Ative, desative, desinstale, fixe, oculte e abra a WebUI.
- **Store:** navegue pelos repositórios, instale e atualize módulos. Formato dos repositórios: [Formato do arquivo](REPOSITORY.pt-BR.md#formato-do-arquivo).
- **Installer:** instale a partir de um repositório, do armazenamento ou de um link, com log de instalação em tempo real que pode ser exportado como arquivo `.log` (execuções de Action também). Um módulo recém-instalado ou atualizado é marcado como **Reboot required**, e sua WebUI e Action ficam bloqueadas até você reiniciar (veja [Depois de instalar](REPOSITORY.pt-BR.md#depois-de-instalar)).
- **WebUI:** console por módulo, gerenciador de arquivos, editor e recarregamento em tempo real. O host é construído a partir do meu próprio [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN).

## Scripts de módulo

Estas variáveis são exportadas para os scripts de instalação, para o `action.sh` e para os comandos da WebUI:

| Variável | Valor |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | nome da versão do app, p. ex. `1.0` |
| `STINGERLAB_VER_CODE` | código da versão do app |
| `STINGERLAB_WEBUI` | componente de activity da WebUI, p. ex. `scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity` |

Abra a WebUI de um módulo a partir do `action.sh`. `id` é a linha `id=` do `module.prop`; `name` é opcional e define apenas o título:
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

Dentro do STingerLab-SN, o componente vem de `STINGERLAB_WEBUI`. Em qualquer outro lugar, recorre ao app instalado e, se o app não estiver instalado, o script simplesmente continua.

- Alternativas a `-e id`: `-e modid`, `-e module_id`, `-e MOD_ID`, `-e moduleId`
- Alternativas a `-e name`: `-e modname`, `-e module_name`, `-e MOD_NAME`, `-e moduleName`
- As chaves não diferenciam maiúsculas de minúsculas e `_` é ignorado.

Coloque isto antes de qualquer verificação que encerre cedo, como `[ -n "$MAGISKTMP" ] || exit 0`

## Banner e ícone

Defina por módulo na sua folha de configurações, ou distribua-os junto com o módulo:

- Banner: `banner=` ou `cover=` no `module.prop`, ou uma imagem `banner`/`cover` na pasta do módulo ou em `webroot`.
- Ícone: `icon=` no `module.prop`, ou uma imagem `icon` na pasta do módulo ou em `webroot`.

## Tradução

O inglês (`app/src/main/res/values/strings.xml`) é a fonte. Tudo fica em um único script.

Adicionar um idioma (ou continuar um inacabado):

```
python3 scripts/language_extension.py --add
```

Editar uma tradução existente:

```
python3 scripts/language_extension.py --edit
```

Verificar se todas as strings estão corretas:

```
python3 scripts/language_extension.py --check
```

Sem opção: escolha 1 / 2 / 3 em um menu:

```
python3 scripts/language_extension.py
```

A CI executa `--check --warn-only`, que relata problemas como avisos sem falhar a compilação.

## Versões oficiais

Toda versão oficial é assinada com a mesma chave. Baixe as versões somente na [página de versões](https://github.com/dnascorpionofficial/STingerLab-SN/releases).

**Chave de assinatura (SHA-256)**

```
6540005f89815bca5e410e18be70a90ca5b5fcfc60328c24fcae1495e8fa2af6
```

<details>
<summary><b>Como verificar um APK</b></summary>

1. Execute `apksigner verify --print-certs "/path/to/app.apk"`.
2. Compare a linha `certificate SHA-256 digest` com a chave de assinatura acima.
3. Se não corresponder, não é uma versão oficial.

</details>
