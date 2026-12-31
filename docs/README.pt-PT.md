# STingerLab-SN

[English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | **Português (Portugal)** | [简体中文](README.zh-CN.md)

Um gestor de módulos para Magisk, KernelSU e APatch com um host de [KernelSU WebUI](https://kernelsu.org/guide/module-webui.html) integrado.

## Visão geral

- **Modules:** todos os módulos instalados numa única lista. Ative, desative, desinstale, fixe, oculte e abra a WebUI.
- **Store:** navegue pelos repositórios, instale e atualize módulos. Formato dos repositórios: [Formato do ficheiro](REPOSITORY.pt-PT.md#formato-do-ficheiro).
- **Installer:** instale a partir de um repositório, do armazenamento ou de uma ligação, com registo de instalação em tempo real que pode ser exportado como ficheiro `.log` (execuções de Action também). Um módulo acabado de instalar ou atualizar é marcado como **Reboot required**, e a sua WebUI e Action ficam bloqueadas até reiniciar (veja [Depois de instalar](REPOSITORY.pt-PT.md#depois-de-instalar)).
- **WebUI:** consola por módulo, gestor de ficheiros, editor e recarregamento em tempo real. O host é construído a partir do meu próprio [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN).

## Scripts de módulo

Estas variáveis são exportadas para os scripts de instalação, para o `action.sh` e para os comandos da WebUI:

| Variável | Valor |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | nome da versão da aplicação, p. ex. `1.0` |
| `STINGERLAB_VER_CODE` | código de versão da aplicação |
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

Dentro do STingerLab-SN, o componente vem de `STINGERLAB_WEBUI`. Em qualquer outro lado, recorre à aplicação instalada e, se a aplicação não estiver instalada, o script simplesmente continua.

- Alternativas a `-e id`: `-e modid`, `-e module_id`, `-e MOD_ID`, `-e moduleId`
- Alternativas a `-e name`: `-e modname`, `-e module_name`, `-e MOD_NAME`, `-e moduleName`
- As chaves não distinguem maiúsculas de minúsculas e `_` é ignorado.

Coloque isto antes de qualquer verificação que termine cedo, como `[ -n "$MAGISKTMP" ] || exit 0`

## Banner e ícone

Defina por módulo na respetiva folha de definições, ou distribua-os juntamente com o módulo:

- Banner: `banner=` ou `cover=` no `module.prop`, ou uma imagem `banner`/`cover` na pasta do módulo ou em `webroot`.
- Ícone: `icon=` no `module.prop`, ou uma imagem `icon` na pasta do módulo ou em `webroot`.

## Tradução

O inglês (`app/src/main/res/values/strings.xml`) é a fonte. Tudo fica num único script.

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

Sem opção: escolha 1 / 2 / 3 num menu:

```
python3 scripts/language_extension.py
```

A CI executa `--check --warn-only`, que relata problemas como avisos sem falhar a compilação.

## Versões oficiais

Todas as versões oficiais são assinadas com a mesma chave. Transfira as versões apenas a partir da [página de versões](https://github.com/dnascorpionofficial/STingerLab-SN/releases).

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
