# The plug-in manager

**Status:** Approved by Rommel, 2026-12-25 ([decision](https://github.com/UnBBayes/unbbayes/issues/1788#issuecomment-8084801547)) · **Issue:** [#1788](https://github.com/UnBBayes/unbbayes/issues/1788) ·
**Ships with:** Core 5.0 · **Updated:** 2026-12-31

!!! note "31 December 2026, in review: links to everything there is"
    Rommel asked for every link of a plug-in on its page: tutorials, news and other documentation
    ([#5118](https://github.com/UnBBayes/unbbayes/issues/5118)). The new parts are [Tutorials and more](#tutorials-and-more),
    [the links of every plug-in](#the-links-of-every-plug-in), D15 to D18 and part 8 of the plan. Nothing of it is built before his yes.

## Problem

To add a plug-in today, a person finds its ZIP on a releases page, looks up which other ZIPs it needs, and unzips them in the right
folder. Nothing says that a newer version exists. With Core 5.0 it gets worse: every plug-in made for UnBBayes 4 stops loading
([#2395](https://github.com/UnBBayes/unbbayes/issues/2395)), and each one would have to be replaced by hand.

## Goals and non-goals

- **Goals:** see what is installed, what it does and what it looks like. Install, update and remove a plug-in without knowing what a ZIP or a folder is.
  After the move to 5.0, update everything with one click. Never run a file that isn't the one we published.
- **Non-goals:** installers and app stores, an update of UnBBayes itself, plug-ins published by other people, signatures.

## Who it is for

A student, a teacher or a researcher who wants one more kind of model, or who just moved to UnBBayes 5. They know what they want to do
("learn a network from a table"), not the name of a file.

## The window

*Plugins › Manage plug-ins…* opens it. *Reload Plugins* stays in the menu. The versions, the sizes and what is new in the pictures are examples.

![The view Installed: a blue box says that four plug-ins can be updated, two cards need attention, and below them the plug-ins stand by theme](../assets/design/plugin-manager/light/01-installed.png#only-light)
![The view Installed: a blue box says that four plug-ins can be updated, two cards need attention, and below them the plug-ins stand by theme](../assets/design/plugin-manager/dark/01-installed.png#only-dark)

- **Installed** has what this computer has. **More plug-ins** has what can be added.
- **Every plug-in stands in its theme,** also when there is an update for it. The themes are *Learn from data*, *Kinds of models*, *Ways to calculate* and *Other tools*, always in this order.
  An empty theme isn't shown. *Added by hand* comes last, for plug-ins that aren't ours and work.
- **A row** has the small picture, the name, the version, one sentence on what it does, and at most one button: the thing to do now. A click anywhere else on the row opens [the plug-in's page](#the-page-of-a-plug-in).
  The row under the pointer gets a background, and the pointer becomes a hand.
- **Labels:** *Experimental* stands in a row of *Installed* only. In *More plug-ins* one sentence on top says it for all. That a plug-in comes with UnBBayes is said on its page.
- UnBBayes' own parts, such as `unbbayes.core` and `unbbayes.io.NetIO`, are plug-ins inside, but they aren't listed.

![Installed, scrolled down: Other tools, and Added by hand with one plug-in without a description](../assets/design/plugin-manager/light/02-installed-down.png#only-light)
![Installed, scrolled down: Other tools, and Added by hand with one plug-in without a description](../assets/design/plugin-manager/dark/02-installed-down.png#only-dark)

**The box on top** says the most important thing for the whole list. There is one at a time, the first that fits:

| When | The box | Its buttons |
|---|---|---|
| Plug-ins [can't be changed now](#when-nothing-can-be-changed) | Orange, with the reason | See there |
| A download is running | Blue: *Updating 4 plug-ins* | **Cancel** |
| Something wasn't updated, installed or removed | Orange: which plug-ins, and why | **Try again**, or **Don't update** after a restart |
| No internet, or the list can't be read | Grey: see [No internet](#no-internet) | **Try again** |
| There are updates | Blue: how many, their names, and *You restart UnBBayes when you are ready.* | **Update all (4)** |
| None of these | No box. The foot says *Everything is up to date*, or *1 newer version isn't installed. See its row.* when a row has a newer version that *Update all* leaves out or that needs a newer UnBBayes | |

**Need your attention** comes below the box, with a card for each plug-in that is installed and not in use. The heading has no number. A card says what the plug-in does, why it isn't in use and what can be done.
**Details** opens its page.

**Search** looks in the names, the sentences and the technical names of both views. The matches of the open view come first, and those of the other view follow under its name, with
their buttons. So nobody reads that a plug-in doesn't exist when it is one click away. During a search there is no box and there are no themes. A plug-in that needs attention is a row like the others, with the reason in place of its sentence.

![“learn” typed under Installed: two installed plug-ins, and below them MEBN Learning from More plug-ins, with Install](../assets/design/plugin-manager/light/09-search.png#only-light)
![“learn” typed under Installed: two installed plug-ins, and below them MEBN Learning from More plug-ins, with Install](../assets/design/plugin-manager/dark/09-search.png#only-dark)

**The other way in.** On the start page, *Other kinds of model…* ends with a line *More plug-ins…*, which opens this window at that view. So *Other kinds of model…* no longer hides when no
plug-in is there.

### Supported and experimental

Of the 27 published plug-ins, 16 are supported and come with UnBBayes. The other 11 are experimental: the 10 of the release list, and MEBN Learning, which has releases of its own and is called a preview
in its tutorial.

- **Supported** is the usual case, so nothing says it. Such a plug-in is tested with every release and has a tutorial.
- **Experimental** is said on top of *More plug-ins*, in the row under *Installed*, and on the plug-in's page. The page says what it means for this one, from its own texts.

![More plug-ins: a sentence says that all of these are experimental, and below it they stand by theme, each with Install](../assets/design/plugin-manager/light/03-more.png#only-light)
![More plug-ins: a sentence says that all of these are experimental, and below it they stand by theme, each with Install](../assets/design/plugin-manager/dark/03-more.png#only-dark)

- **What a plug-in needs besides others** is said in the row before the click, for example *Calculating also needs a server.*
- An edition with fewer plug-ins ([#1787](https://github.com/UnBBayes/unbbayes/issues/1787)) needs nothing new. What isn't in its download
  is in *More plug-ins*. The sentence on top is then *Those marked Experimental can still change, and some parts may not work.*, and each of them has the label in its row.

## The page of a plug-in

It opens in the same window, in the place of the list. *‹ Installed* or *‹ More plug-ins* leads back to the same place in the list.

![The page of Learning: its picture, name and sentence, the button Update to 2.1.0, five facts, three screenshots, what it is good for and what is new](../assets/design/plugin-manager/light/04-page.png#only-light)
![The page of Learning: its picture, name and sentence, the button Update to 2.1.0, five facts, three screenshots, what it is good for and what is new](../assets/design/plugin-manager/dark/04-page.png#only-dark)

| Part | What is there |
|---|---|
| Head | The picture, the name, the sentence, the theme, and *Comes with UnBBayes*, *Experimental* or *Added by hand* |
| Main button | One: **Install**, **Update to 2.1.0**, **Try again**, **Undo** or **Remove**. When nothing is to be done, *Up to date* stands there. **Remove** and *Go back to 2.0.0* are links beside it |
| Facts | *Version*, *Size*, *Where it is* (*Where it will be* before the installation), *Needs*, *Needed by*, and *Reads* if it opens files of its own |
| Screenshots | Up to three, each with one line. None if it has none |
| What it is good for | Two to four sentences, and **Open the tutorial** or **Open the page to try it** |
| Good to know | Only if there is something that one has to know before using it. Up to three sentences |
| New in … | Up to three sentences, and **All changes**, which opens the release in the browser |
| Tutorials and more | Every page about it, by kind: [Tutorials and more](#tutorials-and-more) |

- ***Version*** also says what came with UnBBayes when a newer one is in use: *2.0.0 came with UnBBayes*.
- ***Size*** is what will be downloaded, or what is on this computer.
- ***Needed by*** has the installed ones by name and the others as a number: *and 2 not installed*. If no installed one needs it, the number stands alone: *2 not installed*. *No other plug-in* is only for none at all. In *More plug-ins* it has all by name. Plug-ins in the same ZIP aren't named in *Needs* or *Needed by*.
- ***Good to know* can hold for some versions only.** The sentence goes away when a newer version is installed. Example: a warning about Markov logic networks up to 1.0.8.
- The texts are plain text and the screenshots are only shown. Nothing that comes from the internet is run here.

**A page without a screenshot is complete.** It has no empty frame and no *coming soon*.

![The page of Gibbs sampling: up to date, without a screenshot](../assets/design/plugin-manager/light/12-page-plain.png#only-light)
![The page of Gibbs sampling: up to date, without a screenshot](../assets/design/plugin-manager/dark/12-page-plain.png#only-dark)

**A plug-in that needs something more,** such as a server, says so under **Install** and has a link to how it is set up.

![The page of Markov logic networks: Install, with the line that calculating also needs a server, and Good to know](../assets/design/plugin-manager/light/13-page-server.png#only-light)
![The page of Markov logic networks: Install, with the line that calculating also needs a server, and Good to know](../assets/design/plugin-manager/dark/13-page-server.png#only-dark)

**One added by hand** has the plain picture, its name and version, what it needs, what needs it, and its folder. If it names its author, the sentence says who that is.

![The page of River flow, added by hand and not in use, with Remove and a link that shows its folder](../assets/design/plugin-manager/light/14-page-by-hand.png#only-light)
![The page of River flow, added by hand and not in use, with Remove and a link that shows its folder](../assets/design/plugin-manager/dark/14-page-by-hand.png#only-dark)

**Screenshots** of a plug-in come from the internet when somebody opens its page, and not before. They are kept on the computer. The first one of each plug-in that comes with UnBBayes is in the download.
While they load, their places have the final size and say *Loading the picture…*, so nothing moves. In Portuguese the Portuguese screenshot is shown, or the English one if there is none. The line below is always in Portuguese.

**MEBN Learning has an *Install* of its own.** *Install* in this window adds the plug-in. The one inside MEBN Learning comes later and installs the separate program that does the learning. Its *Needs* names MEBN,
and *Good to know* says that **uv** has to be there first.

### Tutorials and more

Below the texts, over the whole width, the page has a link to everything that we have written about the plug-in.

![The page of MEBN as it opens: head, facts, three screenshots, what it is good for with Open the tutorial and See its 8 examples, and at the bottom the heading Tutorials and more](../assets/design/plugin-manager/light/21-links-page.png#only-light)
![The page of MEBN as it opens: head, facts, three screenshots, what it is good for with Open the tutorial and See its 8 examples, and at the bottom the heading Tutorials and more](../assets/design/plugin-manager/dark/21-links-page.png#only-dark)

![The same page scrolled down: More tutorials, For Java programs, Guide, How it works, and News with two posts and Show 3 more](../assets/design/plugin-manager/light/22-links-many.png#only-light)
![The same page scrolled down: More tutorials, For Java programs, Guide, How it works, and News with two posts and Show 3 more](../assets/design/plugin-manager/dark/22-links-many.png#only-dark)

| Kind, in this order | What is in it | In `page.json` |
|---|---|---|
| More tutorials | Step by step, in the window. The first one isn't here: it is *Open the tutorial* | `tutorial` |
| For Java programs | The same work from a program | `java` |
| Guide | What a function does, and its rules: the user guide and the reference | `guide` |
| How it works | The algorithm, from the theory to the code | `how` |
| News | Posts on unbbayes.org, the newest first, each with its date | `news` |
| More | Links of a kind that this UnBBayes doesn't know | any other |

- **A kind without a link isn't there.** A plug-in without any link has no *Tutorials and more*, and neither has one added by hand.
- **Three kinds stand side by side, then the next three.** A kind never continues in another column. A long title goes on in the next line and is never cut.
- **The title is the page's own title.** When the link goes to one part of a page, it is the page's title in short, a colon and the part: *Approximate inference: Gibbs sampling*.
- **News shows the newest two.** **Show 3 more** opens the others in place, and the button goes away. They stay open until the user leaves the page. All other kinds show every link.
- **Open the tutorial stays where it is,** in the text, or **Open the page to try it** for an experimental plug-in. On a page with screenshots the list is below the window's edge,
  and most people want the first tutorial. **Each page is there once:** the list leaves out what the text links to, and its first kind is called *More tutorials*. A plug-in
  that has only its tutorial has no list. If a plug-in has no link in the text, the kind is called *Tutorials*.
- ***How to set it up* stays under *Install*,** where it is needed.
- **The release isn't in the list.** It is *All changes*, beside *New in 2.0.0*.
- **See its 8 examples** is the link of the [Examples window](https://github.com/UnBBayes/unbbayes/issues/5137), a design of its own. If that isn't built, the link isn't there.
- **In Portuguese** each link opens the Portuguese page and has its title. If there is none, it opens the English page, and *(em inglês)* stands behind the English title.
- **Not installed yet?** The list is there too. It helps to decide.

![MEBN after Show 3 more: five news posts, the third has the keyboard focus, and one link stands under More](../assets/design/plugin-manager/light/26-links-older.png#only-light)
![MEBN after Show 3 more: five news posts, the third has the keyboard focus, and one link stands under More](../assets/design/plugin-manager/dark/26-links-older.png#only-dark)

*More* is in this picture only, to show a link of an unknown kind. There is none today, so the table doesn't count it.

![The page of MEBN Learning: Open the page to try it, three more tutorials and two news posts](../assets/design/plugin-manager/light/27-links-tutorials.png#only-light)
![The page of MEBN Learning: Open the page to try it, three more tutorials and two news posts](../assets/design/plugin-manager/dark/27-links-tutorials.png#only-dark)

![The page of Gibbs sampling: Open the tutorial in the text, and below it one page for Java programs and one page of the guide](../assets/design/plugin-manager/light/23-links-few.png#only-light)
![The page of Gibbs sampling: Open the tutorial in the text, and below it one page for Java programs and one page of the guide](../assets/design/plugin-manager/dark/23-links-few.png#only-dark)

**Without the internet** all these links are grey, and *Needs the internet* stands in the place of *open in the browser*. *Show 3 more* and *See its 8 examples* work, because they open nothing in the browser.

![MEBN without the internet: the links are grey, Needs the internet stands beside the heading](../assets/design/plugin-manager/light/24-links-offline.png#only-light)
![MEBN without the internet: the links are grey, Needs the internet stands beside the heading](../assets/design/plugin-manager/dark/24-links-offline.png#only-dark)

**At 200% text** the kinds stand below each other.

![The section at 200% text in one column, the link under More tutorials has the keyboard focus](../assets/design/plugin-manager/light/25-links-large.png#only-light)
![The section at 200% text in one column, the link under More tutorials has the keyboard focus](../assets/design/plugin-manager/dark/25-links-large.png#only-dark)

??? note "The same pictures in Portuguese"

    ![A página do MEBN ao abrir](../assets/design/plugin-manager/light/21-links-page-pt.png#only-light)
    ![A página do MEBN ao abrir](../assets/design/plugin-manager/dark/21-links-page-pt.png#only-dark)

    ![Tutoriais e mais, no MEBN](../assets/design/plugin-manager/light/22-links-many-pt.png#only-light)
    ![Tutoriais e mais, no MEBN](../assets/design/plugin-manager/dark/22-links-many-pt.png#only-dark)

    ![Depois de Mostrar mais 3](../assets/design/plugin-manager/light/26-links-older-pt.png#only-light)
    ![Depois de Mostrar mais 3](../assets/design/plugin-manager/dark/26-links-older-pt.png#only-dark)

    ![A página do Aprendizado MEBN](../assets/design/plugin-manager/light/27-links-tutorials-pt.png#only-light)
    ![A página do Aprendizado MEBN](../assets/design/plugin-manager/dark/27-links-tutorials-pt.png#only-dark)

    ![A página da Amostragem de Gibbs](../assets/design/plugin-manager/light/23-links-few-pt.png#only-light)
    ![A página da Amostragem de Gibbs](../assets/design/plugin-manager/dark/23-links-few-pt.png#only-dark)

    ![Sem internet](../assets/design/plugin-manager/light/24-links-offline-pt.png#only-light)
    ![Sem internet](../assets/design/plugin-manager/dark/24-links-offline-pt.png#only-dark)

    ![Com texto a 200%](../assets/design/plugin-manager/light/25-links-large-pt.png#only-light)
    ![Com texto a 200%](../assets/design/plugin-manager/dark/25-links-large-pt.png#only-dark)

#### Where the links come from

They are in the plug-in's `page.json`, in a new optional field, and so in the [published list](https://github.com/UnBBayes/unbbayes/blob/main/plugin-pages/README.md#the-published-list) too. **A new link needs no new UnBBayes:**
a post written next year appears in a program installed today. When the list can't be read, the page has the links that UnBBayes came with.

```json
"links": [
  {
    "kind": "tutorial",
    "title": {"en": "Your first model in the new MEBN editor", "pt": "Seu primeiro modelo no novo editor MEBN"},
    "page": {"en": "docs/tutorials/mebn-editor.md", "pt": "docs/pt/mebn-editor.md"}
  },
  {
    "kind": "how",
    "title": {"en": "Building the situation-specific Bayesian network from an MTheory"},
    "page": {"en": "docs/research/algorithms/ssbn-construction.md"}
  },
  {
    "kind": "news",
    "title": {"en": "MEBN 1.26.0: numbers in a model", "pt": "MEBN 1.26.0: números em um modelo"},
    "page": {"en": "news/2026-12-mebn-1-26-0", "pt": "news/2026-12-mebn-1-26-0"},
    "date": "2026-12-27"
  }
]
```

- **`format` stays 1.** `tutorial` and `howTo` keep their meaning. A page without `links` looks as it does today. A page that is in `tutorial` or `howTo` and in `links` too is
  shown once, where it is today.
- **`page` is a path, never an address.** UnBBayes makes the address from it. The whole path must have one of these three forms. Every other link is left out.

    | Form | Allowed in each part |
    |---|---|
    | `docs/part/part.md`, also with `#heading` | A part: `A–Z a–z 0–9 - _ .`, it begins with a letter or digit, and two points never stand together. A heading: letters and digits of any language, `-` and `_` |
    | `news/part` | One part: `a–z 0–9 -` |
    | `releases/tag` | A tag, such as `web-v1.2.2`: `A–Z a–z 0–9 - _ .`, it begins with a letter or digit, and two points never stand together |

    So there can't be `..`, `//`, `?`, `%`, `\`, `:` or a space, and no path leaves its place. Letters with an accent in a heading are encoded by UnBBayes, never in the file. Tests try each of these.
- **`title.pt` and `page.pt` come together,** or both are missing.
- **Limits:** a title has at most 110 characters, and a plug-in at most 40 links. UnBBayes cuts no title: it leaves out a link with a longer one, and every link after the 40th. So the limits never get larger, as for the screenshots, because an older UnBBayes would leave out the rest. When a 41st comes, the oldest news leaves the file.
- **The order in the file is the order on the page,** except for news, which go by date. A page that is named twice is shown once, at its first place.
- **`date`** is needed for `news` only. It is shown in the way of the language: *27 December 2026* · *27 de dezembro de 2026*.

**Three checks:**

1. **On a pull request:** every documentation page and heading is in the repository, and the form is right. The page in `tutorial` isn't in `links` again.
2. **On a pull request, so that nothing is forgotten:** every page in `docs/tutorials`, `docs/user-guide` and `docs/research/algorithms` is the `tutorial` or a link of at least one plug-in, or it stands in `plugin-pages/not-linked.txt` with the reason,
   such as *about UnBBayes itself*. So who writes a new tutorial gets a red check until its link is there.
3. **Before a list is published:** every address in it answers on the live site. A page can be on `main` before it is online.

News are in the website's repository, so the second check can't see them. **Who publishes a post about a plug-in adds its link** in the same step, once the post is online, by [this rule](#which-news-count). That goes on the release checklist.

### The links of every plug-in

What there is on 31 December 2026: 95 links for 27 plug-ins. The columns are the kinds, with the English pages. Titles are the pages' own.
The first tutorial of each row is *Open the tutorial* in the text, or *Open the page to try it*. The other 68 links are in the list.

| Plug-in | Tutorials | For Java programs | Guide | How it works | News | Links |
|---|---|---|---|---|---|---|
| Learning | [learning](../tutorials/learning.md) | [learning-api](../tutorials/learning-api.md) | [algorithms](../reference/algorithms.md#which-one-to-use) | – | 5 | 8 |
| Incremental learning | [incremental-learning](../tutorials/incremental-learning.md) | [incremental-learning-api](../tutorials/incremental-learning-api.md) | – | – | – | 2 |
| PR-OWL 2 in Protégé | [prowl2](../tutorials/prowl2.md#the-protégé-editor) | [prowl2-api](../tutorials/prowl2-api.md#with-the-protégé-plug-in) | – | – | 2 | 4 |
| PR-OWL 2 RL | [prowl2](../tutorials/prowl2.md#pr-owl-2-rl) | [prowl2-api](../tutorials/prowl2-api.md#with-the-pr-owl-2-rl-plug-in) | – | – | – | 2 |
| MEBN Learning | [mebn-learning-own-data-window](../tutorials/mebn-learning-own-data-window.md)<br>[mebn-learning-gui](../tutorials/mebn-learning-gui.md)<br>[mebn-learning-own-data](../tutorials/mebn-learning-own-data.md)<br>[mebn-learning-headless](../tutorials/mebn-learning-headless.md) | – | – | – | 3 | 7 |
| Data mining | [data-mining](../tutorials/data-mining.md) | [data-mining-api](../tutorials/data-mining-api.md) | – | – | – | 2 |
| MEBN | [mebn](../tutorials/mebn.md)<br>[mebn-editor](../tutorials/mebn-editor.md) | [mebn-api](../tutorials/mebn-api.md) | [mebn-numbers](../user-guide/mebn-numbers.md)<br>[lpd2](../user-guide/lpd2.md)<br>[mebn-unknown-links](../user-guide/mebn-unknown-links.md)<br>[file formats](../reference/file-formats.md#formats-of-plug-ins) | [ssbn-construction](../research/algorithms/ssbn-construction.md) | 5 | 13 |
| PR-OWL 2 | [prowl2](../tutorials/prowl2.md) | [prowl2-api](../tutorials/prowl2-api.md) | – | – | 1 | 3 |
| MEDG | [medg](../tutorials/medg.md) | [medg-api](../tutorials/medg-api.md) | – | – | 1 | 3 |
| Markov logic networks | [mln](../tutorials/mln.md) | [mln-api](../tutorials/mln-api.md) | – | – | 1 | 3 |
| Multiply sectioned networks | [msbn](../tutorials/msbn.md) | [msbn-api](../tutorials/msbn-api.md) | [file formats](../reference/file-formats.md#formats-of-plug-ins) | – | – | 3 |
| Object-oriented networks | [oobn](../tutorials/oobn.md) | [oobn-api](../tutorials/oobn-api.md) | [file formats](../reference/file-formats.md#formats-of-plug-ins) | – | – | 3 |
| Japanese for object-oriented networks | [oobn](../tutorials/oobn.md#in-japanese) | – | – | – | – | 1 |
| PRM | [prm](../tutorials/prm.md) | [prm-api](../tutorials/prm-api.md) | – | – | 1 | 3 |
| PRM - RU | [prm](../tutorials/prm.md#the-other-prm-plug-in-prm---ru) | [prm-api](../tutorials/prm-api.md#the-other-prm-plug-in-prm---ru) | – | – | 2 | 4 |
| Subjective networks | [sbn](../tutorials/sbn.md) | [sbn-api](../tutorials/sbn-api.md) | – | – | 1 | 3 |
| Metaphor | [metaphor](../tutorials/metaphor.md) | [metaphor-api](../tutorials/metaphor-api.md) | – | – | 1 | 3 |
| Metaphor AFIN | [metaphor](../tutorials/metaphor.md#6-the-afin-metaphor) | [metaphor-api](../tutorials/metaphor-api.md#the-afin-metaphor) | – | – | – | 2 |
| UMP-ST | [umpst](../tutorials/umpst.md) | [umpst-api](../tutorials/umpst-api.md) | – | – | – | 2 |
| Incremental junction tree | [incremental-junction-tree](../tutorials/incremental-junction-tree.md) | [incremental-junction-tree-api](../tutorials/incremental-junction-tree-api.md) | [algorithms](../reference/algorithms.md#which-one-to-use) | [junction-tree](../research/algorithms/junction-tree.md) | – | 4 |
| Most likely combination | [most-probable-explanation](../tutorials/most-probable-explanation.md) | [most-probable-explanation-api](../tutorials/most-probable-explanation-api.md) | [algorithms](../reference/algorithms.md#which-one-to-use) | [junction-tree](../research/algorithms/junction-tree.md) | – | 4 |
| Noisy-MAX tables | [noisy-max](../tutorials/noisy-max.md) | [noisy-max-api](../tutorials/noisy-max-api.md) | [algorithms](../reference/algorithms.md#which-one-to-use) | – | – | 3 |
| Gibbs sampling for MEBN | [mebn](../tutorials/mebn.md#6-another-ssbn-algorithm-gibbs-sampling) | [mebn-api](../tutorials/mebn-api.md#another-ssbn-algorithm-gibbs-sampling) | – | – | – | 2 |
| Noisy-MAX for MEBN | [mebn](../tutorials/mebn.md#5-another-ssbn-algorithm-noisy-max) | [mebn-api](../tutorials/mebn-api.md#another-ssbn-algorithm-noisy-max) | – | – | – | 2 |
| Likelihood weighting | [approximate-inference](../tutorials/approximate-inference.md#2-likelihood-weighting) | [approximate-inference-api](../tutorials/approximate-inference-api.md) | [algorithms](../reference/algorithms.md#which-one-to-use) | – | – | 3 |
| Logic sampling | [approximate-inference](../tutorials/approximate-inference.md#1-simulate-cases-with-logic-sampling) | [approximate-inference-api](../tutorials/approximate-inference-api.md) | [algorithms](../reference/algorithms.md#which-one-to-use) | – | – | 3 |
| Gibbs sampling | [approximate-inference](../tutorials/approximate-inference.md#3-gibbs-sampling) | [approximate-inference-api](../tutorials/approximate-inference-api.md) | [algorithms](../reference/algorithms.md#which-one-to-use) | – | – | 3 |

- **Portuguese:** every tutorial, page for Java programs and guide page here has one. *How it works* has none, and neither have six posts: MEBN 1.22 and 1.23, Learning 1.14.12 and 1.15.0, and the two about many plug-ins.
- **Only the Japanese words have a single link.** They are words for the window and have nothing for a Java program. MEBN Learning has no page for Java programs yet.
- **Not linked:** the pages about UnBBayes itself, the web version, the Assistant, the server for AI assistants and Python, and the note on dynamic Bayesian networks, which is a plan. The study notes on MEBN's future aren't help for a user either.

#### Which news count

- **A post about plug-ins counts** for each plug-in that has a paragraph or a point of its own in it. These are the posts of MEBN 1.22 to 1.26, Learning 1.14.12 to 1.18.0 and MEBN Learning 0.2, 0.3 and 0.5,
  and two posts about many plug-ins ([p1](https://unbbayes.org/news/2026-12-plugins-p1), [p2](https://unbbayes.org/news/2026-12-plugins-p2)).
- **A post about UnBBayes itself doesn't count,** even with a point about a plug-in, as in those of 4.48.85 and 4.49.0. It is in UnBBayes' own news, and most of it would be about something else.
- **A name or a sentence in passing doesn't count.** So p2 isn't there for Gibbs sampling, Likelihood weighting and Data mining.
- **MEBN 2.0.0 gets its post with its release.** Then the newest news and *New in 2.0.0* on its page tell of the same version.

## What each action does

**Nothing changes its place while the window is open.** After a click, the row says what happens to the plug-in, and the box on top changes. A plug-in from *Need your attention* that was updated keeps its place too, without the orange.

**Install** and **Replace** ask the same question as an update when a newer version that they bring [would stop another plug-in](#an-update-that-would-stop-another-plug-in).

**Install.** The row changes to *Downloading, 3 of 8 MB* with a bar. The file is checked, and then the plug-in waits for the restart. When it needs a
plug-in that isn't there, that one is installed too, and the row says so before the click: *Also installs Learning.*

**Update, Update all.** *Update all* takes every plug-in that has a newer version for this UnBBayes, except one that [would stop another](#an-update-that-would-stop-another-plug-in). The number on the button says how
many. When a new version needs a newer version of another plug-in, the row says *Also updates Learning.* One that fails doesn't stop the others, except those that need it. The new version goes to UnBBayes 5's folder in the user's home, also for a plug-in that came with
UnBBayes, because the program's folder can't be written to. A copy for UnBBayes 4 stays where it is, see [UnBBayes 4 beside 5](#unbbayes-4-beside-5).

![While four plug-ins are updated: two are ready, MEBN is downloading, UMP-ST waits](../assets/design/plugin-manager/light/05-updating.png#only-light)
![While four plug-ins are updated: two are ready, MEBN is downloading, UMP-ST waits](../assets/design/plugin-manager/dark/05-updating.png#only-dark)

**Remove.** No question, because *Undo* is there until the restart. There is one exception: when other plug-ins need it, see below. The row, or the card, then says *Goes away at the restart. Your files stay.*
For a plug-in added by hand it says *Goes away at the restart. Its folder is kept, so no file is lost.*
If an older copy is there after the restart, the row says which one and from which folder: *1.0.0 after the restart, from the folder that UnBBayes 4 uses too.* If UnBBayes 5 can't use that copy: *Goes away at the restart. 1.0.0 stays in the folder that
UnBBayes 4 uses too, but isn't used here.*

**Go back to 2.0.0.** For a plug-in that came with UnBBayes and was updated. It removes the newer copy, so the one that came with
UnBBayes is used again. It is off while another plug-in needs the newer version, and the reason stands beside it. The button is also there when another older copy is used then, such as one in the folder that UnBBayes 4 uses too.

**Restart.** Nothing changes in the running program. The strip at the bottom says what is waiting, and each row has **Undo**.
**Restart UnBBayes** asks about unsaved work with the question of *Quit*, and then starts UnBBayes again. **Later** closes the
window, and the changes are made at the next start. *Reload Plugins* doesn't load what waits here. Where UnBBayes can't start itself again, the button is **Quit UnBBayes** and the
strip says *Start it again to use the changes.*

![The page of Learning after the click: Undo, and 2.1.0 after the restart](../assets/design/plugin-manager/light/07-page-waits.png#only-light)
![The page of Learning after the click: Undo, and 2.1.0 after the restart](../assets/design/plugin-manager/dark/07-page-waits.png#only-dark)

**After the restart,** the window opens again at *Installed*. The box says what couldn't be done, or else *6 plug-ins were changed*. Each changed plug-in says it in its row, in its theme: *Updated from 2.0.0.*, *Installed. Find it in the Tools menu.* or *Removed.*
A removed one is still there for this once, with **Show the files** if files of the user were kept. After **Later**, the next start doesn't open the window. A line at the bottom of the start page then says *6 plug-ins were changed.* with a link **Show**. It goes away when this window is opened, and at the next start. The line is there only for this: the start page has no status line otherwise.

![After the restart: MEBN was not updated because a file was in use, Learning was updated, Data mining installed](../assets/design/plugin-manager/light/10-after-restart.png#only-light)
![After the restart: MEBN was not updated because a file was in use, Learning was updated, Data mining installed](../assets/design/plugin-manager/dark/10-after-restart.png#only-dark)

![The start page with the line at the bottom: 6 plug-ins were changed, with a link Show](../assets/design/plugin-manager/light/11-start-line.png#only-light)
![The start page with the line at the bottom: 6 plug-ins were changed, with a link Show](../assets/design/plugin-manager/dark/11-start-line.png#only-dark)

The page of an updated plug-in has the way back:

![The page of Learning at 2.1.0: up to date, Go back to 2.0.0, and an older copy for UnBBayes 4 with Remove 1.15.0](../assets/design/plugin-manager/light/11-page-back.png#only-light)
![The page of Learning at 2.1.0: up to date, Go back to 2.0.0, and an older copy for UnBBayes 4 with Remove 1.15.0](../assets/design/plugin-manager/dark/11-page-back.png#only-dark)
### Plug-ins that need each other

| Case | What happens |
|---|---|
| Removing one that others need | One question that names them all: *Remove Learning and 2 others?* with **Remove all 3** and **Cancel**. For two in all, the button is **Remove both** |
| A new version needs a newer version of another plug-in | Both are updated. The row says *Also updates Learning.* before the click |
| *Go back* while another plug-in needs the newer version | The button is off, and the row says why: *MEDG needs 2.0.1.* |
| *Undo* on one that brought others | The others are undone too, unless another waiting plug-in needs them |
| *Undo* on one that another waiting plug-in needs | Both are undone. The row says so before the click: *Undo also takes back Data mining.* |
| A download fails, and another plug-in in the same *Update all* needs it | That one isn't changed either: *Not updated, because it needs Learning 2.1.0.* The versions in use stay as they are |
| Removing one that a plug-in in the program's folder needs | That one can't be removed. The question names it: *Gibbs sampling comes with UnBBayes, so it stays, but it stops working.* with **Remove** and **Cancel** |

What waits is always a set that works together. UnBBayes checks the whole set before the restart, not one plug-in at a time.

### An update that would stop another plug-in

UnBBayes looks for a set of versions in which every installed plug-in works, and offers the updates together. If there is none, the user decides ([the Uber TL's rule](https://github.com/UnBBayes/unbbayes/issues/4066)):

- **Before the click,** the row says *2.1.0 would stop MEDG.* **Update all** leaves this one out, and its number doesn't count it.
- **After a click on *Update*,** one question: *Update Learning and stop MEDG?* with *MEDG 2.0.0 doesn't work with Learning 2.1.0. It stops working until there is a new version of it. Your models don't change.*
  The buttons are **Update Learning** and **Cancel**, and the focus is on *Cancel*.
- **Two plug-ins or more:** the row says *2.1.0 would stop MEDG and 1 more.* The question is *Update Learning and stop 2 plug-ins?*, and its text has all their names: *MEDG 2.0.0 and Multiply sectioned networks 1.4.0 don't work with Learning 2.1.0. They stop working until there are new versions of them.*
- **When UnBBayes couldn't try every combination,** it doesn't say more than it knows: *2.1.0 may stop MEDG.* and *Update Learning? MEDG may stop working.* If it found no way at all: *UnBBayes found no versions that work together. It couldn't try all of them.*

### UnBBayes 4 beside 5

Some people keep UnBBayes 4 for a while, for example for a course. It reads its plug-ins from `~/.unbbayes/plugins`. If UnBBayes 5 changed that folder, *Update all* would take MEBN away from UnBBayes 4, because MEBN 2.0 needs UnBBayes 5.
So **UnBBayes 5 doesn't change what UnBBayes 4 uses:**

- **UnBBayes 5 has a folder of its own,** `~/.unbbayes/5/plugins`. *Install* and *Update* write only there, and **Open my plug-ins folder** opens it. A later major version gets its own too.
- **It still looks into today's folder,** `~/.unbbayes/plugins`. A plug-in there that it can use is loaded. One made for UnBBayes 4 is named at the first start and offered as an update.
- **After the update, the copy for UnBBayes 4 stays.** It isn't named and isn't counted. A quiet line on the plug-in's page says *1.24.0 is for UnBBayes 4. This UnBBayes doesn't use it. If you remove it, UnBBayes 4 can't use it any more.*, with **Remove 1.24.0** for those who don't have UnBBayes 4 any more. The list doesn't say it, because nothing is wrong.
- **Only a click on *Remove* takes something out of today's folder,** and then it goes to `kept`. *Update*, *Go back* and the clean-up never touch that folder.
- ***Remove* on a plug-in that has a copy for UnBBayes 4 too** takes only the one that UnBBayes 5 uses. The plug-in goes back to *More plug-ins*, and the copy that stays isn't named at later starts, because the user has decided.
- **With `-Dunbbayes.user.plugins=FOLDER`** UnBBayes uses that folder only, as today. There too, *Update* and the clean-up leave a copy for UnBBayes 4 in place.

### Files of the user in a plug-in's folder

People do have files there. The tutorials open models in a plug-in's `examples` folder, and *Save* writes there. Markov logic networks can read its database settings from its own folder.

- **Nothing in this window deletes a file that the user made or changed.** Before a folder goes, by *Remove*, *Update*, *Go back* or the clean-up of an older copy, UnBBayes looks for files that were added or changed since the installation. It moves them to
  `~/.unbbayes/kept/<plug-in>-<version>`, and the row says *2 files of yours in its folder were kept.* with **Show the files**.
- When UnBBayes can't tell, as for a copy added by hand, it moves the whole folder there, and the row names the place.
- **A kept model has to open.** An OOBN or MSBN example is a folder with one file for each class or section. So when a file in a folder inside `examples` was added or changed, that whole folder is kept, and not only the file.
- **Nothing in `kept` is written over.** When `<plug-in>-<version>` is already there, the next one is `<plug-in>-<version>-2`, then `-3`. UnBBayes never deletes anything in `kept`.

## When something is wrong

### The first start of UnBBayes 5

One message names every plug-in that was refused and that no newer copy replaces. **Update all** opens the manager and starts there. **Later** closes it. *Manage plug-ins…*
opens the manager at *Need your attention*. A plug-in for which UnBBayes knows no version for UnBBayes 5 is named too, with *no newer version is known*, and *Update all* doesn't count it.

![The message at the start: five plug-ins need a newer version, four have one](../assets/design/plugin-manager/light/08-refused.png#only-light)
![The message at the start: five plug-ins need a newer version, four have one](../assets/design/plugin-manager/dark/08-refused.png#only-dark)

**Which plug-ins the message names,** at this start and at every other one ([the Uber TL's rule](https://github.com/UnBBayes/unbbayes/pull/3915#issuecomment-8049792964), for each plug-in, over all the folders that UnBBayes 5 looks into):

| What UnBBayes finds | Message at the start | Row in the window |
|---|---|---|
| The newest copy is in use, and an older one is left out, also one made for UnBBayes 4. Example: MEBN 1.24.0 in today's folder, and 5.0 brings 2.0.0 | Not named, not counted | In its theme. Its page says that the older copy isn't used, or is for UnBBayes 4, with **Remove 1.24.0** |
| The newest copy can't be used, and an older one is in use in its place | Named: which one can't be used, why, and which one is in use | The same, under *Need your attention* |
| No copy can be used | Named once, with its newest version | The same, under *Need your attention* |

A plug-in that needs a refused one is in the last row only if no usable copy of the one it needs is there. This narrows *every refused plug-in* in [#2395](https://github.com/UnBBayes/unbbayes/issues/2395). The console still has a line for each copy.

- **Plug-ins in the folder of the old UnBBayes aren't seen.** Until now the guides said to unzip a plug-in inside the UnBBayes folder, and 5.0 comes in a new one. UnBBayes doesn't search the disk for the old one. *What's new* and the
  migration guide ([#1050](https://github.com/UnBBayes/unbbayes/issues/1050)) say in one line: *Plug-ins that you had put in the old UnBBayes folder: add them again under Plugins › Manage plug-ins… › More plug-ins.* The install page and the tutorials then use this window, not a ZIP.
- The message comes back at a start only when the list of plug-ins with a problem has changed. Until then, the menu item shows
  the number: *Manage plug-ins… (5)*.
- Without internet, the right side is empty and the blue button is **Manage plug-ins…**.
- Other problems, such as a missing plug-in or a newest copy that can't be used, are in the same message, with the reason under each name. Its title is then *{0} plug-ins need your attention*. There is never a second
  message at the same start.

### Too old, too new, and two versions

- **Made for UnBBayes 4:** not in use, so it is under *Need your attention*. The button updates it, if there is a version. If not, the card says that it can stay or be removed.
- **Two versions of one plug-in** ([#3421](https://github.com/UnBBayes/unbbayes/issues/3421)): the newest is in use, wherever it is. That isn't a problem, so the plug-in stays in its theme. A line on its page says which copy isn't used, and the button removes that one. The manager removes
  older copies that it installed itself, so this line is for copies added by hand and for those in today's folder.
- **The same version twice:** the one in UnBBayes' own folder is in use. The line says *It is installed twice. One is enough.*
- **The newest needs a newer UnBBayes:** the card and the message at the start say which version it needs and which one is in use instead.
- A newer version that needs a newer UnBBayes is never offered as an update. *2.2.0 needs UnBBayes 5.1.* stands in the row and on the page, in the place of *Update*, with a
  link to the download page.
- **A plug-in unzipped by hand into UnBBayes' own folder** is *Added by hand* too, because UnBBayes knows what was in its download. When that folder can't be written to, **Remove** is off, and the page says *It is in the program's folder:* with
  the path as a link.
- **A copy in `~/.unbbayes/plugins`,** the folder that UnBBayes 4 uses too, can't be removed from here in 5.0. If it isn't used, the line on the page has *Show the folder* in the place of **Remove 1.24.0**. If it is in use, **Remove** is off, and the page says
  *It is in the folder that UnBBayes 4 uses too:* with the path as a link. An update goes into UnBBayes 5's own folder. Removing there is [#4483](https://github.com/UnBBayes/unbbayes/issues/4483).
- **A plug-in that became part of another** (such as PRM - RU, [#2212](https://github.com/UnBBayes/unbbayes/issues/2212)): the row says *PRM - RU is now part of PRM.* and its button is **Replace**. *Update all* does it too.

### Something wasn't updated

The box on top names it, and its row says *Not updated.* in bold and which version is still there.

![Three plug-ins wait for the restart. The box says that MEBN was not updated and why, with Tell us and Try again](../assets/design/plugin-manager/light/06-not-updated.png#only-light)
![Three plug-ins wait for the restart. The box says that MEBN was not updated and why, with Tell us and Try again](../assets/design/plugin-manager/dark/06-not-updated.png#only-dark)

- **One plug-in:** the box says *MEBN was not updated* and the whole reason.
- **Several, for the same reason:** *3 plug-ins were not updated*, their names, and the reason once.
- **Several, for different reasons:** their names, and *Open a plug-in to see why.* The reason is on each one's page.
- **Try again** in the box takes all of them. The one in a row takes that one, with those that it needs.
- The same words exist for *installed* and *removed*. When both kinds failed, the title is *3 changes couldn't be made*.

**A file that isn't the published one.** The file is compared with the fingerprint (SHA-256) that was published with it. If they differ, the file is deleted and the old version stays.
**Tell us** opens a new issue on GitHub in the browser, with the plug-ins and their two versions filled in. The person reads it and sends it.

### A change that fails at the restart

The files are exchanged when UnBBayes starts, before any plug-in is loaded. When a file is in use or can't be written, that plug-in and those that need it stay as they were, and work. There is one window at the start, not two:

- After **Restart UnBBayes**, this window opens anyway. The box and the row say what wasn't changed. The start message doesn't come.
- After **Later**, the start message says it, together with other problems: *1 change couldn't be made*, with the reason under the name.

The change isn't lost: UnBBayes tries it again at each start, until it works or the user clicks **Don't update** (or **Don't install**,
**Don't remove**), in the box for all or in a row for one. After that click the row has its usual button again.

### When nothing can be changed

The box on top says why, the buttons that change plug-ins are off, and everything else can be read as always.

| When | The box says | Buttons |
|---|---|---|
| Another UnBBayes that is open has shown this window first | *Another UnBBayes is open. Close it to change plug-ins here.* | None. The box goes away by itself when the other one is closed |
| The last start couldn't finish or take back its changes, so a plug-in can be missing | *Restart UnBBayes first. The last start couldn't finish its changes. MEBN may be missing until then.* It doesn't say *Try again*, because downloading again doesn't help | **Restart UnBBayes** |
| The same after one more restart | *UnBBayes still can't finish its changes. A file in this folder is in use:* and the path as a link. *Close the program that uses it, or restart the computer. MEBN may be missing until then.* | **Restart UnBBayes** |
| What the last start wrote down can't be read | *The changes that waited can't be read. UnBBayes can put them aside and start again without them. Nothing is deleted. A plug-in may be missing until then.* | **Put them aside and restart** |
| UnBBayes can't write in the folder | *UnBBayes can't write in its plug-ins folder:* and the path as a link. *Check that you may change files there.* | **Try again** |
| The folder is on a disk where UnBBayes can't tell whether another one is open, such as some network folders | *UnBBayes can't change plug-ins in this folder, because it can't tell whether another UnBBayes uses it:* and the path as a link | None |

**The UnBBayes that showed the window first** can change plug-ins as always, whichever of them was opened first. Its restart has to wait: **Restart UnBBayes** is off, and the strip says *Close the other UnBBayes first.*
The changes are made when the last one is closed and UnBBayes is started again.

**Put them aside and restart** asks about unsaved work, moves what waited to `~/.unbbayes/kept/not-changed`, and restarts. Which changes had begun stands only in the file that can't be read, so UnBBayes doesn't guess:

- If no copy of a plug-in is left, its newest old copy comes back. Nothing else is moved back.
- A plug-in that was just removed can come back this way. It can be removed again.
- What doesn't work then is under *Need your attention*.

**The message at the start tells it too,** when the window doesn't open by itself, because a plug-in can be missing and somebody whose model doesn't open won't look here. For *Restart UnBBayes first* and for the changes that can't be read, it has the sentences and the button of the box. The first sentence is the title. The number in the menu counts these problems and the changes that failed.
Like every start message, it comes together with other problems in one window.

### No internet

The names, the texts, the small pictures and the first screenshot of each plug-in that comes with UnBBayes are in the download. So both lists and every page can be read.

![The page of MEBN Learning without the internet: Install is off, and the texts can be read](../assets/design/plugin-manager/light/15-offline.png#only-light)
![The page of MEBN Learning without the internet: Install is off, and the texts can be read](../assets/design/plugin-manager/dark/15-offline.png#only-dark)

- **On top of both lists,** the box says *UnBBayes can't reach the internet. The plug-ins you have keep working.* with **Try again**.
- **On a page,** one line stands where the screenshots would be: *The pictures need the internet.*, or *The other pictures need the internet.* A plug-in without screenshots says nothing about them.
- **Try again checks the whole connection, wherever it stands.** Its tooltip is *Check the connection again*, also beside *The pictures need the internet.* When the internet is back, the versions, the sizes, *Install*, *Update* and the screenshots come back together.
- **Off, with *Needs the internet* below or as a tooltip:** *Install*, *Update*, and the links that open the browser, such as **Open the tutorial**, **Open the page to try it**, **All changes** and everything in *Tutorials and more*. The links are grey then.
- The version, the size and what a plug-in needs come from the published list. For one that isn't installed they are left out until the list can be read.

![The page of Learning without the internet: its first screenshot is there, the others need the internet](../assets/design/plugin-manager/light/16-offline-one.png#only-light)
![The page of Learning without the internet: its first screenshot is there, the others need the internet](../assets/design/plugin-manager/dark/16-offline-one.png#only-dark)

Not every failure is the internet:

- GitHub answers with an error, or the list can't be read: *The list of plug-ins can't be read right now. Try again later.* No plug-in is called up to date, or not published, because of it.
- The list has a newer format than this UnBBayes knows: *This UnBBayes is too old for the list of plug-ins. Update UnBBayes.* with a link to the download page. *Installed* works as always.

### Other states

| State | What is seen |
|---|---|
| Loading | *Installed* is there at once. The foot says *Checking for updates…* The box and the *Update* buttons appear when the check ends. If the pointer or the focus is in the list then, the list keeps its place under it |
| Everything is up to date | No box. The foot says *Everything is up to date*. It never says so while a row has a newer version |
| Looking for versions that work together takes longer than half a second | The row says *Checking which versions work together…* The window doesn't stop meanwhile |
| Nothing left to add | *More plug-ins* says *You have every plug-in.* |
| Search finds nothing in either view | *No plug-in matches “{0}”.* and **Clear search** |
| The connection breaks during a download | *The download stopped.* is the reason in the box, with **Try again** |
| The folder can't be written, or the disk is full | *UnBBayes couldn't save the plug-in in {0}.* and the reason in one sentence. The old version stays |
| A change that waited no longer can: its download isn't ready, a later change stops it, or another version of UnBBayes was started | It counts as *not updated*, in the box and in the row: *The download isn't ready.* with **Try again**, *Learning 2.1.0 would stop it.*, or *It needs UnBBayes 5.1, and this is 5.0.* Nothing is left out in silence |
| Closing during a download | The same as **Cancel**: what is ready stays, the rest isn't installed |

## Text at 200%

The list has one column, and the buttons go under the sentence. On a page, the main button goes under the name, and the facts take two or three columns. The window scrolls only up and down.
The pictures show a window of 1280 by 800.

![Installed with text at 200%: the blue box with its button below the text](../assets/design/plugin-manager/light/17-large.png#only-light)
![Installed with text at 200%: the blue box with its button below the text](../assets/design/plugin-manager/dark/17-large.png#only-dark)

![Two themes with text at 200%: one column, with Update under the sentence](../assets/design/plugin-manager/light/18-large-rows.png#only-light)
![Two themes with text at 200%: one column, with Update under the sentence](../assets/design/plugin-manager/dark/18-large-rows.png#only-dark)

![The page of Learning with text at 200%: the button is under the name](../assets/design/plugin-manager/light/19-large-page.png#only-light)
![The page of Learning with text at 200%: the button is under the name](../assets/design/plugin-manager/dark/19-large-page.png#only-dark)

## Portuguese

![Os plug-ins instalados, em português](../assets/design/plugin-manager/light/01-installed-pt.png#only-light)
![Os plug-ins instalados, em português](../assets/design/plugin-manager/dark/01-installed-pt.png#only-dark)
![Mais plug-ins, em português](../assets/design/plugin-manager/light/03-more-pt.png#only-light)
![Mais plug-ins, em português](../assets/design/plugin-manager/dark/03-more-pt.png#only-dark)
![A página de Aprendizagem](../assets/design/plugin-manager/light/04-page-pt.png#only-light)
![A página de Aprendizagem](../assets/design/plugin-manager/dark/04-page-pt.png#only-dark)
![Depois de reiniciar, em português](../assets/design/plugin-manager/light/10-after-restart-pt.png#only-light)
![Depois de reiniciar, em português](../assets/design/plugin-manager/dark/10-after-restart-pt.png#only-dark)
![O aviso ao abrir, em português](../assets/design/plugin-manager/light/08-refused-pt.png#only-light)
![O aviso ao abrir, em português](../assets/design/plugin-manager/dark/08-refused-pt.png#only-dark)

## The small pictures

Each plug-in has one, in the colour of its theme, for light and dark. The four themes have the colours that nodes have in UnBBayes. One that has no picture yet, or that was added by hand, gets the plain one.

![The 27 small pictures by theme](../assets/design/plugin-manager/light/20-pictures.png#only-light)
![The 27 small pictures by theme](../assets/design/plugin-manager/dark/20-pictures.png#only-dark)

## Every function has a place

| Function | From | Where it is |
|---|---|---|
| List the published plug-ins, with version and description | [#1788](https://github.com/UnBBayes/unbbayes/issues/1788) | Both views, one row each |
| Show which come with UnBBayes and which were installed | #1788 | *Comes with UnBBayes*, *Experimental* or *Added by hand* on the page. The row has the last two |
| Install into the user's folder, now one for each major version, after the SHA-256 check, and refuse on a mismatch | #1788 | **Install**; [Something wasn't updated](#something-wasnt-updated) |
| Remove a plug-in that the user installed | #1788 | **Remove**, with **Undo** until the restart |
| Update all, and name those with no version for this UnBBayes | #1788, [#3358](https://github.com/UnBBayes/unbbayes/issues/3358) | **Update all**; the start message; *Need your attention* |
| A newer version replaces the one that came with UnBBayes, and this can be seen | #1788 | *2.0.0 came with UnBBayes* under the version on the page, and **Go back to {0}** |
| An older or equal copy is skipped | #1788, [#3421](https://github.com/UnBBayes/unbbayes/issues/3421) | A quiet line on its page. No message at the start |
| The newest version can't be used | #3421 | The row and the start message name it and say which one is in use |
| Refused plug-ins at the start of 5.0, all in one message, with versions | [#2395](https://github.com/UnBBayes/unbbayes/issues/2395) | [The first start of UnBBayes 5](#the-first-start-of-unbbayes-5) |
| A plug-in that needs a refused or missing one | #2395 | The card says which one is missing. **Install {0}** or **Update {0}** is its button |
| The problem sentences in two languages | [#2922](https://github.com/UnBBayes/unbbayes/issues/2922) | [Words](#words) |
| A restart, when one is needed | #1788 | The strip at the bottom |
| Plug-ins that depend on each other in a circle | #2395 | One general sentence, because only authors will see it |
| Which loader is used, a setting | #2395 | Not in this window: it is for developers |
| UnBBayes 4 on the same computer keeps its plug-ins | review of this page | [UnBBayes 4 beside 5](#unbbayes-4-beside-5) |
| Another folder for the user's plug-ins (`-Dunbbayes.user.plugins`) | today | **Open my plug-ins folder** opens that one, and *Install* uses it |
| MEBN Learning, with releases of its own | today | *More plug-ins*, under *Learn from data* |
| A plug-in merged into another | [#2212](https://github.com/UnBBayes/unbbayes/issues/2212) | **Replace** |
| Several plug-ins in one ZIP | today | One row for each ZIP, with the name of the main plug-in |
| Add a plug-in by hand, as today | today | **Open my plug-ins folder** |
| Reload Plugins | today | Stays in the menu. It doesn't load what waits for the restart |
| Today's window for plug-in problems | today | Replaced by the start message and *Need your attention* |
| Editions with fewer plug-ins | [#1787](https://github.com/UnBBayes/unbbayes/issues/1787) | *More plug-ins*, in its theme |
| A page for each plug-in, as in a store | Rommel, 2026-12-25 | [The page of a plug-in](#the-page-of-a-plug-in) |
| An update must not stop another plug-in without a word | [#4066](https://github.com/UnBBayes/unbbayes/issues/4066) | [An update that would stop another plug-in](#an-update-that-would-stop-another-plug-in) |
| What the exchange at the restart couldn't do | [#4067](https://github.com/UnBBayes/unbbayes/issues/4067), [#4070](https://github.com/UnBBayes/unbbayes/issues/4070) | [When nothing can be changed](#when-nothing-can-be-changed) and *Other states* |

## Words

**The plug-ins' own texts** are in [`plugin-pages`](https://github.com/UnBBayes/unbbayes/blob/main/plugin-pages/README.md), one folder for each plug-in. The table has the first version of the names and sentences and the theme of each.
Once a plug-in has its folder, that one counts ([#4060](https://github.com/UnBBayes/unbbayes/issues/4060)). The names are used everywhere: in this window, in the release notes, in the docs, and as the captions of [#3260](https://github.com/UnBBayes/unbbayes/issues/3260).
The Protégé plug-in is *PR-OWL 2 in Protégé*, and *PR-OWL 2* alone is the text mode.

**Learn from data** · Aprender com dados

| Plug-in | English | Português |
|---|---|---|
| `unbbayes.learning` | **Learning** · Learns a network from a table of data. | **Aprendizagem** · Aprende uma rede a partir de uma tabela de dados. |
| `unbbayes.learning.incrementalLearning` | **Incremental learning** · Updates a network with new data. | **Aprendizagem incremental** · Atualiza uma rede com novos dados. |
| `unbbayes.datamining` | **Data mining** · Predicts one column of a table from the others, with trees, rules and neural networks. | **Mineração de dados** · Prevê uma coluna de uma tabela a partir das outras, com árvores, regras e redes neurais. |
| `unbbayes.learning.mebn` | **MEBN Learning** · Learns a MEBN model from tables of data. Needs a program that it helps you install. | **Aprendizado MEBN** · Aprende um modelo MEBN a partir de tabelas de dados. Precisa de um programa que ele ajuda a instalar. |

**Kinds of models** · Tipos de modelos

| Plug-in | English | Português |
|---|---|---|
| `unbbayes.prs.mebn` | **MEBN** · Models of many things and how they relate, in PR-OWL files. | **MEBN** · Modelos de muitas coisas e das relações entre elas, em arquivos PR-OWL. |
| `unbbayes.prs.mebn.ontology.prowl2.textmode` | **PR-OWL 2** · Keeps a MEBN model and its facts in one ontology. | **PR-OWL 2** · Guarda um modelo MEBN e seus fatos em uma só ontologia. |
| `unbbayes.prs.msbn` | **Multiply sectioned networks** · Cuts a very large network into parts that share nodes. | **Redes multisseccionadas** · Corta uma rede muito grande em partes que compartilham nós. |
| `unbbayes.prs.oobn` | **Object-oriented networks** · Draw a small network once and use it many times. | **Redes orientadas a objetos** · Desenhe uma rede pequena uma vez e use-a muitas vezes. |
| `unbbayes.oobn.resources.ja` | **Japanese for object-oriented networks** · The words of that plug-in in Japanese. | **Japonês para redes orientadas a objetos** · Os textos desse plug-in em japonês. |
| `unbbayes.prs.mln` | **Markov logic networks** · Rules with weights, such as “friends of smokers smoke”. | **Redes lógicas de Markov** · Regras com pesos, como “amigos de fumantes fumam”. |
| `unbbayes.prs.medg` | **MEDG** · Adds decisions to a MEBN model. | **MEDG** · Acrescenta decisões a um modelo MEBN. |
| `unbbayes.gui.mebn.prowl2rl` | **PR-OWL 2 RL** · PR-OWL 2 for very many facts. | **PR-OWL 2 RL** · PR-OWL 2 para muitos fatos. |
| `unbbayes.prs.prm` | **PRM** · Puts probabilities on the tables of a database. | **PRM** · Põe probabilidades nas tabelas de um banco de dados. |
| `unbbayes.prs.prm2` | **PRM - RU** · PRM for a database server, where the links can be uncertain too. | **PRM - RU** · PRM para um servidor de banco de dados, em que as ligações também podem ser incertas. |
| `unbbayes.prs.sbn.plugin` | **Subjective networks** · Beliefs that also say how much data is behind them. | **Redes subjetivas** · Crenças que também dizem quantos dados há por trás delas. |

**Ways to calculate** · Formas de calcular

| Plug-in | English | Português |
|---|---|---|
| `unbbayes.prs.mebn.simulation.sampling.GibbsSampling` | **Gibbs sampling for MEBN** · Approximate answers for large MEBN questions. | **Amostragem de Gibbs para MEBN** · Respostas aproximadas para perguntas MEBN grandes. |
| `unbbayes.prs.mebn.ssbn.noisymax` | **Noisy-MAX for MEBN** · Faster answers when a node has many independent causes. | **Noisy-MAX para MEBN** · Respostas mais rápidas quando um nó tem muitas causas independentes. |
| `unbbayes.simulation.montecarlo.sampling` | **Logic sampling** · Draws example cases from a network. | **Amostragem lógica** · Sorteia casos de exemplo de uma rede. |
| `unbbayes.simulation.likelihoodweighting.inference` | **Likelihood weighting** · Approximate beliefs, best when the evidence is not rare. | **Ponderação pela verossimilhança** · Crenças aproximadas, melhor quando a evidência não é rara. |
| `unbbayes.simulation.sampling.GibbsSampling` | **Gibbs sampling** · Approximate beliefs, for networks too large for exact answers. | **Amostragem de Gibbs** · Crenças aproximadas, para redes grandes demais para respostas exatas. |
| `unbbayes.prs.bn.incrementalJT` | **Incremental junction tree** · For Java programs: recalculates a large network faster after some changes. | **Árvore de junção incremental** · Para programas em Java: recalcula mais rápido uma rede grande depois de algumas mudanças. |
| `…JunctionTreeLPEAlgorithm` | **Most likely combination** · Finds the most and the least likely combination of states. | **Combinação mais provável** · Encontra a combinação de estados mais provável e a menos provável. |
| `…NoisyMax` | **Noisy-MAX tables** · Fills in a large table from a few numbers for each cause. | **Tabelas Noisy-MAX** · Preenche uma tabela grande com poucos números para cada causa. |

**Other tools** · Outras ferramentas

| Plug-in | English | Português |
|---|---|---|
| `unbbayes.gui.mebn.ontology.protege` | **PR-OWL 2 in Protégé** · Edits the ontology of a MEBN model with Protégé. | **PR-OWL 2 no Protégé** · Edita a ontologia de um modelo MEBN com o Protégé. |
| `unbbayes.metaphor` | **Metaphor** · A simple front for a diagnosis network. | **Metáfora** · Uma tela simples para uma rede de diagnóstico. |
| `unbbayes.metaphor.afin` | **Metaphor AFIN** · Tick what you know in a list and see the chances, for any network. | **Metáfora AFIN** · Marque o que você sabe em uma lista e veja as chances, em qualquer rede. |
| `unbbayes.model.umpst` | **UMP-ST** · Writes down what a MEBN model is for, before you build it. | **UMP-ST** · Registra para que serve um modelo MEBN, antes de construí-lo. |

*Aprendizado MEBN* is what the menu and the title of that window say. What a plug-in needs besides others is a text of its own, *Calculating also needs a server*, and no longer part of the sentence.

The window. What the Portuguese pictures show isn't repeated here.

| Where | English | Português |
|---|---|---|
| Menu | Manage plug-ins… | Gerenciar plug-ins… |
| Themes | Learn from data · Kinds of models · Ways to calculate · Other tools · Added by hand | Aprender com dados · Tipos de modelos · Formas de calcular · Outras ferramentas · Adicionados à mão |
| Box | {0} plug-ins can be updated | {0} plug-ins podem ser atualizados |
| Box | {0}. Your models don't change. You restart UnBBayes when you are ready. | {0}. Seus modelos não mudam. Você reinicia o UnBBayes quando quiser. |
| Box | Updating {0} plug-ins · {0} are ready. What is already updated is kept if you cancel. | Atualizando {0} plug-ins · {0} estão prontos. O que já foi atualizado fica, se você cancelar. |
| Box | {0} was not updated · {0} was not installed · {0} was not removed | {0} não foi atualizado · {0} não foi instalado · {0} não foi removido |
| Box | {0} plug-ins were not updated · Open a plug-in to see why. | {0} plug-ins não foram atualizados · Abra um plug-in para ver o motivo. |
| Reason | The file that arrived isn't the one we published, so it was deleted. You still have {0}. Try again. If it happens again, tell us. | O arquivo recebido não é o que publicamos, por isso foi apagado. Você continua com a {0}. Tente de novo. Se acontecer outra vez, avise-nos. |
| Reason, a new plug-in | The file that arrived isn't the one we published, so it was deleted. Try again. If it happens again, tell us. | O arquivo recebido não é o que publicamos, por isso foi apagado. Tente de novo. Se acontecer outra vez, avise-nos. |
| Reason | The download stopped. | O download parou. |
| Reason | The download isn't ready. | O download não está pronto. |
| Reason | UnBBayes couldn't save the plug-in in {0}. | O UnBBayes não conseguiu salvar o plug-in em {0}. |
| Reason | It needs UnBBayes {0}, and this is {1}. | Ele precisa do UnBBayes {0}, e este é o {1}. |
| Reason | {0} would stop it. ({0} with its version) | {0} faria com que ele parasse de funcionar. |
| Box, after the restart | A file was in use, so you still have {0}. UnBBayes tries again at the next start. | Um arquivo estava em uso, por isso você continua com a {0}. O UnBBayes tenta de novo quando for aberto. |
| Box, after the restart | The other {0} changes are made. | As outras {0} mudanças foram feitas. |
| Box | Another UnBBayes is open. Close it to change plug-ins here. | Há outro UnBBayes aberto. Feche-o para alterar plug-ins aqui. |
| Box | Restart UnBBayes first. The last start couldn't finish its changes. {0} may be missing until then. | Reinicie o UnBBayes antes. A última abertura não conseguiu terminar as mudanças. {0} pode faltar até lá. |
| Box | The changes that waited can't be read. UnBBayes can put them aside and start again without them. Nothing is deleted. A plug-in may be missing until then. · Put them aside and restart | Não é possível ler as mudanças que esperavam. O UnBBayes pode deixá-las de lado e abrir de novo sem elas. Nada é apagado. Um plug-in pode faltar até lá. · Deixar de lado e reiniciar |
| Box | UnBBayes still can't finish its changes. A file in this folder is in use: {0}. Close the program that uses it, or restart the computer. {1} may be missing until then. | O UnBBayes ainda não conseguiu terminar as mudanças. Um arquivo desta pasta está em uso: {0}. Feche o programa que o usa, ou reinicie o computador. {1} pode faltar até lá. |
| Box | UnBBayes can't write in its plug-ins folder: {0}. Check that you may change files there. | O UnBBayes não consegue gravar na pasta de plug-ins: {0}. Verifique se você pode alterar arquivos nela. |
| Box | UnBBayes can't change plug-ins in this folder, because it can't tell whether another UnBBayes uses it: {0} | O UnBBayes não pode alterar plug-ins nesta pasta, porque não consegue saber se outro UnBBayes a usa: {0} |
| Box, several | The files that arrived aren't the ones we published, so they were deleted. Try again. If it happens again, tell us. | Os arquivos recebidos não são os que publicamos, por isso foram apagados. Tente de novo. Se acontecer outra vez, avise-nos. |
| Reason, after *couldn't save* | The disk is full. · UnBBayes may not change files there. · A file there may be in use. | O disco está cheio. · O UnBBayes não pode alterar arquivos nela. · Um arquivo dela pode estar em uso. |
| Reason, after the restart | It needs {0}. · It can only change together with {0}. · It needs another plug-in that wasn't changed. | Ele precisa de {0}. · Ele só pode mudar junto com {0}. · Ele precisa de outro plug-in que não foi alterado. |
| Reason, after the restart, a new plug-in | A file was in use. UnBBayes tries again at the next start. | Um arquivo estava em uso. O UnBBayes tenta de novo quando for aberto. |
| Box, after the restart, one | The other change is made. | A outra mudança foi feita. |
| Box, two or more | {0} may be missing until then. (several names) | {0} podem faltar até lá. |
| Card, two versions | Version {0} needs {1}, so {2} is in use. ({1} is another plug-in) | A versão {0} precisa de {1}, por isso a {2} está em uso. |
| Link, when UnBBayes is too old | Open the download page | Abrir a página de download |
| Card | Not in use, because it was made for UnBBayes 4. A version for UnBBayes 5 is ready. | Não está em uso, porque foi feito para o UnBBayes 4. Há uma versão para o UnBBayes 5. |
| Card | Not in use, because it was made for UnBBayes 4. You can leave it here or remove it. | Não está em uso, porque foi feito para o UnBBayes 4. Você pode deixá-lo aqui ou removê-lo. |
| Row and card, when the last start couldn't finish | The update isn't finished. · The installation isn't finished. · The removal isn't finished. | A atualização não terminou. · A instalação não terminou. · A remoção não terminou. |
| Card | Updated. It works after the restart. | Atualizado. Funciona depois de reiniciar. |
| Row | Not updated. You still have {0}. | Não atualizado. Você continua com a {0}. |
| Row | Goes away at the restart. Your files stay. | Sai ao reiniciar. Seus arquivos ficam. |
| Row, added by hand | Goes away at the restart. Its folder is kept, so no file is lost. | Sai ao reiniciar. A pasta dele é guardada, e nenhum arquivo se perde. |
| Row, after *Remove*, with another copy | {0} after the restart, from the folder that UnBBayes 4 uses too. | {0} depois de reiniciar, da pasta que o UnBBayes 4 também usa. |
| Row, after *Remove*, with another copy | {0} after the restart, from your folder. | {0} depois de reiniciar, da sua pasta. |
| Row, after *Remove*, with another copy | Goes away at the restart. {0} stays in the folder that UnBBayes 4 uses too, but isn't used here. | Sai ao reiniciar. A {0} fica na pasta que o UnBBayes 4 também usa, mas não é usada aqui. |
| Row, after *Remove*, with another copy | Goes away at the restart. {0} stays in your folder, but isn't used. | Sai ao reiniciar. A {0} fica na sua pasta, mas não é usada. |
| Row | {0} would stop {1}. · {0} may stop {1}. | A {0} faria {1} parar de funcionar. · A {0} pode fazer {1} parar de funcionar. |
| Row | Checking which versions work together… | Verificando quais versões funcionam juntas… |
| Stopping another | Update {0} and stop {1}? · {1} {2} doesn't work with {0} {3}. It stops working until there is a new version of it. Your models don't change. · Update {0} | Atualizar {0} e parar {1}? · {1} {2} não funciona com {0} {3}. Ele para de funcionar até haver uma versão nova. Seus modelos não mudam. · Atualizar {0} |
| Stopping two or more, row | {0} would stop {1} and {2} more. | A {0} faria {1} e mais {2} pararem de funcionar. |
| Stopping two or more | Update {0} and stop {1} plug-ins? · {2} don't work with {0} {3}. They stop working until there are new versions of them. Your models don't change. | Atualizar {0} e parar {1} plug-ins? · {2} não funcionam com {0} {3}. Eles param de funcionar até haver versões novas. Seus modelos não mudam. |
| Stopping another | Update {0}? · {1} may stop working. | Atualizar {0}? · {1} pode parar de funcionar. |
| Stopping another | UnBBayes found no versions that work together. It couldn't try all of them. | O UnBBayes não encontrou versões que funcionem juntas. Não foi possível testar todas. |
| Remove | {0} comes with UnBBayes, so it stays, but it stops working. | {0} vem com o UnBBayes, por isso fica, mas para de funcionar. |
| After the restart, row | Updated from {0}. · Installed. · Find it in the {0} menu. · Removed. | Atualizado a partir da {0}. · Instalado. · Está no menu {0}. · Removido. |
| After the restart, row | Its folder was kept, with your files in it. · {0} of your files were kept. · Show the files | A pasta foi guardada, com os seus arquivos. · {0} arquivos seus foram guardados. · Mostrar os arquivos |
| Page | Version · Size · Where it is · Where it will be · Needs · Needed by · Reads · Folder | Versão · Tamanho · Onde fica · Onde vai ficar · Precisa de · Usado por · Lê · Pasta |
| Page | {0} is ready · {0} after the restart · {0} came with UnBBayes | A {0} está pronta · {0} depois de reiniciar · A {0} veio com o UnBBayes |
| Page | to download · for the update · on this computer | para baixar · para atualizar · neste computador |
| Page | Nothing else · No other plug-in · and {0} not installed · {0} not installed | Nada mais · Nenhum outro plug-in · e {0} não instalados · {0} não instalados |
| Page | What it is good for · Good to know · New in {0} · All changes | Para que serve · Bom saber · Novo na {0} · Todas as mudanças |
| Page | Open the tutorial · Open the page to try it · How to set it up · Show the folder | Abrir o tutorial · Abrir a página para experimentar · Como configurar · Mostrar a pasta |
| Page | Tutorials and more · open in the browser | Tutoriais e mais · abrem no navegador |
| Page, kinds of links | More tutorials · Tutorials (without a link in the text) · For Java programs · Guide · How it works · News · More | Mais tutoriais · Tutoriais (sem link no texto) · Para programas em Java · Guia · Como funciona · Notícias · Mais |
| Page, news | Show {0} more | Mostrar mais {0} |
| Page, a link without a Portuguese page | | (em inglês) |
| Page, for the screen reader, after *Show 3 more* | {0} more shown | Mais {0} na lista |
| Page, for the screen reader, after a link's title | opens in the browser | abre no navegador |
| Page | Up to date · Go back to {0} | Atualizado · Voltar para a {0} |
| Page | {0} is for UnBBayes 4. This UnBBayes doesn't use it. If you remove it, UnBBayes 4 can't use it any more. · Remove {0} | A {0} é para o UnBBayes 4. Este UnBBayes não a usa. Se você a remover, o UnBBayes 4 não poderá mais usá-la. · Remover a {0} |
| Page | An older copy, {0}, is in your folder. It isn't used. | Há uma cópia mais antiga, a {0}, na sua pasta. Ela não é usada. |
| Page | An older copy, {0}, is in the folder that UnBBayes 4 uses too. It isn't used here. | Há uma cópia mais antiga, a {0}, na pasta que o UnBBayes 4 também usa. Ela não é usada aqui. |
| Page, after a click on *Remove 1.15.0* | {0}: goes away at the restart. Your files stay. | {0}: sai ao reiniciar. Seus arquivos ficam. |
| Page, foot | No internet: updates weren't checked | Sem internet: as atualizações não foram verificadas |
| Page | It is installed twice. One is enough. | Está instalado duas vezes. Uma basta. |
| Page | It is in the program's folder: {0} | Está na pasta do programa: {0} |
| Page | It is in the folder that UnBBayes 4 uses too: {0} | Está na pasta que o UnBBayes 4 também usa: {0} |
| Page, added by hand | Not in use, because it was made for UnBBayes 4. It doesn't name its author. If you know who made it, ask for a version for UnBBayes 5. Until then, leave it here or remove it. | Fora de uso, porque foi feito para o UnBBayes 4. Ele não diz quem é o autor. Se você souber, peça uma versão para o UnBBayes 5. Até lá, deixe-o aqui ou remova-o. |
| Page, added by hand, with an author | Not in use, because it was made for UnBBayes 4. Ask {0} for a version for UnBBayes 5. Until then, leave it here or remove it. | Fora de uso, porque foi feito para o UnBBayes 4. Peça a {0} uma versão para o UnBBayes 5. Até lá, deixe-o aqui ou remova-o. |
| Page, added by hand | This plug-in isn't one of ours, so there is no description. Remove keeps its folder in another place, so no file is lost. | Este plug-in não é um dos nossos, por isso não há descrição. Remover guarda a pasta em outro lugar, e nenhum arquivo se perde. |
| Pictures | Loading the picture… · The pictures need the internet. · The other pictures need the internet. | Carregando a imagem… · As imagens precisam da internet. · As outras imagens precisam da internet. |
| No internet | Needs the internet | Precisa da internet |
| Tooltip of Try again | Check the connection again | Verificar a conexão de novo |
| Foot | {0} newer versions aren't installed. See their rows. | {0} versões mais novas não estão instaladas. Veja as linhas delas. |
| More plug-ins | Those marked Experimental can still change, and some parts may not work. | Os marcados como Experimental ainda podem mudar, e algumas partes podem não funcionar. |
| Message | no newer version is known | nenhuma versão nova conhecida |
| Buttons | Undo · Restart UnBBayes · Quit UnBBayes · Later | Desfazer · Reiniciar o UnBBayes · Sair do UnBBayes · Depois |
| Button, changes of different kinds | Don't make them | Não fazer |
| Buttons | Cancel · Try again · Tell us · Clear search | Cancelar · Tentar de novo · Avisar · Limpar busca |
| Foot | Restart to use the changes: {0} updated, {1} new, {2} removed. (a count of zero is left out) | Reinicie para usar as mudanças: {0} atualizados, {1} novos, {2} removidos. |
| Foot | Checking for updates… | Verificando atualizações… |
| Foot | Everything is up to date | Tudo está atualizado |
| Row | Downloading, {0} of {1} MB | Baixando, {0} de {1} MB |
| Row | Waiting | Na fila |
| Row | Updated. Until the restart, {0} is in use. | Atualizado. Até reiniciar, a versão {0} continua em uso. |
| Row | Installed. It appears after the restart. | Instalado. Aparece depois de reiniciar. |
| Row | Also installs {0}. | Instala também: {0}. |
| Row | {0} needs UnBBayes {1}. | A versão {0} precisa do UnBBayes {1}. |
| Row | Version {0} needs UnBBayes {1}, so {2} is in use. | A versão {0} precisa do UnBBayes {1}, por isso a {2} está em uso. |
| Row | Also updates {0}. | Atualiza também: {0}. |
| Row | {0} needs {1}. (*Go back* is off) | {0} precisa da {1}. |
| Row | Undo also takes back {0}. | Desfazer também cancela: {0}. |
| Row | Not updated, because it needs {0} {1}. | Não atualizado, porque precisa de {0} {1}. |
| Row | {0} is now part of {1}. · Replace | {0} agora faz parte de {1}. · Substituir |
| Remove, two in all | Remove {0} too? | Remover também: {0}? |
| Remove, three or more | Remove {0} and {1} others? | Remover {0} e mais {1}? |
| Remove, three or more | {0} need it and can't work without it. Your files stay. | {0} precisam dele e não funcionam sem ele. Seus arquivos ficam. |
| Remove, three or more | Remove all {0} | Remover os {0} |
| Remove, two in all | {0} needs {1} and can't work without it. Your files stay. | {0} precisa de {1} e não funciona sem ele. Seus arquivos ficam. |
| Remove, two in all | Remove both | Remover os dois |
| Restart | Start it again to use the changes. | Abra-o de novo para usar as mudanças. |
| Restart | Close the other UnBBayes first. | Feche antes o outro UnBBayes. |
| After the restart | Don't update · Don't install · Don't remove | Não atualizar · Não instalar · Não remover |
| Start page | {0} plug-ins were changed. Show | {0} plug-ins foram alterados. Mostrar |
| Start page | More plug-ins… | Mais plug-ins… |
| No internet | UnBBayes can't reach the internet. The plug-ins you have keep working. | O UnBBayes não consegue acessar a internet. Os plug-ins que você tem continuam funcionando. |
| List | The list of plug-ins can't be read right now. Try again later. | Não é possível ler a lista de plug-ins agora. Tente mais tarde. |
| List | This UnBBayes is too old for the list of plug-ins. Update UnBBayes. | Este UnBBayes é antigo demais para a lista de plug-ins. Atualize o UnBBayes. |
| Empty | You have every plug-in. | Você tem todos os plug-ins. |
| Search | No plug-in matches “{0}”. | Nenhum plug-in corresponde a “{0}”. |
| Problem | It needs {0}, which isn't installed. | Precisa de {0}, que não está instalado. |
| Problem | It needs {0}, which can't be used either. | Precisa de {0}, que também não pode ser usado. |
| Problem | It needs {0} {1} or newer, and {2} is installed. | Precisa de {0} {1} ou mais novo, e a versão instalada é a {2}. |
| Problem | It needs UnBBayes {0}, and this is {1}. | Precisa do UnBBayes {0}, e este é o {1}. |
| Problem | Made for UnBBayes {0}, so it isn't in use. | Feito para o UnBBayes {0}, por isso não está em uso. |
| Problem | It didn't start. Remove it and install it again. | Não iniciou. Remova-o e instale-o de novo. |
| Problem | It and {0} need each other, so neither can start. Tell its author. | Ele e {0} precisam um do outro, por isso nenhum inicia. Avise o autor. |
| Message | {0} plug-ins need your attention | {0} plug-ins precisam de atenção |
| Message | {0} changes couldn't be made | {0} mudanças não puderam ser feitas |

Counts of one have words of their own, for example *1 plug-in was changed.* / *1 plug-in foi alterado.* and *1 newer version isn't installed. See its row.* / *1 versão mais nova não está instalada. Veja a linha dela.*

## For whoever builds it

**The texts, the pictures and the published list** are described in [`plugin-pages/README.md`](https://github.com/UnBBayes/unbbayes/blob/main/plugin-pages/README.md): what is in a plug-in's folder, who writes it, what the list has and where it is.
What holds Core 5.0 is in [the Uber TL's ruling](https://github.com/UnBBayes/unbbayes/issues/1788#issuecomment-8084601834): the list and a page for all 27, and screenshots for MEBN, Learning, Object-oriented networks and MEBN Learning.

**Screenshots:** a PNG with a size limit, from the fixed address, with its SHA-256 in the list. Those inside UnBBayes have at most 5 MB together, and a check fails above that.

**The files:**

- A ZIP is unpacked only inside its own new folder. A file name in it that points elsewhere stops the installation. The new folder takes the old one's place only when it is complete.
- The manager notes the files and fingerprints of each plug-in that it installs, so that it can find the user's own files later. Core brings the same note for the plug-ins of its download.

## Keyboard and accessibility

| Where | Key | What happens |
|---|---|---|
| List | when it opens | The focus is in the search field |
| List | Tab | Views, search, the box on top, the cards, **the list as one stop**, the foot |
| List | ↑ ↓ | Between rows: down the left column, then down the right one. Home and End go to the first and the last |
| List | Tab in a row | To the button of that row, and then to the foot |
| List | Enter | Opens the page |
| Page | when it opens | The focus is on the title, so a screen reader reads it first |
| Page | Esc, or *‹* | Back to the same row. If the row has gone, to the next one in its theme, or else to the theme's title. From a search, back to the search with its words |
| Search | Esc | The first one clears the text |
| List | Esc | Closes the window. **While something is being downloaded it does nothing;** *Cancel* or *Close* stops it |

- A screen reader hears the plug-in's name with each button: *Update MEBN to 2.0.1*, not *Update*. A screenshot's line is its text.
- Changes of a row are announced once each: downloading, ready, not updated. The percentages aren't read out. A new box on top is announced with its title.
- After a click, the focus stays on the row, on the button that replaced the old one.
- No state is told by colour alone: each has its sentence, and the icon only helps. Text has a contrast of at least 4.5:1, in light and dark.
- **Tutorials and more:** Tab goes through the links as they are read: kind by kind, from top to bottom, and never row by row across the columns. A link that gets the focus scrolls into view. Enter opens it.
  *Show 3 more* is a button; after it the focus is on the first post that it showed, and the screen reader says *3 more shown*. The heading of the section and the names of the kinds are headings for the screen reader, and each kind is a list with its number of links.
- **A grey link** keeps the focus and says *Needs the internet*, so nobody loses the place when the connection goes.

## Key decisions

- **D1. Two views, not one long list.** What I have and what I could add are two questions, and 27 rows with every kind of button can't be read.
- **D2. Changes wait for the restart.** Windows doesn't let a program replace a file that is in use, and models that are open may need the old
  version. Waiting also makes *Undo* free. Should loading without a restart come later, only the strip goes away.
- **D3. Remove doesn't ask.** *Undo* is better than a question that everybody answers with yes.
- **D4. The row names what a plug-in needs only when the click would add or update one.** The whole list is on its page.
- **D5. Files come only from UnBBayes's own releases on GitHub,** over HTTPS, each with its published SHA-256. The window has no field for an address.
- **D6. UnBBayes looks for updates only when this window opens,** or when the start message has refused plug-ins to name. Nothing about the user or
  the installed plug-ins is sent. GitHub sees that a screenshot is loaded, as with a download.
- **D7. A plug-in that comes with UnBBayes can't be removed or switched off.**
- **D8. The user's own files are kept, without a question.** People don't know that a model they saved is inside a plug-in's folder, so a question about it would not help them.
- **D9. After *Restart UnBBayes* the window opens again.** It is the only moment when *where is it now?* and *what couldn't be done?* have a reader.
- **D10. An old copy that a newer one replaces isn't a problem.** It gets a quiet line on its page, no message and no number.
- **D11. Each major version has its own plug-ins folder.** Nobody expects a click in one program to take a plug-in away from another. The cost is a second copy on the disk, which **Remove 1.24.0** takes away.
- **D12. A plug-in stays in its theme, whatever happens to it.** Groups such as *Updates* or *After the restart* would move a row away from under the pointer. The box on top has the summary instead.
- **D13. The page opens in the place of the list,** not beside it. So it has room for screenshots, and it works at 200% text.
- **D14. An update that stops another plug-in is the user's choice,** never part of *Update all*.
- **D15. Every link that exists, by kind,** as Rommel asked. The kinds have fixed names and a fixed order, so the same thing stands at the same place on all pages.
- **D16. *Open the tutorial* stays in the text, and the list doesn't repeat it.** The list is below the edge on a page with screenshots, so the first tutorial would be missed there. *More tutorials* says that one stands elsewhere. This keeps the Uber TL's rule that a page is shown once.
- **D17. Only news is shortened.** It grows with every release, and an old post is seldom what somebody looks for. Tutorials and guides stay few.
- **D18. A link names a path of ours, and never an address** ([ruling of the Uber TL](https://github.com/UnBBayes/unbbayes/issues/5118)). Whoever can change the list can't send people to another site.

## Risks

- **Risk:** the fingerprint and the file come from the same place, so somebody who takes over the releases can change both. The check catches broken and mixed-up
  files, and a file changed on its way. Signatures are a non-goal here.
- **Risk:** an update breaks something. **Go back** and **Remove** work also when the plug-in doesn't start, because the manager doesn't need it.

- **Risk:** a page moves, and an old list still names it. Check 1 turns red with the move, so the link is corrected in the same pull request. UnBBayes reads the list when the window opens, so the corrected link reaches everybody who is online, and without the internet no link opens.
- **Risk:** a page tells of a newer version than the installed one. This happens today with *Open the tutorial* too. The links don't depend on the version, so the list stays simple. *Update* is on the same page.

## Plan

Seven parts, each an issue of its own ([the split](https://github.com/UnBBayes/unbbayes/issues/1788#issuecomment-8084825163)). What each one is done with is in its issue.

| Part | Builds |
|---|---|
| 1 · [#4065](https://github.com/UnBBayes/unbbayes/issues/4065) | A folder for each plug-in, its check, and the published list |
| 2 · [#4066](https://github.com/UnBBayes/unbbayes/issues/4066) | Get a file, check it and unpack it |
| 3a · [#4067](https://github.com/UnBBayes/unbbayes/issues/4067) | What waits for the restart, *Undo*, and the exchange of the files |
| 3b · [#4068](https://github.com/UnBBayes/unbbayes/issues/4068) | The user's own files are kept |
| 4a · [#4069](https://github.com/UnBBayes/unbbayes/issues/4069) | The window with both lists |
| 4b · [#4070](https://github.com/UnBBayes/unbbayes/issues/4070) | What the window shows when something goes wrong |
| 5 · [#4071](https://github.com/UnBBayes/unbbayes/issues/4071) | The page of a plug-in |
| 6 · [#4072](https://github.com/UnBBayes/unbbayes/issues/4072) | UnBBayes 5's own folder, and the message at the first start |
| 7 · [#4073](https://github.com/UnBBayes/unbbayes/issues/4073) | Guide pages and tutorials |

Part 8, the links ([#5118](https://github.com/UnBBayes/unbbayes/issues/5118)), comes after the first seven. The PM makes an issue for each piece after Rommel's yes:

| Piece | Builds | Done when |
|---|---|---|
| 8a | The field `links`, its three checks, and how UnBBayes reads it | Each form that isn't allowed is left out, with a test for each character. A page that is in `tutorial` and `links` is shown once. A page without `links` and one with an unknown field are shown as today |
| 8b | *Tutorials and more* in the window | It looks like the pictures here in light and dark, in both languages, at 200% and without the internet, and every link can be reached with the keyboard |
| 8c | The links of MEBN | MEBN's 12 links of the list are there, so that 8b is tried with a long list |
| 8d | The links of the other 26, with their screenshots | The table below is in the `page.json` files. It holds no release |

8a comes first, because installed programs have to be able to read the field. 8a, 8b and 8c are in the final 5.0.0; 8d comes through the list.

The texts are [#4060](https://github.com/UnBBayes/unbbayes/issues/4060) and the screenshots [#4062](https://github.com/UnBBayes/unbbayes/issues/4062). The product designer looks at real pictures of 4a, 4b and 5: light and dark, in both languages, also at 200% text.
