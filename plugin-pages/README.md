# The plug-ins' pages

In UnBBayes 5, the plug-in manager shows a page for each plug-in that we publish
([#1788](https://github.com/UnBBayes/unbbayes/issues/1788)). The texts and small pictures of these pages are here, in one folder
for each plug-in. The release tools put a copy into UnBBayes, so that every page can be read without internet, and the texts
into the published list of plug-ins.

**Two folders to copy from:** [Learning](unbbayes.learning/page.json) has only what every plug-in needs.
[Markov logic networks](unbbayes.prs.mln/page.json) also has every optional field but `replacedBy`.

## A plug-in's folder

It has the name of the plug-in's ZIP without the version, as in the first column of
[`names.tsv`](../release-notes/names.tsv).

| File | What it is | Who makes it |
|---|---|---|
| `page.json` | The texts, English and Portuguese | Whoever knows the plug-in |
| `icon-light.svg`, `icon-dark.svg` | The small picture. Until both are there, the plain one is shown | The designer |
| `screenshots/<name>.png` | One to three pictures that `page.json` names. A Portuguese one has `-pt` at the end of its name | The plug-in's team |
| `whats-new/<version>.json` | Up to three sentences about that version: `{"en": ["…"], "pt": ["…"]}`. From the first version for UnBBayes 5 | Whoever makes the release |

**The small pictures** are 40 by 32 units, in the colour of the plug-in's theme. The tile, with its background and outline, is in the file,
so the window paints only the file. Letters are drawn as lines, so no picture needs a font.

**Not here, because nobody types it:** version, size, which plug-ins it needs and which need it. The release tools read them
from the published ZIP.

## Names, first sentences and themes are agreed

**Take them from the design; don't write new ones:**

- **`name` and `sentence`:** the table *Words* in the [design page](../docs/design/plugin-manager.md#words) has them for all 27
  plug-ins, in both languages. `names.tsv` has the short names of the release notes, such as *MLN*, which aren't meant here. When a sentence there ends
  with *Needs a … server*, leave that part out: `alsoNeeds` says it.
- **`theme`:** the [small pictures](../docs/design/plugin-manager.md#the-small-pictures) of the design page show each plug-in under its theme.

## `page.json`

A text is always in both languages, side by side: `{"en": "…", "pt": "…"}`.

| Field | What to write | Needed |
|---|---|---|
| `format` | `1` | yes |
| `theme` | `learn`, `models`, `calculate` or `tools`; see below | yes |
| `status` | `supported` or `experimental` | yes |
| `name` | The name in the list | yes |
| `sentence` | What it does, in one sentence of at most 110 characters | yes |
| `goodFor` | What it is good for, and for whom: two to four sentences together, in one or two paragraphs | yes |
| `where` | Where to find it. `place` says where it shows, such as *in the Tools menu*. `item` is the name to look for there; leave it out if there is none, as for the Japanese words. If it shows in two places, write the one that shows without changing an option | yes, with `place` |
| `experimental` | What *Experimental* means for this plug-in: what works, and what doesn't | if `status` is `experimental` |
| `tutorial` | The pages of its tutorial, as paths in this repository. A path may end with a heading, `docs/….md#heading`, also in `howTo` | if it has one |
| `alsoNeeds` | Something that UnBBayes can't install, such as a server. `what` is its name, `beforeInstall` the line under **Install**, `howTo` the pages that say how to set it up | no |
| `goodToKnow` | Up to three sentences about what somebody has to know before they use it, such as work that can be lost. No praise, tips or harmless mistakes. With `upTo`, a sentence is shown only up to that version | no |
| `reads` | The endings of all files that this plug-in itself can open, such as `.mln`, also when another plug-in opens files with that ending too | no |
| `replacedBy` | The folder's name of the plug-in that it became part of | no |
| `screenshots` | One to three, each with `caption`, one line of at most 60 characters, and `file`, the path of the picture. Only `file.pt` can be missing: then the English picture is shown with the Portuguese line | no |

A screenshot in `page.json`:

```json
"screenshots": [
  {
    "caption": {"en": "Say what you want to predict", "pt": "Diga o que você quer prever"},
    "file": {"en": "screenshots/predict.png", "pt": "screenshots/predict-pt.png"}
  }
]
```

It is a PNG with at most 1 MB and at most 2400 pixels in width and in height. **These limits never get larger,** because an older UnBBayes leaves
out what is beyond them.

**The themes**

| `theme` | English | Portuguese |
|---|---|---|
| `learn` | Learn from data | Aprender com dados |
| `models` | Kinds of models | Tipos de modelos |
| `calculate` | Ways to calculate | Formas de calcular |
| `tools` | Other tools | Outras ferramentas |

## New fields later

The published list also brings newer texts to an older UnBBayes, which may be years old. So:

- **A new optional field keeps `format` 1.** UnBBayes leaves out a field that it doesn't know and shows the rest.
- **A `theme` that UnBBayes doesn't know counts as `tools`, and a `status` that it doesn't know as `experimental`.** That promises less, so nobody expects too much.
- **`format` goes up only when a field changes its meaning or goes away.** An UnBBayes that doesn't know the new number keeps the
  texts that it came with. This is the number in `page.json`; it covers the texts of `whats-new` too. The published list has a number of
  its own, so new texts never keep an old UnBBayes from finding new versions.

## Rules for the texts

- **Plain text:** no HTML and no Markdown.
- **A plug-in's name, a menu and a button** are written as UnBBayes shows them in that language.
- **Say what it does for the reader,** not how it is built. Somebody who has never heard of the method should understand the sentence.
- **Nothing that will be wrong with the next version,** such as a version number, a date or a size. That is what `whats-new` and `upTo`
  are for.

## The check

`python3 tools/checks/plugin_pages.py --all` (Python 3.11 or later) says what is missing or not in this form. It runs on every pull
request. A plug-in without a folder is in [`missing.txt`](missing.txt), and that list only gets shorter: **take the plug-in out when
you add its folder.** A new plug-in comes with its texts.

## The published list

**UnBBayes 5 reads the list at `https://unbbayes.org/unbbayes/plugins.json`.** Installed programs ask there for years, so this address
never changes. A later format stays at the same address: an UnBBayes that doesn't know its number says that it is too old.

`tools/release/plugin_list.py make` writes the list, `published.json`. **Nobody edits it by hand.** It has:

| Field | What it says |
|---|---|
| `format` | `1`, the form of the list and its versions. New fields don't change it: UnBBayes leaves out what it doesn't know |
| `plugins` | For each plug-in, under the name of its ZIP, its texts from `page.json` with **their own `format`**, and `versions`, newest first |

Each version comes from its published ZIP:

| Field | What it says |
|---|---|
| `version`, `file`, `size`, `sha256` | The ZIP: its version, address, bytes and SHA-256 |
| `unbbayes` | The UnBBayes it asks for: `from` a version, and with `sameMajor` only up to the next major version |
| `contains` | The plug-ins in the ZIP, id and version. An id can differ from the ZIP's name, and a ZIP can have several |
| `needs` | The plug-ins it needs, by id, each perhaps with `from` and `sameMajor`. **What comes in the same ZIP is named too:** another ZIP can bring a newer version of it, and then UnBBayes knows what would stop. The pages leave those out. What needs a plug-in is this, read the other way round |
| `whatsNew` | The sentences of `whats-new/<version>.json`, if there are any |

**Screenshots:** in the place of each path, the list says what the file is: `size`, `sha256`, `width` and `height`. UnBBayes makes the address
from the SHA-256, `https://unbbayes.org/unbbayes/plugin-pages/<sha256>.png`, so the list can't name another one. It loads a picture when somebody opens the page, and shows
it only if all four fit. If something is wrong with one picture, the page is shown without it.

- **A picture at that address is never deleted and never replaced.** An older list may still name it. A corrected picture has another SHA-256, and so an address of its own.
- **The pictures are at the address before a list that names them is published.**
- The first picture of a plug-in that comes with UnBBayes is inside UnBBayes. It is found by its SHA-256 too, and not loaded again.

**All versions for UnBBayes 5 or newer are in it.** When the newest asks for 5.1, UnBBayes 5.0 still finds the one before. A plug-in without
such a version is there with its texts only.

**Who publishes it, and when:**

1. After plug-ins are released, whoever released them runs `make` and opens a pull request with the new `published.json`. The `checks`
   job reads the published ZIPs again and fails if the list says something else. A corrected text reaches people the same way: whoever
   corrects it runs `make` too. `make` stops if a plug-in needs a version of another one that isn't published,
   if a ZIP has a version of a plug-in that doesn't fit what another one in it needs,
   or if the plug-ins of one ZIP name UnBBayes versions with different first numbers, or one of them names none.
2. After the merge, they run the *Docs site* workflow by hand. It puts the list at the address and checks that it arrived.

**The first list comes with the plug-ins for 5.0, on Rommel's go.** Until then `published.json` isn't in this folder, and nothing is at the address.
