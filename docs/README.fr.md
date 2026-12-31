# STingerLab-SN

[English](../README.md) | [العربية](README.ar.md) | **Français** | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

Un gestionnaire de modules pour Magisk, KernelSU et APatch avec un hôte [KernelSU WebUI](https://kernelsu.org/guide/module-webui.html) intégré.

## Aperçu

- **Modules :** tous les modules installés dans une seule liste. Activez, désactivez, désinstallez, épinglez, masquez et ouvrez la WebUI.
- **Store :** parcourez les dépôts, installez et mettez à jour les modules. Format des dépôts : [Format de fichier](REPOSITORY.fr.md#format-de-fichier).
- **Installer :** installation depuis un dépôt, depuis le stockage ou depuis un lien, avec un journal d'installation en direct que vous pouvez exporter dans un fichier `.log` (les exécutions d'Action aussi). Un module fraîchement installé ou mis à jour est marqué **Reboot required** et sa WebUI ainsi que son Action restent bloquées jusqu'au redémarrage (voir [Après l'installation](REPOSITORY.fr.md#après-linstallation)).
- **WebUI :** console par module, explorateur de fichiers, éditeur et rechargement en direct. L'hôte est construit à partir de mon propre [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN).

## Scripts de module

Ces variables sont exportées vers les scripts d'installation, `action.sh` et les commandes de la WebUI :

| Variable | Valeur |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | nom de version de l'application, p. ex. `1.0` |
| `STINGERLAB_VER_CODE` | code de version de l'application |
| `STINGERLAB_WEBUI` | composant d'activité de la WebUI, p. ex. `scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity` |

Ouvrez la WebUI propre à un module depuis `action.sh`. `id` correspond à la ligne `id=` de `module.prop` ; `name` est facultatif et ne définit que le titre :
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

Dans STingerLab-SN, le composant provient de `STINGERLAB_WEBUI`. Ailleurs, il se rabat sur l'application installée, et si elle n'est pas installée, le script continue simplement.

- Alternatives à `-e id` : `-e modid`, `-e module_id`, `-e MOD_ID`, `-e moduleId`
- Alternatives à `-e name` : `-e modname`, `-e module_name`, `-e MOD_NAME`, `-e moduleName`
- Les clés ne sont pas sensibles à la casse et `_` est ignoré.

Placez ceci avant toute vérification qui quitte prématurément, comme `[ -n "$MAGISKTMP" ] || exit 0`

## Bannière et icône

À définir pour chaque module dans sa feuille de paramètres, ou à fournir avec le module :

- Bannière : `banner=` ou `cover=` dans `module.prop`, ou une image `banner`/`cover` dans le dossier du module ou dans `webroot`.
- Icône : `icon=` dans `module.prop`, ou une image `icon` dans le dossier du module ou dans `webroot`.

## Traduction

L'anglais (`app/src/main/res/values/strings.xml`) est la source. Tout se trouve dans un seul script.

Ajouter une langue (ou poursuivre une langue inachevée) :

```
python3 scripts/language_extension.py --add
```

Modifier une traduction existante :

```
python3 scripts/language_extension.py --edit
```

Vérifier que toutes les chaînes sont correctes :

```
python3 scripts/language_extension.py --check
```

Sans option : choisir 1 / 2 / 3 dans un menu :

```
python3 scripts/language_extension.py
```

La CI exécute `--check --warn-only`, qui signale les problèmes sous forme d'avertissements sans faire échouer la compilation.

## Versions officielles

Chaque version officielle est signée avec la même clé. Téléchargez les versions uniquement depuis la [page des versions](https://github.com/dnascorpionofficial/STingerLab-SN/releases).

**Clé de signature (SHA-256)**

```
6540005f89815bca5e410e18be70a90ca5b5fcfc60328c24fcae1495e8fa2af6
```

<details>
<summary><b>Comment vérifier un APK</b></summary>

1. Exécutez `apksigner verify --print-certs "/path/to/app.apk"`.
2. Comparez la ligne `certificate SHA-256 digest` avec la clé de signature ci-dessus.
3. Si elle ne correspond pas, ce n'est pas une version officielle.

</details>
