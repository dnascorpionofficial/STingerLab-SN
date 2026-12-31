# Repositórios

README: [English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

REPOSITORY: [English](REPOSITORY.md) | [العربية](REPOSITORY.ar.md) | [Français](REPOSITORY.fr.md) | [日本語](REPOSITORY.ja.md) | [Polski](REPOSITORY.pl.md) | **Português (Brasil)** | [Português (Portugal)](REPOSITORY.pt-PT.md) | [简体中文](REPOSITORY.zh-CN.md)

A aba **Store** do STingerLab-SN lista módulos de um ou mais repositórios. Esta página descreve o que o app lê, como ele combina os repositórios e o que acontece quando você instala, atualiza ou remove um módulo. Foi escrita a partir do código-fonte do app (`app/src/main/java/scorpion/stingerlab/sn/store/`).

## Repositório padrão

O STingerLab-SN já vem com um repositório embutido:

| Nome | Link |
| --- | --- |
| STingerLab-SN Store | `https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json` |

- Ele é sempre a primeira entrada em **Store → Repositories** e é marcado como **Default**.
- Não pode ser removido. Você pode desativá-lo com o seu botão de alternância e reativá-lo a qualquer momento.
- Adicionar o mesmo link novamente (o link `blob`, o link raw ou o link simples do repositório do GitHub) é rejeitado com "Already added".
- Desativá-lo apenas oculta seus módulos da Store. Os módulos que você já instalou continuam instalados.

## Adicionando um repositório

Abra **Store → Repositories**, cole um link e toque em **Add repository**. O app baixa e verifica o link primeiro e só o salva se pelo menos um módulo for encontrado. Links aceitos:

| Link | O que o app faz |
| --- | --- |
| Link direto para um arquivo JSON, p. ex. `https://example.com/modules.json` | Lê esse arquivo. |
| Link de arquivo do GitHub, `https://github.com/user/repo/blob/branch/path/modules.json` | Convertido para o link `raw.githubusercontent.com` correspondente. |
| Link de repositório do GitHub, `https://github.com/user/repo` | Lê o `modules.json` da branch padrão. Se não houver, trata o repositório como um **módulo único** e lê sua última release do GitHub (veja [abaixo](#repositórios-do-github-com-módulo-único)). |

Links sem `https://` recebem o prefixo automaticamente. Somente links `http` e `https` funcionam. Cada repositório tem seu próprio botão de alternância e um botão de remover (exceto o padrão).

## Formato do arquivo

Um repositório é um arquivo JSON, geralmente chamado `modules.json`. Ele é limitado a 8 MB.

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
| `name` | Exibido na lista de repositórios e na página de detalhes de cada módulo. Se ausente, usa o nome do host do link. |
| `modules` | Array de módulos. Um array JSON simples de módulos (sem objeto envolvente) também é aceito. |

### Campos do módulo

| Campo | Obrigatório | Observações |
| --- | --- | --- |
| `id` | sim | Deve ser igual ao `id` do `module.prop` do módulo. Letras, dígitos, `.`, `_` e `-`, até 128 caracteres. Módulos com outro id são ignorados. O app associa os módulos instalados à Store por este id. |
| `name` | não | O padrão é o `id`. |
| `author` | não | |
| `description` | não | `desc` também é aceito. |
| `icon` | não | Link de imagem. Enquanto carrega, o card mostra as iniciais do módulo. |
| `homepage` | não | `website` também é aceito. Abre a partir da página de detalhes. |
| `license` | não | Exibida na página de detalhes. |
| `category` | não | Exibida como um chip no card e usada na busca. |
| `stars` | não | Número exibido com uma estrela no card. |
| `updateJson` | não | JSON de atualização padrão do Magisk (veja [abaixo](#updatejson)). Usado quando `versions` está vazio. |
| `versions` | não | Lista de versões. |

Um módulo também pode ser escrito de forma plana, com `version`, `versionCode` e `zipUrl` (ou `url`) diretamente no módulo em vez de em `versions`.

### Campos da versão

| Campo | Obrigatório | Observações |
| --- | --- | --- |
| `zipUrl` | sim | Link para o zip do módulo. `url` também é aceito. Uma versão sem link é ignorada. |
| `versionCode` | recomendado | Inteiro. Decide qual versão é a mais recente e se há atualização disponível. Se estiver ausente, conta como `0`. |
| `version` | não | Texto exibido ao usuário. O padrão é o `versionCode`. |
| `changelog` | não | O próprio texto ou um link para um arquivo de texto/Markdown. Um link é exibido como link; o texto é exibido na página de detalhes como Markdown do GitHub: títulos, listas, listas de tarefas, tabelas, blocos de código, citações, alertas como `> [!TIP]`, seções recolhíveis `<details>`, imagens, links `@user` e `#123` e códigos `:emoji:`. Links e imagens relativos são resolvidos em relação ao `homepage` quando ele é um repositório do GitHub. |
| `changelogUrl` | não | Link para o changelog completo, por exemplo a página da release. |
| `size` | não | Tamanho do zip em bytes. Exibido no card. |
| `sha256` | não | Checksum hexadecimal em minúsculas. Se definido, o arquivo baixado é verificado e descartado se não corresponder; a instalação é interrompida com um erro de checksum. |
| `timestamp` | não | Data de lançamento. Milissegundos e segundos funcionam. Exibido como data no card. |

Links relativos (`icon`, `homepage`, `zipUrl`, `changelog`, `changelogUrl`, `updateJson`) são resolvidos em relação ao endereço do arquivo do repositório.

### `updateJson`

Se um módulo não tem `versions` mas tem um link `updateJson`, o app lê a versão mais recente desse arquivo quando a Store carrega (timeout curto, limite de 256 KB). Ele usa os mesmos campos de uma versão: `version`, `versionCode`, `zipUrl`, `changelog`. Se o link não puder ser lido, o módulo não tem versão instalável.

## Repositórios do GitHub com módulo único

Se um link do GitHub não tem `modules.json`, o app monta um catálogo de um único módulo a partir da **última release** do repositório:

- o asset `.zip` da release que corresponde à ABI do dispositivo é o download (a release precisa ter um): uma ABI no nome do arquivo (`arm64`, `aarch64`, `armv7`, `armv7a`, `armeabi`, `arm32`, `x86_64`, `x86-64`, `x64`, `amd64`, `x86`, `i386`, `i686`, `riscv64`) é comparada com o dispositivo, um zip sem ABI conta como universal, as outras ABIs ficam por último e os builds `debug` depois dos builds release;
- um nome de ABI só é reconhecido quando aparece isolado no nome do arquivo, sem diferenciar maiúsculas de minúsculas, com um caractere não alfanumérico (como `-`, `_` ou `.`) ou o início ou o fim do nome de cada lado: `module-arm64-v8a.zip` corresponde, `module-arm64v8a.zip` não;
- `id`, `name`, `author`, `description`, `version`, `versionCode` e `updateJson` são lidos do `module.prop` na tag da release (ou na branch padrão);
- as notas da release viram o changelog, a hora de publicação vira a data e o digest do asset do GitHub vira o `sha256` quando disponível.

O `id` do módulo volta a ser o nome do repositório quando o `module.prop` não pode ser lido.

## Como os repositórios são combinados

- Somente repositórios ativados são carregados, todos ao mesmo tempo.
- Se o mesmo `id` aparece em mais de um repositório, vence a entrada com o maior `versionCode`.
- A lista é ordenada por nome.
- Cada repositório é armazenado em cache no dispositivo após um carregamento bem-sucedido. Se um repositório não puder ser acessado, a cópia em cache é usada e o app avisa; se não houver cache, o repositório é contado como falho.
- Puxe para baixo na Store para recarregar. A busca olha o nome, o id, o autor, a descrição e a categoria.

## Lista da Store

Filtros: **All**, **Installed**, **Updates**. Chips em cada card:

| Chip | Significado |
| --- | --- |
| Categoria, tamanho | Vêm do repositório. |
| **Installed** (azul) | Um módulo com esse id está instalado e atualizado. |
| **Update** (verde) | O repositório tem um `versionCode` maior que o do instalado. |
| **Reboot required** (âmbar) | Instalado ou atualizado desde a última inicialização; ainda não está ativo. |

A página de detalhes mostra as versões instalada e mais recente e oferece **Install**, **Update**, **Reinstall** ou **Downgrade** (downgrades e reinstalações pedem confirmação), além de **Uninstall**.

## Instalando e atualizando

1. O zip é baixado para o cache do app, com progresso, e verificado contra o `sha256`, se houver.
2. O zip deve conter um `module.prop`; caso contrário, a instalação é interrompida.
3. O app detecta o gerenciador de root e instala com ele: Magisk (sua função `install_module`, executada pelo BusyBox do Magisk), KernelSU (`ksud module install`) ou APatch (`apd module install`). O log de instalação em tempo real é exibido, e **Exportar log** o salva em `Download/STingerLab-SN`.
4. Um zip também pode ser instalado a partir do armazenamento com o botão de instalar na aba Modules, ou abrindo um arquivo `.zip` com o app (ele pede confirmação antes).

### Depois de instalar

Instalar ou atualizar um módulo não o ativa. O módulo fica preparado (staged) e só começa a funcionar após reiniciar. Portanto, até o dispositivo ser reiniciado:

- o módulo é marcado como **Reboot required** na lista de Modules (visualização em lista e em grade, em todas as abas), na Store e na sua página de detalhes;
- sua **WebUI** e sua **Action** ficam bloqueadas. Abrir qualquer uma delas mostra uma mensagem "Reboot required" com a opção **Reboot now**. Isso também vale para atalhos da tela inicial e para uma WebUI aberta a partir do `action.sh` de outro módulo;
- a tela de instalação tem um botão **Reboot**.

A marca some sozinha após a próxima inicialização. Ela é lida do arquivo `update` que o gerenciador de módulos coloca na pasta do módulo (e da cópia preparada em `/data/adb/modules_update`); nada precisa ser adicionado ao `module.prop` ou ao `modules.json`. Um marcador mais antigo que a inicialização atual é ignorado.

Se o seu módulo tem uma WebUI ou um `action.sh`, diga na descrição ou no changelog que é necessário reiniciar após a primeira instalação e após cada atualização.

### Removendo

**Uninstall** apenas agenda a remoção: o módulo aparece como pendente de remoção e é excluído na próxima reinicialização, e você pode cancelar antes disso. Para um módulo que foi instalado mas nunca reiniciado, a caixa de diálogo informa que ele ainda não foi ativado e será removido na próxima reinicialização.

Ativar ou desativar um módulo também exige reiniciar para ter efeito, mas o módulo continua funcionando como antes até você reiniciar.

## Scripts de módulo

Os scripts de instalação, o `action.sh` e os comandos da WebUI recebem as variáveis `STINGERLAB*` listadas no [README](README.pt-BR.md#scripts-de-módulo). Um módulo pode distribuir seu próprio banner e ícone, veja [Banner e ícone](README.pt-BR.md#banner-e-ícone).

## Criando um repositório de store

A [STingerLab-SN Store](https://github.com/dnascorpionofficial/STingerLab-SN-Store) padrão é gerada por uma GitHub Action a partir de uma lista simples (`repos.txt`) de repositórios do GitHub, um por linha, com uma categoria opcional após um `|`. Ela preenche versões, tamanhos, checksums e as notas de release a partir das releases de cada repositório, de modo que o `modules.json` nunca é editado à mão. Você pode usar a mesma abordagem para a sua própria store, ou escrever o `modules.json` você mesmo seguindo o formato acima.

## Regras práticas

- Mantenha o `id` idêntico ao do `module.prop` e aumente o `versionCode` a cada release; caso contrário, o chip de atualização nunca aparece.
- Sempre informe o `sha256` para zips hospedados por você.
- Use links de download direto para o zip. Redirecionamentos são seguidos.
- Mantenha o arquivo pequeno: ele é baixado por inteiro toda vez que a Store carrega.
