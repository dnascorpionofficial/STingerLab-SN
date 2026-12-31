# Repositórios

README: [English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

REPOSITORY: [English](REPOSITORY.md) | [العربية](REPOSITORY.ar.md) | [Français](REPOSITORY.fr.md) | [日本語](REPOSITORY.ja.md) | [Polski](REPOSITORY.pl.md) | [Português (Brasil)](REPOSITORY.pt-BR.md) | **Português (Portugal)** | [简体中文](REPOSITORY.zh-CN.md)

O separador **Store** do STingerLab-SN lista módulos de um ou mais repositórios. Esta página descreve o que a aplicação lê, como combina os repositórios e o que acontece quando instala, atualiza ou remove um módulo. Foi escrita a partir do código-fonte da aplicação (`app/src/main/java/scorpion/stingerlab/sn/store/`).

## Repositório predefinido

O STingerLab-SN já vem com um repositório integrado:

| Nome | Link |
| --- | --- |
| STingerLab-SN Store | `https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json` |

- É sempre a primeira entrada em **Store → Repositories** e está marcado como **Default**.
- Não pode ser removido. Pode desativá-lo com o respetivo botão de alternância e reativá-lo a qualquer momento.
- Adicionar a mesma ligação novamente (a ligação `blob`, a ligação raw ou a ligação simples do repositório do GitHub) é rejeitado com "Already added".
- Desativá-lo apenas oculta os seus módulos da Store. Os módulos que já instalou continuam instalados.

## Adicionar um repositório

Abra **Store → Repositories**, cole uma ligação e toque em **Add repository**. A aplicação transfere e verifica a ligação primeiro e só a guarda se pelo menos um módulo for encontrado. Ligações aceites:

| Ligação | O que a aplicação faz |
| --- | --- |
| Ligação direta para um ficheiro JSON, p. ex. `https://example.com/modules.json` | Lê esse ficheiro. |
| Ligação de ficheiro do GitHub, `https://github.com/user/repo/blob/branch/path/modules.json` | Convertida para a ligação `raw.githubusercontent.com` correspondente. |
| Ligação de repositório do GitHub, `https://github.com/user/repo` | Lê o `modules.json` da branch predefinida. Se não existir, trata o repositório como um **módulo único** e lê a sua última release do GitHub (veja [abaixo](#repositórios-do-github-com-módulo-único)). |

As ligações sem `https://` recebem o prefixo automaticamente. Apenas funcionam ligações `http` e `https`. Cada repositório tem o seu próprio botão de alternância e um botão de remover (exceto o predefinido).

## Formato do ficheiro

Um repositório é um ficheiro JSON, geralmente chamado `modules.json`. Está limitado a 8 MB.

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

### Campos do repositório

| Campo | Observações |
| --- | --- |
| `name` | Mostrado na lista de repositórios e na página de detalhes de cada módulo. Se ausente, recorre ao nome do host da ligação. |
| `modules` | Array de módulos. Um array JSON simples de módulos (sem objeto envolvente) também é aceite. |

### Campos do módulo

| Campo | Obrigatório | Observações |
| --- | --- | --- |
| `id` | sim | Tem de ser igual ao `id` do `module.prop` do módulo. Letras, dígitos, `.`, `_` e `-`, até 128 caracteres. Módulos com outro id são ignorados. A aplicação associa os módulos instalados à Store por este id. |
| `name` | não | A predefinição é o `id`. |
| `author` | não | |
| `description` | não | `desc` também é aceite. |
| `icon` | não | Ligação de imagem. Enquanto carrega, o card mostra as iniciais do módulo. |
| `homepage` | não | `website` também é aceite. Abre a partir da página de detalhes. |
| `license` | não | Mostrada na página de detalhes. |
| `category` | não | Mostrada como um chip no card e usada na pesquisa. |
| `stars` | não | Número mostrado com uma estrela no card. |
| `updateJson` | não | JSON de atualização padrão do Magisk (veja [abaixo](#updatejson)). Usado quando `versions` está vazio. |
| `versions` | não | Lista de versões. |

Um módulo também pode ser escrito de forma plana, com `version`, `versionCode` e `zipUrl` (ou `url`) diretamente no módulo em vez de em `versions`.

### Campos da versão

| Campo | Obrigatório | Observações |
| --- | --- | --- |
| `zipUrl` | sim | Ligação para o zip do módulo. `url` também é aceite. Uma versão sem ligação é ignorada. |
| `versionCode` | recomendado | Inteiro. Decide qual a versão mais recente e se há atualização disponível. Se estiver ausente, conta como `0`. |
| `version` | não | Texto mostrado ao utilizador. A predefinição é o `versionCode`. |
| `changelog` | não | O próprio texto ou uma ligação para um ficheiro de texto/Markdown. Uma ligação é mostrada como ligação; o texto é mostrado na página de detalhes como Markdown do GitHub: títulos, listas, listas de tarefas, tabelas, blocos de código, citações, alertas como `> [!TIP]`, secções recolhíveis `<details>`, imagens, ligações `@user` e `#123` e códigos `:emoji:`. Ligações e imagens relativas são resolvidas em relação ao `homepage` quando este é um repositório do GitHub. |
| `changelogUrl` | não | Ligação para o changelog completo, por exemplo a página da release. |
| `size` | não | Tamanho do zip em bytes. Mostrado no card. |
| `sha256` | não | Checksum hexadecimal em minúsculas. Se definido, o ficheiro transferido é verificado e descartado se não corresponder; a instalação é interrompida com um erro de checksum. |
| `timestamp` | não | Data de lançamento. Milissegundos e segundos funcionam. Mostrado como data no card. |

As ligações relativas (`icon`, `homepage`, `zipUrl`, `changelog`, `changelogUrl`, `updateJson`) são resolvidas em relação ao endereço do ficheiro do repositório.

### `updateJson`

Se um módulo não tem `versions` mas tem uma ligação `updateJson`, a aplicação lê a versão mais recente desse ficheiro quando a Store carrega (tempo limite curto, limite de 256 KB). Usa os mesmos campos de uma versão: `version`, `versionCode`, `zipUrl`, `changelog`. Se a ligação não puder ser lida, o módulo não tem versão instalável.

## Repositórios do GitHub com módulo único

Se uma ligação do GitHub não tem `modules.json`, a aplicação monta um catálogo de um único módulo a partir da **última release** do repositório:

- o asset `.zip` da release que corresponde à ABI do dispositivo é a transferência (a release tem de ter um): uma ABI no nome do ficheiro (`arm64`, `aarch64`, `armv7`, `armv7a`, `armeabi`, `arm32`, `x86_64`, `x86-64`, `x64`, `amd64`, `x86`, `i386`, `i686`, `riscv64`) é comparada com o dispositivo, um zip sem ABI conta como universal, as outras ABIs ficam por último e as compilações `debug` depois das compilações release;
- um nome de ABI só é reconhecido quando aparece isolado no nome do ficheiro, sem distinguir maiúsculas de minúsculas, com um carácter não alfanumérico (como `-`, `_` ou `.`) ou o início ou o fim do nome de cada lado: `module-arm64-v8a.zip` corresponde, `module-arm64v8a.zip` não;
- `id`, `name`, `author`, `description`, `version`, `versionCode` e `updateJson` são lidos do `module.prop` na tag da release (ou na branch predefinida);
- as notas da release tornam-se o changelog, a hora de publicação torna-se a data e o digest do asset do GitHub torna-se o `sha256` quando disponível.

O `id` do módulo volta a ser o nome do repositório quando o `module.prop` não pode ser lido.

## Como os repositórios são combinados

- Apenas os repositórios ativados são carregados, todos ao mesmo tempo.
- Se o mesmo `id` aparece em mais do que um repositório, vence a entrada com o maior `versionCode`.
- A lista é ordenada por nome.
- Cada repositório fica em cache no dispositivo após um carregamento bem-sucedido. Se um repositório não puder ser acedido, é usada a cópia em cache e a aplicação avisa; se não houver cache, o repositório é contado como falhado.
- Puxe para baixo na Store para recarregar. A pesquisa olha o nome, o id, o autor, a descrição e a categoria.

## Lista da Store

Filtros: **All**, **Installed**, **Updates**. Chips em cada card:

| Chip | Significado |
| --- | --- |
| Categoria, tamanho | Vêm do repositório. |
| **Installed** (azul) | Um módulo com esse id está instalado e atualizado. |
| **Update** (verde) | O repositório tem um `versionCode` maior do que o do instalado. |
| **Reboot required** (âmbar) | Instalado ou atualizado desde o último arranque; ainda não está ativo. |

A página de detalhes mostra as versões instalada e mais recente e oferece **Install**, **Update**, **Reinstall** ou **Downgrade** (os downgrades e as reinstalações pedem confirmação), além de **Uninstall**.

## Instalar e atualizar

1. O zip é transferido para a cache da aplicação, com progresso, e verificado em relação ao `sha256`, se houver.
2. O zip tem de conter um `module.prop`; caso contrário, a instalação é interrompida.
3. A aplicação deteta o gestor de root e instala com ele: Magisk (a sua função `install_module`, executada através do BusyBox do Magisk), KernelSU (`ksud module install`) ou APatch (`apd module install`). É mostrado o registo de instalação em tempo real, e **Exportar registo** guarda-o em `Download/STingerLab-SN`.
4. Um zip também pode ser instalado a partir do armazenamento com o botão de instalar no separador Modules, ou ao abrir um ficheiro `.zip` com a aplicação (pede confirmação primeiro).

### Depois de instalar

Instalar ou atualizar um módulo não o ativa. O módulo fica preparado (staged) e só começa a funcionar depois de reiniciar. Por isso, até o dispositivo ser reiniciado:

- o módulo é marcado como **Reboot required** na lista de Modules (vista em lista e em grelha, em todos os separadores), na Store e na respetiva página de detalhes;
- a sua **WebUI** e a sua **Action** ficam bloqueadas. Abrir qualquer uma delas mostra uma mensagem "Reboot required" com a opção **Reboot now**. Isto também se aplica a atalhos do ecrã inicial e a uma WebUI aberta a partir do `action.sh` de outro módulo;
- o ecrã de instalação tem um botão **Reboot**.

A marca desaparece sozinha após o próximo arranque. É lida do ficheiro `update` que o gestor de módulos coloca na pasta do módulo (e da cópia preparada em `/data/adb/modules_update`); não é preciso adicionar nada ao `module.prop` ou ao `modules.json`. Um marcador mais antigo do que o arranque atual é ignorado.

Se o seu módulo tem uma WebUI ou um `action.sh`, diga na descrição ou no changelog que é necessário reiniciar após a primeira instalação e após cada atualização.

### Remover

**Uninstall** apenas agenda a remoção: o módulo aparece como pendente de remoção e é eliminado no próximo reinício, e pode cancelar antes disso. Para um módulo que foi instalado mas nunca reiniciado, a caixa de diálogo informa que ainda não foi ativado e será removido no próximo reinício.

Ativar ou desativar um módulo também exige reiniciar para ter efeito, mas o módulo continua a funcionar como antes até reiniciar.

## Scripts de módulo

Os scripts de instalação, o `action.sh` e os comandos da WebUI recebem as variáveis `STINGERLAB*` listadas no [README](README.pt-PT.md#scripts-de-módulo). Um módulo pode distribuir o seu próprio banner e ícone, veja [Banner e ícone](README.pt-PT.md#banner-e-ícone).

## Criar um repositório de store

A [STingerLab-SN Store](https://github.com/dnascorpionofficial/STingerLab-SN-Store) predefinida é gerada por uma GitHub Action a partir de uma lista simples (`repos.txt`) de repositórios do GitHub, um por linha, com uma categoria opcional após um `|`. Preenche versões, tamanhos, checksums e as notas de release a partir das releases de cada repositório, de modo que o `modules.json` nunca é editado à mão. Pode usar a mesma abordagem para a sua própria store, ou escrever o `modules.json` por si próprio seguindo o formato acima.

## Regras práticas

- Mantenha o `id` idêntico ao do `module.prop` e aumente o `versionCode` a cada release; caso contrário, o chip de atualização nunca aparece.
- Indique sempre o `sha256` para zips alojados por si.
- Use ligações de transferência direta para o zip. Os redirecionamentos são seguidos.
- Mantenha o ficheiro pequeno: é transferido por inteiro sempre que a Store carrega.
