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
| `whats-new/<version>.json` | Up to three sentences about that version: `{"en": ["…"], "pt": ["…"]}`. From the first version for UnBBayes 5 | Whoever makes the release |

**Not here, because nobody types it:** version, size, which plug-ins it needs and which need it. The release tools read them
from the published ZIP.

## Names, first sentences and themes are agreed

**Take them from the design; don't write new ones:**

- **`name` and `sentence`:** the table *Words* in the [design page](https://github.com/UnBBayes/unbbayes/pull/3915) has them for all 27
  plug-ins, in both languages. `names.tsv` has the short names of the release notes, such as *MLN*, which aren't meant here. When a sentence there ends
  with *Needs a … server*, leave that part out: `alsoNeeds` says it.
- **`theme`:** the [approved pictures](https://github.com/UnBBayes/unbbayes/pull/3915#issuecomment-8084737721) show each plug-in under its theme.
  They are newer than the table and count where the two differ.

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
  texts that it came with.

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
