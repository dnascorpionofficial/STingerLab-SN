# STingerLab-SN

[English](../README.md) | **العربية** | [Français](README.fr.md) | [日本語](README.ja.md) | [Polski](README.pl.md) | [Português (Brasil)](README.pt-BR.md) | [Português (Portugal)](README.pt-PT.md) | [简体中文](README.zh-CN.md)

مدير وحدات (Modules) لـ Magisk وKernelSU وAPatch مع مضيف [KernelSU WebUI](https://kernelsu.org/guide/module-webui.html) مدمج.

## نظرة عامة

- **Modules:** جميع الوحدات المثبّتة في قائمة واحدة. يمكنك التفعيل والتعطيل والإزالة والتثبيت في الأعلى والإخفاء وفتح WebUI.
- **Store:** تصفّح المستودعات، وثبّت الوحدات وحدّثها. صيغة المستودعات: [صيغة الملف](REPOSITORY.ar.md#صيغة-الملف).
- **Installer:** التثبيت من مستودع أو من وحدة التخزين أو من رابط مع سجل تثبيت مباشر يمكنك تصديره كملف `.log` (ويشمل ذلك تشغيل Action). تُوسَم الوحدة المثبّتة أو المحدّثة حديثًا بعلامة **Reboot required**، ويبقى WebUI وAction الخاصان بها محظورين حتى تعيد التشغيل (انظر [بعد التثبيت](REPOSITORY.ar.md#بعد-التثبيت)).
- **WebUI:** وحدة تحكم لكل وحدة، ومستعرض ملفات، ومحرّر، وإعادة تحميل مباشرة. المضيف مبني من مشروعي [KsuWebUI-SN](https://github.com/dnascorpionofficial/KsuWebUI-SN).

## سكربتات الوحدات

تُصدَّر هذه المتغيرات إلى سكربتات التثبيت و`action.sh` وأوامر WebUI:

| المتغير | القيمة |
| --- | --- |
| `STINGERLAB` | `true` |
| `STINGERLAB_VER` | اسم إصدار التطبيق، مثل `1.0` |
| `STINGERLAB_VER_CODE` | رمز إصدار التطبيق |
| `STINGERLAB_WEBUI` | مكوّن نشاط WebUI، مثل `scorpion.stingerlab.sn/scorpion.stingerlab.sn.WebUIActivity` |

افتح WebUI الخاص بوحدة ما من `action.sh`. المعرّف `id` هو سطر `id=` في `module.prop`؛ أما `name` فاختياري ويحدد العنوان فقط:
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

داخل STingerLab-SN يأتي المكوّن من `STINGERLAB_WEBUI`. ومن أي مكان آخر يعود إلى التطبيق المثبّت، وإذا لم يكن التطبيق مثبّتًا يتابع السكربت عمله ببساطة.

- بدائل `-e id`: ‏`-e modid`، ‏`-e module_id`، ‏`-e MOD_ID`، ‏`-e moduleId`
- بدائل `-e name`: ‏`-e modname`، ‏`-e module_name`، ‏`-e MOD_NAME`، ‏`-e moduleName`
- المفاتيح غير حساسة لحالة الأحرف ويتم تجاهل `_`.

ضع هذا قبل أي فحص ينهي السكربت مبكرًا مثل `[ -n "$MAGISKTMP" ] || exit 0`

## البانر والأيقونة

تُضبط لكل وحدة من ورقة إعداداتها، أو تُشحن مع الوحدة:

- البانر: `banner=` أو `cover=` في `module.prop`، أو صورة `banner`/`cover` في مجلد الوحدة أو في `webroot`.
- الأيقونة: `icon=` في `module.prop`، أو صورة `icon` في مجلد الوحدة أو في `webroot`.

## الترجمة

الإنجليزية (`app/src/main/res/values/strings.xml`) هي المصدر. كل شيء موجود في سكربت واحد.

إضافة لغة (أو متابعة لغة غير مكتملة):

```
python3 scripts/language_extension.py --add
```

تعديل ترجمة موجودة:

```
python3 scripts/language_extension.py --edit
```

التحقق من سلامة جميع النصوص:

```
python3 scripts/language_extension.py --check
```

بدون خيار: اختر 1 / 2 / 3 من قائمة:

```
python3 scripts/language_extension.py
```

يشغّل CI الأمر `--check --warn-only` الذي يبلّغ عن المشكلات كتحذيرات دون إفشال البناء.

## الإصدارات الرسمية

كل إصدار رسمي موقّع بالمفتاح نفسه. نزّل الإصدارات من [صفحة الإصدارات](https://github.com/dnascorpionofficial/STingerLab-SN/releases) فقط.

**مفتاح التوقيع (SHA-256)**

```
6540005f89815bca5e410e18be70a90ca5b5fcfc60328c24fcae1495e8fa2af6
```

<details>
<summary><b>كيفية التحقق من ملف APK</b></summary>

1. شغّل `apksigner verify --print-certs "/path/to/app.apk"`.
2. قارن سطر `certificate SHA-256 digest` مع مفتاح التوقيع أعلاه.
3. إذا لم يتطابق فهو ليس إصدارًا رسميًا.

</details>
