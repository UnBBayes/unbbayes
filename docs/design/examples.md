# Examples: one window, and a page for each

**Status:** In review — **Issue:** [#5137](https://github.com/UnBBayes/unbbayes/issues/5137), with [#5134](https://github.com/UnBBayes/unbbayes/issues/5134) — **Updated:** 2026-12-31

UnBBayes comes with example models, so that a new user has something to open, and a teacher something to show. This page
designs how a person finds one, understands it before opening it, and knows what to try. It covers UnBBayes itself, its
gallery and all 27 plug-ins.

**In short:** *Open example…* and *Open from gallery…* become one window, **Examples**. On the left is the list, in groups. On
the right each example has a page: real pictures of the model, what it is about, something to try with the answer to expect,
who made it, and a tutorial. The Start page shows its examples in the same groups.

Rommel saw a first draft on 31 December 2026: *"Right direction for the gallery, but add made by for the mebn models as
well."* And then: *"How about the procurement fraud one from me?"* Both are in this page. Nothing is built before his yes to it.

## Problem

- **Two windows for one wish.** *File › Open example…* has the 18 examples on this computer, *File › Open from gallery…* 27
  models that are downloaded. Two models, Asia and ALARM, are in both. A person must know the difference before they look.
- **A name and one line say too little.** What is in it? What could I learn from it? Is it 4 nodes or 400?
- **After opening, nothing says what to do.** The tutorials know, but the example doesn't lead to them.
- **Plug-ins have the most special models and show them least.** Only MEBN names its examples. For the others, the list
  shows file names, such as `5part2c.net`. So *Fraud in public procurement*, with a
  tutorial of its own, is in no list.
- **The Start page shows six examples, none with numbers** (#5134), although nodes that are numbers are new in UnBBayes.

## Goals and non-goals

**Goals**

- One place for every example: those of UnBBayes, of the gallery and of each plug-in.
- Before opening: see the model, read what it is about in under a minute, know what to try and what comes out.
- Every number on a page was calculated by UnBBayes, and a test calculates it again in each build.
- An installed example works without internet, and so do its texts and pictures.
- An old `examples.json`, or none, works as today.

**Non-goals**

- Examples that people send in, stars and comments. The web gallery has [its own design](web-gallery.md).
- A tour inside a model after it is open. The tutorials do that.
- New example models for each plug-in. This page uses the files they have. The two new ones are for the Start page (#5134).

## Who it is for

A person who has just installed UnBBayes and wants to see what it can do. A teacher who looks for a model for tomorrow's
class. A researcher who has a new plug-in and wants to see one model that works.

## The window

The window has one name everywhere: *File › Examples…*, and the card *Examples…* on the Start page. *See its … examples* on a
plug-in's page opens it too, with that plug-in chosen.

![The window Examples: at the left the list in groups, at the right the page of Chest clinic with a picture, what it is about and two things to try](../assets/design/examples/light/02-asia.png#only-light)
![The window Examples: at the left the list in groups, at the right the page of Chest clinic with a picture, what it is about and two things to try](../assets/design/examples/dark/02-asia.png#only-dark)

In Portuguese:

![The same window in Portuguese: Exemplos, Clínica torácica](../assets/design/examples/light-pt/02-asia.png#only-light)
![The same window in Portuguese: Exemplos, Clínica torácica](../assets/design/examples/dark-pt/02-asia.png#only-dark)

**The list, at the left**

- Search looks at the name, the line, the authors, the group and the kind, in both languages. Capitals and accents make no
  difference. *All kinds* narrows the list to one kind of model or one plug-in.
- The groups are by what a person wants, not by where a file comes from: *Start here*, *Decisions*, *Nodes that are numbers*,
  *From research and practice*, *Large networks*, *Many ships, rooms or patients*. An installed plug-in can add *Large
  networks in parts*, *Data to learn from*, *From tables of a database* and *Ontologies*. An empty group isn't shown.
- An example is in one group only. The number beside the heading says how many the group has.
- **↓** means that the model is downloaded when it is opened. Its tooltip and its name for a screen reader say so in words.
- With UnBBayes and MEBN there are 44: 11 of UnBBayes, 8 of MEBN and 27 of the gallery, less the two that were there twice.
  35 are installed and 9 are downloaded. See [the gallery's models](#the-gallerys-models).
- Two models of the same thing have names that say the difference: *HEPAR II, one patient* (the gallery's network) and
  *Hepar II, many patients* (MEBN's model).

**The page, at the right**

| Part | What it says | If it is missing |
|---|---|---|
| Head | Small picture, name, one line, kind, where it comes from, *Open* | Always there |
| Facts | Kind, size, what it shows, who made it, licence or plug-in. Five at most | Each one is left out |
| Pictures | The model itself, painted by UnBBayes. See [below](#the-pictures) | The space isn't kept |
| What it is about | 3 to 5 short sentences. It says when numbers were made up for teaching | Left out |
| Something to try | One or two steps, each with what comes out | Left out |
| Tutorial | Its title and how long it takes. Opens in the browser | Left out |
| Made by · Source | Full names, and the paper, book or page | Left out. We never guess a name |
| Changed by us | Only for the gallery: what we changed in one line, and *Everything we changed*, which opens the full list below it | Never, for a converted model |

A plug-in's page in [the plug-in manager](plugin-manager.md) has the same order: head, facts, pictures, texts, links.

**At the bottom** are the two things the gallery has today: *Get all for work without internet…* and *Open from an address…*,
each with its window as it is now.

### What *Open* does

| Kind | *Open* |
|---|---|
| Bayesian network, decision network, nodes that are numbers | The network in a new tab, in *Beliefs*, as the Start page does today |
| MEBN model, ontology | The MEBN editor, with the MFrag of the question and *Ask* beside it |
| Network in parts (multiply sectioned, object-oriented) | The plug-in's window, with all the parts |
| Data table | The first step of learning, with the file or the tables chosen |
| Relational model (PRM) | The plug-in's window, with schema and rows |

The model is a copy, by [the rules of #2905](https://github.com/UnBBayes/unbbayes/issues/2905#issuecomment-8008073232), and
the window closes. If the model can't be opened, the window stays and says why.

## One page for each kind of model

**A decision.** *Something to try* says what the best choice is, and when it changes.

![Oil wildcatter: with the test 22.5, without it 20.0](../assets/design/examples/light/03-oil.png#only-light)
![Oil wildcatter: with the test 22.5, without it 20.0](../assets/design/examples/dark/03-oil.png#only-dark)

**Nodes that are numbers.** Its small picture has curves, because four boxes would say little.

![Machine temperature: at 88 °C a fault has 36.9%](../assets/design/examples/light/04-machine.png#only-light)
![Machine temperature: at 88 °C a fault has 36.9%](../assets/design/examples/dark/04-machine.png#only-dark)

**A MEBN model with its facts.** The step names the question that the example already offers and the facts to choose.

![Star Trek: the answer 85.0%, with the two nodes it depends on, and Made by with all names](../assets/design/examples/light/05-trek.png#only-light)
![Star Trek: the answer 85.0%, with the two nodes it depends on, and Made by with all names](../assets/design/examples/dark/05-trek.png#only-dark)

**Fraud in public procurement,** by Rommel Carvalho, is a MEBN model too. It asks which procurement needs a closer look.

![Fraud in public procurement: procurement 1 should be investigated, with 83.0%](../assets/design/examples/light/19-fraud.png#only-light)
![Fraud in public procurement: procurement 1 should be investigated, with 83.0%](../assets/design/examples/dark/19-fraud.png#only-dark)

This is the version for MEBN alone (`examples/mebn/CGU/FraudInPublicProcurement-v04.ubf`, with the facts of `…-v03-all.plm`).
It isn't in any download today. Tried for this design on 31 December, in the new MEBN editor and without a window:

| Question | Answer |
|---|---|
| doFurtherInvestigation(procurement1) | 83.0%, in a network of 50 nodes |
| The same, without the fact that firm 1 is suspended | 45.5% |
| The same, without the fact that the two persons live at the same address | 75.5% |
| doFurtherInvestigation(procurement2) | 75.6%, in a network of 92 nodes |

So it goes into MEBN's list, and a person without PR-OWL 2 sees it. Before that its implementer gives the two files names
without a version, writes the offered question, finds the cause of the one warning that the editor shows while it builds the
network (a context node of one MFrag), and compares the answers with values worked out another way. The other facts file,
`…-KB.plm`, has older names and doesn't fit this version.

**A model of the gallery.** It has two decisions, but no value for any outcome. So the page says what UnBBayes can't do with
it, and *Something to try* compares the effects. The last line says what we changed in the file.

![Brown trout: a good habitat goes from 0.8% to 19.7%](../assets/design/examples/light/08-trout.png#only-light)
![Brown trout: a good habitat goes from 0.8% to 19.7%](../assets/design/examples/dark/08-trout.png#only-dark)

**A network in parts.**

![A starship in five parts: an observation in one part changes another](../assets/design/examples/light/09-parts.png#only-light)
![A starship in five parts: an observation in one part changes another](../assets/design/examples/dark/09-parts.png#only-dark)

**An ontology with probabilities.** The first one is Rommel's model again, as an ontology of PR-OWL 2 RL, with 17
MFrags. It is in that plug-in's download already, and only that plug-in reads it. Its tutorial is
[part of the PR-OWL 2 tutorial](../tutorials/prowl2.md), in [Portuguese](../pt/prowl2.md) too. The pictures of the model are
today's, and the script paints them anew.

![Fraud in procurement, an ontology: isSuspiciousProcurement has 70.1%](../assets/design/examples/light/20-fraudowl.png#only-light)
![Fraud in procurement, an ontology: isSuspiciousProcurement has 70.1%](../assets/design/examples/dark/20-fraudowl.png#only-dark)

The second has its facts inside the ontology, so PR-OWL 2 alone answers it.

![Vehicles in an ontology: tracked, with 96.8%](../assets/design/examples/light/10-owl.png#only-light)
![Vehicles in an ontology: tracked, with 96.8%](../assets/design/examples/dark/10-owl.png#only-dark)

**A data table.** It isn't a model yet, so the picture is what comes out of it.

![Patients of the chest clinic: 1,000 cases, and the network learned from them](../assets/design/examples/light/11-data.png#only-light)
![Patients of the chest clinic: 1,000 cases, and the network learned from them](../assets/design/examples/dark/11-data.png#only-dark)

**A relational model.**

![Blood types in a family: type O goes from 31.1% to 55.7%](../assets/design/examples/light/12-prm.png#only-light)
![Blood types in a family: type O goes from 31.1% to 55.7%](../assets/design/examples/dark/12-prm.png#only-dark)

**A plug-in that only calculates.** It has no model of its own. It names up to three examples to try it with, and the page
says how.

![The list for Gibbs sampling: Chest clinic, Alarm and Pathfinder](../assets/design/examples/light/13-gibbs.png#only-light)
![The list for Gibbs sampling: Chest clinic, Alarm and Pathfinder](../assets/design/examples/dark/13-gibbs.png#only-dark)

## The pictures

**What they are.** UnBBayes paints them from the model, in light and dark and in both languages. They are never drawn by hand
and never a photo of a screen. The page shows the one for the theme and language in use.

**How to move.** Arrows and dots below the picture. It never moves by itself. With one picture there are no arrows and no
dots. The first is the most telling one, not always the first step: the page of Machine temperature begins with the curves.
At the last picture, the right arrow goes to the first one.

**Each has a caption** of one line, which is seen, and a description of one or two sentences for a screen reader.

**Larger.** A click on the picture, or Enter, fills the window with it. The names in the nodes can be read there. Esc goes
back to the page, with the same picture.

![A picture shown larger, with arrows and its caption](../assets/design/examples/light/07-big.png#only-light)
![A picture shown larger, with arrows and its caption](../assets/design/examples/dark/07-big.png#only-dark)

**MEBN's five pictures** always come in this order: the whole model, one MFrag, the facts, the network for the question, the
answer. The answer shows the question's node with the nodes it depends on, because the whole network (35 nodes here) can't be
read at this size. The page opens at the first one. The picture of the page above shows the fifth.

![Star Trek's five pictures beside each other](../assets/design/examples/light/06-five.png#only-light)
![Star Trek's five pictures beside each other](../assets/design/examples/dark/06-five.png#only-dark)

The same five serve the page *New MTheory* ([#4747](https://github.com/UnBBayes/unbbayes/issues/4747)): its cards stay as they
are, and *More about it* on a card opens this page.

**How many and how large.** One to three for each example, five for MEBN. The 32 pictures made for this design have 29 KB on
average, 68 KB at most. Each picture exists four times, so an example with three needs about 350 KB, and one of MEBN about
1 MB.

- **Installed examples have their pictures in the download,** with at most 100 KB each picture. That adds about 4 MB for
  UnBBayes' own 11, 4 MB for the gallery's 16, and 8 MB for MEBN's 8.
- **A model that is downloaded** gets its pictures from the same fixed address, when its page is opened. They are kept on the
  computer. *Get all for work without internet…* gets them too.
- The same part, with arrows, dots and captions, shows the screenshots on a plug-in's page
  ([#4062](https://github.com/UnBBayes/unbbayes/issues/4062)).

## States

![Four states: downloading, a file that isn't the one we checked, no internet, and a plug-in that isn't installed](../assets/design/examples/light/15-states.png#only-light)
![Four states: downloading, a file that isn't the one we checked, no internet, and a plug-in that isn't installed](../assets/design/examples/dark/15-states.png#only-dark)

| State | What the person sees |
|---|---|
| Downloading | A bar with the size, and *Cancel* in the place of *Open*. Another example can be looked at meanwhile. If a person opens another one, the first download stops |
| The file isn't the one we checked (SHA-256) | Nothing is opened. One line says so, with *Try again* |
| The source didn't answer, or the file is too large or can't be read | Today's messages of the gallery, in the same place |
| No internet | Installed examples work. For the others, *Open* is grey and one line says why. A picture that isn't on the computer yet: *The pictures need the internet.* |
| Downloaded before | Opens without internet. The arrow ↓ is gone. The file is checked again |
| Its plug-in isn't installed | *Get the plug-in…* in the place of *Open*. It opens the plug-in's page |
| UnBBayes' own examples are missing: the folder `examples` was moved or deleted | The list has what is left: plug-ins and downloads. The page says what is missing and how to get it back. On the Start page, *Try an example* isn't shown |
| A plug-in without examples | It isn't in the list of *All kinds*, and its page has no *See its examples* |
| No texts or pictures yet | Head and the facts we know, and one line: see the picture below |
| A list or a picture that can't be read | The example shows without it. No error for the person, one line in the log |

![HEPAR II has no texts yet: head, three facts and one line](../assets/design/examples/light/16-plain.png#only-light)
![HEPAR II has no texts yet: head, three facts and one line](../assets/design/examples/dark/16-plain.png#only-dark)

**No examples of UnBBayes.** Only when somebody moved the folder. The window still opens.

![UnBBayes' own examples are missing: the list has 17 others, and the page says how to get them back](../assets/design/examples/light/21-none.png#only-light)
![UnBBayes' own examples are missing: the list has 17 others, and the page says how to get them back](../assets/design/examples/dark/21-none.png#only-dark)

**Plug-ins that aren't installed.** The list shows only what can be opened. A search also looks at the others and shows them
last, under *In plug-ins you don't have*. So a person who searches for *ontology* learns that there is something, and nobody
scrolls past what doesn't work.

![A search for vehicle: two examples of MEBN, and one in a plug-in that isn't installed](../assets/design/examples/light/14-search.png#only-light)
![A search for vehicle: two examples of MEBN, and one in a plug-in that isn't installed](../assets/design/examples/dark/14-search.png#only-dark)

**Nothing found, and a narrow window.** Below 760 px the window shows the list first and then the page, with *‹ All examples*
to go back. The texts go below the picture.

![Left: nothing found for zebra. Right: the page in a narrow window](../assets/design/examples/light/17-narrow.png#only-light)
![Left: nothing found for zebra. Right: the page in a narrow window](../assets/design/examples/dark/17-narrow.png#only-dark)

## The Start page

This replaces *The six examples* of [the Start page](core-5.md#start-page).

![The Start page with nine examples in three groups](../assets/design/examples/light/01-start.png#only-light)
![The Start page with nine examples in three groups](../assets/design/examples/dark/01-start.png#only-dark)

- Three groups of three, so nine cards instead of six. A group is shown only when it has three, so no row has holes.
- *Examples…* stands at the left, beside the other ways to start, and says how many there are. It takes the place of today's
  *Open an example…* and *All examples…*.
- *Learn* has three tutorials with their time, *All tutorials*, and *What's new in this version*
  ([#5135](https://github.com/UnBBayes/unbbayes/issues/5135)).

| Group | First version | When the two new examples exist |
|---|---|---|
| Start here | Chest clinic, Wet grass, Machine temperature | Chest clinic, Wet grass, Monty Hall |
| Decisions | Oil wildcatter, Car buyer, Mildew | the same |
| Nodes that are numbers | not shown: only one example | Machine temperature, Iris flowers, When to leave |
| Large networks | Alarm, Pathfinder, Congenital heart disease | the same, below the others. The page scrolls |

![The Start page later, with the group Nodes that are numbers](../assets/design/examples/light/18-numbers.png#only-light)
![The Start page later, with the group Nodes that are numbers](../assets/design/examples/dark/18-numbers.png#only-dark)

**Two examples are still to be made**, by Core's implementer, as part 3 of #5134. They don't hold Core 5.0.0:

- **Iris flowers:** which of three kinds is it, from the size of its petals? From Fisher's measurements (1936), one curve for
  each measurement. The gallery's *Iris flowers, in ranges* has the same data with states, so the two can be compared.
- **When to leave:** leave earlier, or risk being late? A travel time in minutes, a decision and what being late costs. Its
  numbers are made up for teaching, and the page says so.

A new example must survive *Save* and opening again, and its answers are compared with values worked out another way.
**Monty Hall** is a file of the gallery. It can stand on the Start page because it is [installed](#the-gallerys-models).

The left column in Portuguese:

![The Start page in Portuguese](../assets/design/examples/light-pt/01-start.png#only-light)
![The Start page in Portuguese](../assets/design/examples/dark-pt/01-start.png#only-dark)

The window opens as fast as before: the small pictures come from the list, as today, and no example is read.

## What a plug-in delivers

The list `examples/examples.json` exists already, with these fields: `file`, `name`, `description`, `nodes`, `size`, `picture`
(the small drawing), and for MEBN `question` and `evidence`. They stay as they are. The new fields are optional. An old list
works in the new window, and an older UnBBayes ignores what it doesn't know. One whole entry:

```json
{
  "file": "mebn/StarTrek/StarTrek.ubf",
  "name": {"en": "Star Trek", "pt": "Star Trek"},
  "description": {"en": "Which starships are a danger?", "pt": "Quais naves são um perigo?"},
  "size": {"en": "8 MFrags", "pt": "8 MFrags"},
  "picture": {"frames": [[566, 0, 467, 330]], "nodes": [[800, 57, "v"]], "arcs": [[5, 6]]},
  "question": {"text": {"en": "Can starship ST4 harm us, at T1?", "pt": "A nave ST4 pode nos causar dano, em T1?"},
    "node": "HarmPotential", "arguments": ["ST4", "T1"], "evidence": "mebn/StarTrek/KnowledgeBase_Situation1.plm"},
  "evidence": [{"file": "mebn/StarTrek/KnowledgeBase_Situation1.plm",
    "name": {"en": "Four starships around ours", "pt": "Quatro naves ao redor da nossa"}}],

  "id": "star-trek",
  "group": "many",
  "kind": "mebn",
  "shows": {"en": ["Distance and class", "decide the danger"], "pt": ["Distância e classe", "decidem o perigo"]},
  "about": {"en": ["Your starship meets others in space. …"], "pt": ["Sua nave encontra outras no espaço. …"]},
  "steps": [{"do": {"en": "Press *Ask…* …", "pt": "Clique em *Perguntar…* …"}, "expect": {"en": "*85.0%*", "pt": "*85,0%*"}}],
  "pagePictures": [{"file": "pictures/star-trek-5", "caption": {"en": "…", "pt": "…"}, "alt": {"en": "…", "pt": "…"}}],
  "tutorial": {"page": "tutorials/mebn/", "title": {"en": "A first question in MEBN", "pt": "Uma primeira pergunta em MEBN"}, "minutes": 15},
  "madeBy": {"names": "Paulo C. G. Costa and Kathryn B. Laskey", "inUnBBayes": "Shou Matsumoto, Laécio Santos and Rommel Carvalho"},
  "source": {"text": "P. C. G. Costa, K. B. Laskey, “Of Starships and Klingons”, 2005", "url": "https://arxiv.org/abs/1207.1354"},
  "licence": "LGPL"
}
```

The fields after the empty line are new.

| Field | Rule |
|---|---|
| `id` | Small letters, digits and hyphens, once in its list. It never changes after a release. The gallery's models have one already |
| `group`, `kind` | Words from a fixed list. An unknown group goes to *From research and practice*. An unknown kind shows the plug-in's name |
| `shows` | The fact *Shows*: two short lines. The other facts aren't written: *Kind*, *Size*, *Facts* (how many files `evidence` has, or the name and line of the only one), *Made by*, *Licence* and *Comes with* come from the other fields |
| `about`, `steps` | Plain texts. Only `*…*` is read, for bold. At most 5 sentences and 3 steps |
| `pagePictures` | The pictures of the page, at most 5. `picture` stays the small drawing in the list |
| `pagePictures.file` | No ending: UnBBayes adds `-light.png`, `-dark.png`, `-pt-light.png` and `-pt-dark.png`. A missing one falls back to English, then to light |
| `tutorial.page` | A path in our documentation, never another address. Its time shows only if the tutorial itself says it |
| `source.url` | Opens only after a click, in the browser |
| `changed` | Only in the gallery's list: one line and the full text. Its authors, licence and source are there already |
| `tryWith` | For a plug-in that only calculates, in place of `file`: up to three `id`s of UnBBayes' own list, and its steps |

**A list is only data.** `file`, `evidence`, `question.evidence` and `pagePictures.file` must stay inside the plug-in's own folder. A path that leaves it, an
address, or a link in the file system to somewhere else is left out. Tests hold this for `file` and `evidence` today, and get
the same cases for `pagePictures.file`.

```mermaid
flowchart LR
    A[UnBBayes' examples.json] --> L[One list of examples]
    B[Each plug-in's examples.json] --> L
    C[Gallery catalogue.json] --> L
    D[Published list of plug-ins] -- "not installed: only for the search" --> L
    L --> S[Start page]
    L --> W[Window Examples]
    L --> M[New MTheory]
    W --> P[Page with pictures]
    V[Page of a plug-in] --> P2[The same picture part]
    P --> P2
```

**How it is kept right.** Three checks in each build:

1. Every example of the list opens, and each number under *Something to try* is calculated again and compared. MEBN's test of
   this kind, `ExampleQuestionTest`, already exists.
2. The pictures are painted by a script, as the tutorials' pictures are, and a changed model needs new ones.
3. Every text is there in English and Portuguese, every picture has a caption and a description, and every size is within its limit.

## Who made the models

Where *Made by* isn't certain, the line is left out. For MEBN, from the papers and the history of the repository:

| Model | Made by |
|---|---|
| Star Trek | Paulo C. G. Costa and Kathryn B. Laskey ([UAI 2005](https://arxiv.org/abs/1207.1354)). In UnBBayes: Shou Matsumoto, Laécio Santos and Rommel Carvalho |
| Vehicle identification | Kathryn B. Laskey. In UnBBayes: Rommel Carvalho |
| Vehicle identification, with images | Shou Matsumoto, from the model above |
| Drones for hospitals | Shou Matsumoto |
| Server room | Rommel Carvalho, for UnBBayes, 2026 |
| Fraud in public procurement | Rommel Carvalho |
| Fraud in procurement, an ontology | Rommel Carvalho. PR-OWL 2 RL version added by Laécio Santos, in 2016 |
| Conference in Lahore | Kathryn B. Laskey, Paulo C. G. Costa and Terry Janssen ([Fusion 2008](http://seor.vse.gmu.edu/~klaskey/papers/Fusion08_Laskey_etal.pdf)). In UnBBayes: Rommel Carvalho. Later changes: Shou Matsumoto and Laécio Santos |
| Hepar II, many patients | MEBN version added by Laécio Santos. The medical network is HEPAR II, by Agnieszka Oniśko and colleagues |

UnBBayes' own examples get the line from their sources, such as S. L. Lauritzen and D. J. Spiegelhalter for Chest clinic. The
source of Oil wildcatter is confirmed when its page is built.

For Hepar II the history shows who added the MEBN version, not that the same person made it. So the page says *added by*.

## The gallery's models

The Uber TL [read the licences](https://github.com/UnBBayes/unbbayes/issues/5137#issuecomment-8268001894) on 31 December: 21 of
the gallery's models may come with UnBBayes, if their notices come with them. Rommel decides with this page.

| Models | In the first version | Why |
|---|---|---|
| 16 of the BNMA repository | Installed | CC BY 3.0. Title, authors, page, licence and changes are in the first lines of each file |
| Sachs (*Protein signalling*), CHILD, Insurance, Hailfinder, Win95pts (*Printer trouble*) | Downloaded (↓), until one question is answered | Does the permission of bnlearn's author, by email, cover converted copies inside a program that others pass on too? With a clear yes they are installed like the 16 |
| ANDES, HEPAR II, Mildew (MIDAS), Water | Downloaded (↓) | Their licence isn't stated |
| Asia, ALARM | As Chest clinic and Alarm | They are UnBBayes' own files |

- **The window opens the installed file** and doesn't download it. For the five of bnlearn, the list points to bnlearn's site
  today, so their entries get our copy as their source.
- The files are in a folder of their own, `examples/gallery/`, with both `README.md` and both `gallery.yaml`. These say that the models
  are not under UnBBayes' licence.
- **Each page shows, without internet too,** the authors, the source, the licence and what we changed. *Everything we changed* also
  has the lines on no warranty and no endorsement. *Printer trouble* says that bnlearn's copy differs from the original in 269
  of 574 rows.
- **A test on the finished ZIP and on the desktop app:** each model has its notice and the right checksum. A model without a
  notice stops the build.
- **The sentence for authors** in the BNMA `README.md` changes: a model that an author takes back is gone from the next version on.
- All files together have 1.1 MB, and 0.1 MB in the ZIP.

## Every plug-in

Checked in the repository on 31 December 2026: which files each one has under `examples/`, and what it gets.

| Plug-in | Files today | In the window | Drawn above as |
|---|---|---|---|
| UnBBayes itself | 11, with a list | 11 pages | Networks, decision, numbers |
| Gallery | 27 to download | 25 pages, as 2 are UnBBayes' own | Brown trout |
| MEBN | 7, with a list. *Fraud in public procurement* is in the repository only | 8 pages | Star Trek, Fraud |
| PR-OWL 2 | None in its own folder. Its tutorial uses `VehicleIdentification.owl` of the next plug-in | 1 page, *Ontologies*: Vehicles, with a copy of that file | Ontology |
| PR-OWL 2 in Protégé | 6 folders with ontologies: MDA, Procurement Fraud Detection, SPL, VehicleIdentification, requirements, scicast | 1 to 3 more pages, *Ontologies*. Its *Procurement Fraud Detection* is another version of the next row's ontology, with 13 MFrags, so it gets no page beside that one | Ontology |
| PR-OWL 2 RL | `FraudInPublicProcurement.ubf`, with 17 MFrags, and its tutorial's data | 1 page, *Ontologies*: Fraud in procurement | Ontology |
| UMP-ST | `procurement.ump` and one more project | 1 page, *Ontologies*. *Open* shows the project in the plug-in's window | Ontology |
| MEBN Learning | None under `examples/`, but six tables of vehicles and their `database.json` in its jar, behind *Try example tables* | 1 page, *Data to learn from*. *Open* does what *Try example tables* does today | Data table |
| Learning | `Chest_Clinic.txt` (1,000 cases), contact lenses, zoo | 3 pages, *Data to learn from* | Data table |
| Incremental learning | The same cases, and new ones to add | 1 page | Data table |
| Data mining | weather, zoo | 2 pages | Data table |
| Multiply sectioned networks | Star Trek in five parts, and smaller ones | 1 or 2 pages, *Large networks in parts* | Network in parts |
| Object-oriented networks | 4 classes of the same Star Trek model | 1 page, *Large networks in parts* | Network in parts |
| Japanese for object-oriented networks | None: only words | None | — |
| PRM | Blood types, Lahore | 1 or 2 pages, *From tables of a database* | Relational model |
| PRM - RU | Data files of an experiment | 1 page, if its team finds a small one | Relational model |
| Noisy-MAX tables | Fever and two more | 1 page, *Start here* | Network |
| Noisy-MAX for MEBN | One small model | 1 page | MEBN model |
| MEDG | Many, some without a name | 2 pages: MSAW and one decision | MEBN model, decision |
| Subjective networks | `intruder.net` | 1 page | Network |
| Markov logic networks | None of its own | Try it with, or none | Calculating plug-in |
| Metaphor, Metaphor AFIN | None of their own | Try it with | Calculating plug-in |
| Most likely combination, Incremental junction tree | None of their own | Try it with | Calculating plug-in |
| Likelihood weighting, Logic sampling, Gibbs sampling | None of their own | Try it with | Calculating plug-in |
| Gibbs sampling for MEBN | None of its own | Try it with a MEBN model | Calculating plug-in |

Each team chooses the files and writes the pages. Files without a page stay in the folder and aren't listed, as with a list today.

## Keyboard and screen reader

- The search field has the focus when the window opens. ↓ goes to the list. In the list, ↑ and ↓ move and show the page, Enter
  opens the example. Tab goes on: *Open*, picture, arrows, dots, links, bottom row, *Close*.
- ← and → change the picture when the focus is on the picture, its arrows or its dots. The dots are one stop, not five.
- Esc closes the large picture first, then clears the search, then closes the window. The focus goes back to where it was.
- A screen reader reads: *Brown trout, does restoring a stream bring the trout back?, downloaded when you open it, 6 of 6 in
  Decisions.* On a new picture it reads *Picture 2 of 5* and the description.
- Text has at least 4.5:1 contrast, borders of controls, arrows and dots 3:1. Nothing is said by colour alone: ↓, the filled
  dot and the messages have a shape or a word.
- At 200% text the page is under the list, as in the narrow window. The window opens at 1140 × 740, or smaller on a small screen,
  and remembers its size.
- The window changes nothing in a model, so there is nothing to undo.

## Words

| English | Português |
|---|---|
| Examples… (menu) · Examples (window) | Exemplos… · Exemplos |
| Examples… · {0} to choose from, with pictures (card) | Exemplos… · {0} para escolher, com imagens |
| Search {0} examples · All kinds | Buscar em {0} exemplos · Todos os tipos |
| Start here · Decisions · Nodes that are numbers | Comece aqui · Decisões · Nós que são números |
| From research and practice · Large networks | Da pesquisa e da prática · Redes grandes |
| Many ships, rooms or patients · Large networks in parts | Muitas naves, salas ou pacientes · Redes grandes em partes |
| Data to learn from · From tables of a database · Ontologies | Dados para aprender · De tabelas de um banco de dados · Ontologias |
| Kind · Size · Shows · Facts · Made by · Licence · Comes with · Source | Tipo · Tamanho · Mostra · Fatos · Feito por · Licença · Vem com · Fonte |
| In UnBBayes: {0} · Later changes: {0} (after *Made by*) | No UnBBayes: {0} · Mudanças posteriores: {0} |
| {0} version added by {1} (after *Made by*, or in its place), such as *MEBN version added by* | Versão {0} acrescentada por {1} |
| Changed by us: {0} · The authors have not checked it. · Everything we changed | Alterado por nós: {0} · Os autores não conferiram. · Tudo o que alteramos |
| Installed with {0} · From the gallery · Needs the plug-in {0} | Instalado com {0} · Da galeria · Precisa do plug-in {0} |
| What it is about · Good to know: · Something to try | Do que trata · Bom saber: · Algo para experimentar |
| Is downloaded when you open it | É baixado quando você abre |
| Previous picture · Next picture · Picture {0} of {1} · Show it larger | Imagem anterior · Próxima imagem · Imagem {0} de {1} · Mostrar maior |
| Get all for work without internet… · Open from an address… | Baixar todos para usar sem internet… · Abrir de um endereço… |
| Downloading… {0} of {1} KB · Cancel · Try again | Baixando… {0} de {1} KB · Cancelar · Tentar de novo |
| This file has changed since UnBBayes checked it, so it was not opened. Your version of UnBBayes may be older than the file. | Este arquivo mudou desde que o UnBBayes o conferiu, por isso não foi aberto. Sua versão do UnBBayes pode ser mais antiga que o arquivo. |
| This example needs the internet. The ones without an arrow in the list work now. | Este exemplo precisa da internet. Os que não têm seta na lista funcionam agora. |
| The pictures need the internet. | As imagens precisam da internet. |
| Get the plug-in… · Opens the page of the plug-in. After it is installed, this example is in the list. | Obter o plug-in… · Abre a página do plug-in. Depois de instalado, este exemplo está na lista. |
| In plug-ins you don't have · Needs {0} · Get it… | Em plug-ins que você não tem · Precisa do {0} · Obter… |
| UnBBayes' own examples are missing · They belong in the folder *examples*, beside the program. Install UnBBayes again to get them back. · The examples in the list work. | Faltam os exemplos do próprio UnBBayes · Eles ficam na pasta *examples*, ao lado do programa. Instale o UnBBayes de novo para tê-los de volta. · Os exemplos da lista funcionam. |
| This example has no pictures or text yet. | Este exemplo ainda não tem imagens nem texto. |
| No example has “{0}” in its name, text or author. · Show all examples | Nenhum exemplo tem “{0}” no nome, no texto ou no autor. · Mostrar todos os exemplos |
| It calculates other models another way, and has no example of its own. Try it with one of these. | Ele calcula outros modelos de outra forma e não tem exemplo próprio. Experimente com um destes. |
| Try it with · To calculate it with {0} | Experimente com · Para calculá-lo com {0} |
| ‹ All examples · More about it (*New MTheory*) | ‹ Todos os exemplos · Mais sobre ele |
| Learn · Make a decision · A network with numbers · All tutorials | Aprender · Tome uma decisão · Uma rede com números · Todos os tutoriais |

The names of nodes and states stay as they are in the file, in both languages.

??? note "The other pictures in Portuguese"

    ![Prospecção de petróleo](../assets/design/examples/light-pt/03-oil.png#only-light)
    ![Prospecção de petróleo](../assets/design/examples/dark-pt/03-oil.png#only-dark)

    ![Temperatura de uma máquina](../assets/design/examples/light-pt/04-machine.png#only-light)
    ![Temperatura de uma máquina](../assets/design/examples/dark-pt/04-machine.png#only-dark)

    ![Star Trek, com a resposta 85,0%](../assets/design/examples/light-pt/05-trek.png#only-light)
    ![Star Trek, com a resposta 85,0%](../assets/design/examples/dark-pt/05-trek.png#only-dark)

    ![As cinco imagens do Star Trek](../assets/design/examples/light-pt/06-five.png#only-light)
    ![As cinco imagens do Star Trek](../assets/design/examples/dark-pt/06-five.png#only-dark)

    ![Uma imagem maior](../assets/design/examples/light-pt/07-big.png#only-light)
    ![Uma imagem maior](../assets/design/examples/dark-pt/07-big.png#only-dark)

    ![Truta-marrom](../assets/design/examples/light-pt/08-trout.png#only-light)
    ![Truta-marrom](../assets/design/examples/dark-pt/08-trout.png#only-dark)

    ![Uma nave em cinco partes](../assets/design/examples/light-pt/09-parts.png#only-light)
    ![Uma nave em cinco partes](../assets/design/examples/dark-pt/09-parts.png#only-dark)

    ![Veículos em uma ontologia](../assets/design/examples/light-pt/10-owl.png#only-light)
    ![Veículos em uma ontologia](../assets/design/examples/dark-pt/10-owl.png#only-dark)

    ![Pacientes da clínica torácica](../assets/design/examples/light-pt/11-data.png#only-light)
    ![Pacientes da clínica torácica](../assets/design/examples/dark-pt/11-data.png#only-dark)

    ![Tipos de sangue em uma família](../assets/design/examples/light-pt/12-prm.png#only-light)
    ![Tipos de sangue em uma família](../assets/design/examples/dark-pt/12-prm.png#only-dark)

    ![A lista para a amostragem de Gibbs](../assets/design/examples/light-pt/13-gibbs.png#only-light)
    ![A lista para a amostragem de Gibbs](../assets/design/examples/dark-pt/13-gibbs.png#only-dark)

    ![Uma busca por veículo](../assets/design/examples/light-pt/14-search.png#only-light)
    ![Uma busca por veículo](../assets/design/examples/dark-pt/14-search.png#only-dark)

    ![Quatro estados](../assets/design/examples/light-pt/15-states.png#only-light)
    ![Quatro estados](../assets/design/examples/dark-pt/15-states.png#only-dark)

    ![HEPAR II, ainda sem texto](../assets/design/examples/light-pt/16-plain.png#only-light)
    ![HEPAR II, ainda sem texto](../assets/design/examples/dark-pt/16-plain.png#only-dark)

    ![Nada encontrado, e a janela estreita](../assets/design/examples/light-pt/17-narrow.png#only-light)
    ![Nada encontrado, e a janela estreita](../assets/design/examples/dark-pt/17-narrow.png#only-dark)

    ![A página inicial mais tarde, com Nós que são números](../assets/design/examples/light-pt/18-numbers.png#only-light)
    ![A página inicial mais tarde, com Nós que são números](../assets/design/examples/dark-pt/18-numbers.png#only-dark)

    ![Fraude em licitações públicas](../assets/design/examples/light-pt/19-fraud.png#only-light)
    ![Fraude em licitações públicas](../assets/design/examples/dark-pt/19-fraud.png#only-dark)

    ![Fraude em licitações, uma ontologia](../assets/design/examples/light-pt/20-fraudowl.png#only-light)
    ![Fraude em licitações, uma ontologia](../assets/design/examples/dark-pt/20-fraudowl.png#only-dark)

    ![Faltam os exemplos do próprio UnBBayes](../assets/design/examples/light-pt/21-none.png#only-light)
    ![Faltam os exemplos do próprio UnBBayes](../assets/design/examples/dark-pt/21-none.png#only-dark)

## Key decisions

- **D1. One window for all examples.** A person looks for a model, not for where it is kept. ↓ says the one difference that matters.
- **D2. The page is beside the list,** not in its place as in the plug-in manager. Here people compare many short pages. There they read one long one.
- **D3. Groups by what a person wants.** The kind of model stays as a filter for those who know it.
- **D4. Every *Something to try* says what comes out.** So a person knows that they did it right, and a test can check it.
- **D5. Real pictures, made by UnBBayes.** The small drawing in the list has no names or arrowheads, so it is never shown large.
- **D6. The pictures don't move by themselves.** People read at their own speed, and movement disturbs many.
- **D7. No name without evidence.** A missing *Made by* can be added. A wrong one hurts somebody.
- **D8. Examples of missing plug-ins only show in a search.** Otherwise a new user meets many that can't be opened.
- **D9. A row on the Start page needs three examples.** So the first version has no group *Nodes that are numbers*, and Machine temperature stands in *Start here*.
- **D10. The list format grows, and stays one format.** Plug-ins don't have to change on the same day.
- **D11. 16 models of the gallery come with UnBBayes.** Most examples then work without internet, and the download grows by 0.1 MB, without their pictures.

| Option | For | Against |
|---|---|---|
| **One window, list and page** | One place, and a person sees the model before opening it | More to build |
| Two windows, each with a page | Smaller change | The same question twice, and the same page built twice |
| Only longer lines in the list | Cheapest | No pictures, nothing to try, and a list of 44 gets hard to scan |
| Pages on the website only | No size in the download | Not without internet, and away from *Open* |

## Risks and open questions

- **Risk: the download grows.** By about 8 MB for UnBBayes and 8 MB for MEBN, nearly all of it pictures. The limit of 100 KB for a picture is checked in each build.
- **Risk: pages for 27 plug-ins take long.** An example without a page still opens, so each team can come later.
- **Risk: an answer changes with a new version.** The test fails, and the page is corrected with the change that caused it.
- **Question 1, for Rommel: do the 16 models of the BNMA repository come with UnBBayes (D11)?** We recommend yes.
- **Question 2, for Rommel or the Chief of Staff: does the email of bnlearn's author cover installed copies?** Until then the five
  stay downloads.

## Plan

Each row is one issue. Rows 1 to 6 make the first version, for Core 5.0.0 if they are ready. By the
[Uber TL's ruling](https://github.com/UnBBayes/unbbayes/issues/5137#issuecomment-8267178518) they hold nothing: if this is the last thing left, 5.0.0
goes out with today's two windows.

| Row | Builds | Done when |
|---|---|---|
| 1 | **The list's format, alone** (`gate:tl`): the new fields, their limits, and the rule that a list stays inside its folder | An old list and a new one are read by both the old and the new reader. Tests try paths that leave the folder, in every field with a file |
| 2 | One list from UnBBayes, plug-ins and gallery. The window with list, search, filter, head and facts. *Open example…* and *Open from gallery…* become *Examples…* | Every example that opens today opens from the new window. The gallery's checks, *Get all* and *Open from an address* work as before. The guide is changed in both languages |
| 3 | The picture part: arrows, dots, larger view, keyboard | It works with the keyboard and a screen reader alone, in light and dark. #4062 can use it |
| 4 | Texts and pictures for UnBBayes' 11, with the script and the tests | Every number is calculated again in the build |
| 5 | The same for MEBN's 7, with the five pictures, and *More about it* in *New MTheory* | Star Trek answers 85.0% and 59.5% as the page says |
| 6 | The Start page with groups, and Machine temperature with its curves (part 1 of #5134) | Measured: the window opens as fast as before |
| 7 | *Fraud in public procurement* for MEBN | It opens with its facts and the offered question, without the warning, and answers 83.0% and 45.5% |
| 8 | The gallery's 16 come with UnBBayes, after Rommel's yes | The test on the finished ZIP and desktop app finds each notice. They open without internet |
| 9 | Iris flowers and When to leave (part 3 of #5134) | They survive *Save*, and their answers agree with values worked out another way |
| 10 | Pages for the gallery's 25 | The same tests, on the files with the known SHA-256 |
| 11 | One issue for each plug-in team, from the table above. The pages of PR-OWL 2 and PR-OWL 2 RL come first | Its row of the table is true |
