# Dépôts

README: [English](../README.md) | [العربية](README.ar.md) | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

REPOSITORY: [English](REPOSITORY.md) | [العربية](REPOSITORY.ar.md) | **Français** | [日本語](REPOSITORY.ja.md) | [Polski](REPOSITORY.pl.md) | [Português (Brasil)](REPOSITORY.pt-BR.md) | [Português (Portugal)](REPOSITORY.pt-PT.md) | [简体中文](REPOSITORY.zh-CN.md)

L'onglet **Store** de STingerLab-SN liste les modules provenant d'un ou plusieurs dépôts. Cette page décrit ce que l'application lit, comment elle fusionne les dépôts, et ce qui se passe lorsque vous installez, mettez à jour ou supprimez un module. Elle est rédigée d'après le code source de l'application (`app/src/main/java/scorpion/stingerlab/sn/store/`).

## Dépôt par défaut

STingerLab-SN est livré avec un dépôt intégré :

| Nom | Lien |
| --- | --- |
| STingerLab-SN Store | `https://github.com/dnascorpionofficial/STingerLab-SN-Store/blob/main/modules/modules.json` |

- Il est toujours la première entrée de **Store → Repositories** et est marqué **Default**.
- Il ne peut pas être supprimé. Vous pouvez le désactiver avec son interrupteur, puis le réactiver à tout moment.
- Ajouter à nouveau le même lien (le lien `blob`, le lien brut ou le simple lien du dépôt GitHub) est refusé avec « Already added ».
- Le désactiver masque seulement ses modules dans le Store. Les modules déjà installés restent installés.

## Ajouter un dépôt

Ouvrez **Store → Repositories**, collez un lien et touchez **Add repository**. L'application télécharge et vérifie d'abord le lien, et ne l'enregistre que si au moins un module est trouvé. Liens acceptés :

| Lien | Ce que fait l'application |
| --- | --- |
| Lien direct vers un fichier JSON, p. ex. `https://example.com/modules.json` | Lit ce fichier. |
| Lien vers un fichier GitHub, `https://github.com/user/repo/blob/branch/path/modules.json` | Converti en lien `raw.githubusercontent.com` correspondant. |
| Lien vers un dépôt GitHub, `https://github.com/user/repo` | Lit `modules.json` sur la branche par défaut. S'il n'y en a pas, traite le dépôt comme un **module unique** et lit sa dernière release GitHub (voir [plus bas](#dépôts-github-à-module-unique)). |

Les liens sans `https://` se le voient ajouter. Seuls les liens `http` et `https` fonctionnent. Chaque dépôt a son propre interrupteur et un bouton de suppression (sauf le dépôt par défaut).

## Format de fichier

Un dépôt est un fichier JSON, généralement nommé `modules.json`. Il est limité à 8 Mo.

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

### Champs du dépôt

| Champ | Remarques |
| --- | --- |
| `name` | Affiché dans la liste des dépôts et sur la page de détail de chaque module. À défaut, le nom d'hôte du lien est utilisé. |
| `modules` | Tableau de modules. Un simple tableau JSON de modules (sans objet englobant) est aussi accepté. |

### Champs du module

| Champ | Requis | Remarques |
| --- | --- | --- |
| `id` | oui | Doit correspondre à l'`id` du `module.prop` du module. Lettres, chiffres, `.`, `_` et `-`, jusqu'à 128 caractères. Les modules avec un autre id sont ignorés. L'application associe les modules installés au Store grâce à cet id. |
| `name` | non | Vaut `id` par défaut. |
| `author` | non | |
| `description` | non | `desc` est aussi accepté. |
| `icon` | non | Lien vers une image. Pendant le chargement, la carte affiche les initiales du module. |
| `homepage` | non | `website` est aussi accepté. S'ouvre depuis la page de détail. |
| `license` | non | Affichée sur la page de détail. |
| `category` | non | Affichée comme une puce sur la carte et utilisée par la recherche. |
| `stars` | non | Nombre affiché avec une étoile sur la carte. |
| `updateJson` | non | JSON de mise à jour Magisk standard (voir [plus bas](#updatejson)). Utilisé quand `versions` est vide. |
| `versions` | non | Liste de versions. |

Un module peut aussi être écrit à plat, avec `version`, `versionCode` et `zipUrl` (ou `url`) directement sur le module au lieu de `versions`.

### Champs de version

| Champ | Requis | Remarques |
| --- | --- | --- |
| `zipUrl` | oui | Lien vers le zip du module. `url` est aussi accepté. Une version sans lien est ignorée. |
| `versionCode` | recommandé | Entier. Il détermine quelle version est la plus récente et si une mise à jour est disponible. S'il est absent, il vaut `0`. |
| `version` | non | Texte affiché à l'utilisateur. Vaut le `versionCode` par défaut. |
| `changelog` | non | Soit le texte lui-même, soit un lien vers un fichier texte/Markdown. Un lien est affiché comme lien ; le texte est affiché sur la page de détail en Markdown GitHub : titres, listes, listes de tâches, tableaux, blocs de code, citations, alertes comme `> [!TIP]`, sections repliables `<details>`, images, liens `@user` et `#123` et codes `:emoji:`. Les liens et images relatifs sont résolus par rapport à `homepage` lorsque c'est un dépôt GitHub. |
| `changelogUrl` | non | Lien vers le journal des modifications complet, par exemple la page de la release. |
| `size` | non | Taille du zip en octets. Affichée sur la carte. |
| `sha256` | non | Somme de contrôle hexadécimale en minuscules. Si elle est définie, le fichier téléchargé est vérifié et supprimé s'il ne correspond pas ; l'installation s'arrête avec une erreur de somme de contrôle. |
| `timestamp` | non | Date de publication. Les millisecondes comme les secondes fonctionnent. Affichée comme date sur la carte. |

Les liens relatifs (`icon`, `homepage`, `zipUrl`, `changelog`, `changelogUrl`, `updateJson`) sont résolus par rapport à l'adresse du fichier du dépôt.

### `updateJson`

Si un module n'a pas de `versions` mais un lien `updateJson`, l'application lit la dernière version depuis ce fichier au chargement du Store (délai court, limite de 256 Ko). Il utilise les mêmes champs qu'une version : `version`, `versionCode`, `zipUrl`, `changelog`. Si le lien ne peut pas être lu, le module n'a aucune version installable.

## Dépôts GitHub à module unique

Si un lien GitHub n'a pas de `modules.json`, l'application construit un catalogue d'un seul module à partir de la **dernière release** du dépôt :

- le fichier `.zip` de la release qui correspond à l'ABI de l'appareil est le téléchargement (la release doit en avoir un) : une ABI dans le nom du fichier (`arm64`, `aarch64`, `armv7`, `armv7a`, `armeabi`, `arm32`, `x86_64`, `x86-64`, `x64`, `amd64`, `x86`, `i386`, `i686`, `riscv64`) est comparée à l'appareil, un zip sans ABI est considéré comme universel, les autres ABI viennent en dernier et les builds `debug` après les builds release ;
- un nom d'ABI n'est reconnu que s'il est isolé dans le nom du fichier, sans tenir compte de la casse, avec de chaque côté un caractère non alphanumérique (comme `-`, `_` ou `.`) ou le début ou la fin du nom : `module-arm64-v8a.zip` correspond, `module-arm64v8a.zip` non ;
- `id`, `name`, `author`, `description`, `version`, `versionCode` et `updateJson` sont lus depuis `module.prop` au tag de la release (ou sur la branche par défaut) ;
- les notes de version deviennent le journal des modifications, la date de publication devient la date, et l'empreinte (digest) de l'asset GitHub devient le `sha256` lorsqu'elle est disponible.

L'`id` du module revient au nom du dépôt lorsque `module.prop` ne peut pas être lu.

## Comment les dépôts sont combinés

- Seuls les dépôts activés sont chargés, tous en même temps.
- Si le même `id` apparaît dans plusieurs dépôts, l'entrée avec le `versionCode` le plus élevé l'emporte.
- La liste est triée par nom.
- Chaque dépôt est mis en cache sur l'appareil après un chargement réussi. Si un dépôt est inaccessible, la copie en cache est utilisée et l'application l'indique ; s'il n'y a pas de cache, le dépôt est compté comme échoué.
- Tirez vers le bas dans le Store pour recharger. La recherche porte sur le nom, l'id, l'auteur, la description et la catégorie.

## Liste du Store

Filtres : **All**, **Installed**, **Updates**. Puces sur chaque carte :

| Puce | Signification |
| --- | --- |
| Catégorie, taille | Provient du dépôt. |
| **Installed** (bleu) | Un module avec cet id est installé et à jour. |
| **Update** (vert) | Le dépôt a un `versionCode` supérieur à celui du module installé. |
| **Reboot required** (ambre) | Installé ou mis à jour depuis le dernier démarrage ; pas encore actif. |

La page de détail affiche les versions installée et la plus récente, et propose **Install**, **Update**, **Reinstall** ou **Downgrade** (les rétrogradations et réinstallations demandent confirmation) ainsi que **Uninstall**.

## Installation et mise à jour

1. Le zip est téléchargé dans le cache de l'application, avec progression, et vérifié par rapport à `sha256` s'il est fourni.
2. Le zip doit contenir un `module.prop`, sinon l'installation s'arrête.
3. L'application détecte le gestionnaire root et installe avec lui : Magisk (sa fonction `install_module`, exécutée via le BusyBox de Magisk), KernelSU (`ksud module install`) ou APatch (`apd module install`). Le journal d'installation en direct est affiché, et **Exporter le journal** l'enregistre dans `Download/STingerLab-SN`.
4. Un zip peut aussi être installé depuis le stockage avec le bouton d'installation de l'onglet Modules, ou en ouvrant un fichier `.zip` avec l'application (elle demande d'abord confirmation).

### Après l'installation

Installer ou mettre à jour un module ne l'active pas. Le module est préparé (staged) et ne fonctionne qu'après un redémarrage. Donc, tant que l'appareil n'a pas redémarré :

- le module est marqué **Reboot required** dans la liste Modules (vue liste et grille, dans tous les onglets), dans le Store et sur sa page de détail ;
- sa **WebUI** et son **Action** sont bloquées. L'ouverture de l'une ou l'autre affiche un message « Reboot required » avec une option **Reboot now**. Cela couvre aussi les raccourcis de l'écran d'accueil et une WebUI ouverte depuis le `action.sh` d'un autre module ;
- l'écran d'installation comporte un bouton **Reboot**.

Le marquage disparaît de lui-même après le prochain démarrage. Il est lu depuis le fichier `update` que le gestionnaire de modules place dans le dossier du module (et la copie préparée dans `/data/adb/modules_update`) ; rien n'est à ajouter à `module.prop` ni à `modules.json`. Un marqueur plus ancien que le démarrage actuel est ignoré.

Si votre module a une WebUI ou un `action.sh`, indiquez dans sa description ou son journal des modifications qu'un redémarrage est nécessaire après la première installation et après chaque mise à jour.

### Suppression

**Uninstall** ne fait que planifier la suppression : le module apparaît comme en attente de suppression et est supprimé au prochain redémarrage, et vous pouvez l'annuler avant. Pour un module installé mais jamais redémarré, la boîte de dialogue indique qu'il n'a pas encore été activé et sera supprimé au prochain redémarrage.

Activer ou désactiver un module nécessite aussi un redémarrage pour prendre effet, mais le module continue de fonctionner comme avant jusqu'au redémarrage.

## Scripts de module

Les scripts d'installation, `action.sh` et les commandes de la WebUI reçoivent les variables `STINGERLAB*` listées dans le [README](README.fr.md#scripts-de-module). Un module peut fournir sa propre bannière et son icône, voir [Bannière et icône](README.fr.md#bannière-et-icône).

## Créer un dépôt de store

Le [STingerLab-SN Store](https://github.com/dnascorpionofficial/STingerLab-SN-Store) par défaut est généré par une GitHub Action à partir d'une simple liste (`repos.txt`) de dépôts GitHub, un par ligne, avec une catégorie facultative après un `|`. Il renseigne les versions, les tailles, les sommes de contrôle et les notes de version à partir des releases de chaque dépôt, si bien que `modules.json` n'est jamais modifié à la main. Vous pouvez employer la même approche pour votre propre store, ou écrire vous-même `modules.json` en suivant le format ci-dessus.

## Règles pratiques

- Gardez `id` identique à celui de `module.prop` et augmentez `versionCode` à chaque release, sinon la puce de mise à jour ne s'affichera jamais.
- Fournissez toujours `sha256` pour les zips que vous hébergez vous-même.
- Utilisez des liens de téléchargement directs vers le zip. Les redirections sont suivies.
- Gardez le fichier léger : il est téléchargé en entier à chaque chargement du Store.
