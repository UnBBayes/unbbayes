# The gallery and its models: the screens

**Status:** In review — **Issues:** [#1339](https://github.com/UnBBayes/unbbayes/issues/1339) (this design), [#1492](https://github.com/UnBBayes/unbbayes/issues/1492) (the base-rate example), [#1303](https://github.com/UnBBayes/unbbayes/issues/1303) (classroom trial) — **Release:** Web 1.3.0 — **Updated:** 2026-12-24 — **Owner:** Org · Product designer

**Context.** A teacher who wants a class to start from the same Bayesian network has to send a file today, or share one network that everybody
then changes. The web version has examples on its start page, but no address for them, and nothing that says where a model comes from.

**Goal.** A teacher sends one link. Everybody sees the same model with the same evidence, and one click gives each person a copy of
their own. Nobody's work changes the model or anybody else's copy.

**In short**

- **A gallery model has a page of its own,** `/g/asia@1`. It is the editor, for looking only. Version 1 never changes.
- **Opening a link never makes a copy.** *Open a copy* does, in one click.
- **Whoever has a copy is offered that copy first.** On a computer that others may use, nothing is assumed: both choices weigh the same.
- **About this model** says who made it, its licence and how to cite it. It stays with every copy.
- **The Gallery tab** of the start page shows ten models, and an example still opens in one click.

The behaviour on the server was decided and approved in [version 2 of the design on #1339](https://github.com/UnBBayes/unbbayes/issues/1339#issuecomment-8037103220), with the points of its
three reviews. This page decides what people see. If the two differ about behaviour, that design wins and this page is corrected.
Sign-in, guests and *My networks* are in [Web sign-in screens](web-sign-in-ux.md).

## The words we use

| Word | Meaning |
|---|---|
| Model | A network in the gallery. Nobody can change it. A new version gets a new number |
| Copy | An ordinary network, made from one version of a model. It belongs to a guest or to an account. A copy of somebody's shared copy isn't meant here (section 5) |
| Untouched copy | A copy that nobody has changed, shared or deleted. A new name or evidence counts as a change |
| Changed copy | Any other copy |
| Starting evidence | The observations that are part of a model, such as *Test = positive* |

**"Your copy"** is always the *changed* copy that was edited last. Only if there is none is it the untouched one. If the changed copy is of an older version, both are offered (section 2). So an
untouched copy never hides somebody's work.

## 1. The page of a model

![The page of the model Asia for a guest: the network with its beliefs, one strip with Open a copy, and About this model at the right](../assets/design/web-gallery/light/01-model.png#only-light)
![The page of the model Asia for a guest: the network with its beliefs, one strip with Open a copy, and About this model at the right](../assets/design/web-gallery/dark/01-model.png#only-dark)

It is the editor that people already know, in the form for someone who may only look (*View only*, [§8 of the sign-in screens](web-sign-in-ux.md)). What is different:

- **Top bar:** the model's name as plain text, the chip `View only`, and `About`, which opens and closes the panel at the right. `Copy link…` stands where `Share` is in a network.
- **One strip under the top bar** says what you can do here and has the button for the copy (section 2). It has no ✕, because it is the way to a copy.
- **What can't be used here is visible but off,** and says why when you point at it or reach it with the keyboard: *You can look at this model, not change it. To try evidence, open a copy.*
- **Status line:** `Gallery model, version 1` in place of `Connected`. The page doesn't keep a connection open.
- **The first view shows the whole model,** with a margin, also on a phone and with 76 nodes. This needs [#3638](https://github.com/UnBBayes/unbbayes/issues/3638).

**What works without a copy:**

- search, zoom, *Beliefs* and *Compact*, tables, descriptions and the details of a node;
- the *Evidence* and *Nodes* panels with their filter, order and folders, and the probability of the evidence;
- export, print, and *Save evidence* if the model has starting evidence;
- copying selected nodes with ⌘C, to paste them into a network of one's own, as in any network that one may only look at;
- `New network`, `Open a file…` and *From the gallery or a URL…* in `File`.

The beliefs include the starting evidence. A model with decisions also shows its expected utilities.

**What doesn't, yet:** your own evidence and the analyses ([#3607](https://github.com/UnBBayes/unbbayes/issues/3607)). This is the one difference from a shared network that you may only look at, where the analyses work. Until then, *Show the analysis panel* is off, with the same reason.

### A click on a state

![A note beside the node that was clicked: you can look at this model, not change it; with Open a copy](../assets/design/web-gallery/light/05-state.png#only-light)
![A note beside the node that was clicked: you can look at this model, not change it; with Open a copy](../assets/design/web-gallery/dark/05-state.png#only-dark)

The first thing most people try is a click on a state. A note beside the node says why nothing happened and has the same button as the strip. It closes with
Esc, with a click elsewhere, or when the network is moved. It doesn't enter the evidence in the new copy.

### About this model

| Row | Example |
|---|---|
| Version | 1, published 11 January 2027 |
| Model by | S. L. Lauritzen and D. J. Spiegelhalter (1988) |
| Source | A link to where our file comes from |
| Licence | UnBBayes's own file, LGPL |
| Changes | How our file differs from the original. Only for ALARM and Win95pts, with the text that the catalogue has |
| Starting evidence | *None*, or *Test = positive* |
| Citation | The full reference, with `Copy the citation`. Only if there is one |

- **Open at first** if the window is at least 1100 px wide; closed in a narrower one. If someone closes it, it stays closed until the page is loaded again.
- **A selected node takes its place** with its table and description, as in the editor. `About` brings it back.
- **On a phone** it is a full sheet.
- **It never shows** who published the model, who has a copy, or how many.

## 2. The strip: which copy, and which button

![The eight strips: guest without a copy, with a changed or untouched copy, model too large; signed in with a changed, untouched or older copy; newer version](../assets/design/web-gallery/light/09-strips.png#only-light)
![The eight strips: guest without a copy, with a changed or untouched copy, model too large; signed in with a changed, untouched or older copy; newer version](../assets/design/web-gallery/dark/09-strips.png#only-dark)

| Who | Main button | Second button |
|---|---|---|
| No copy of this version | `Open a copy` | |
| Signed in, with a changed copy | `Open your copy` | `Make another copy` |
| Signed in, with an untouched copy | `Open your copy` | |
| Guest, and this browser has a changed copy | Neither: `Open that copy` and `Make a new copy` weigh the same. On a school computer it can be another student's | |
| Guest, and this browser has an untouched copy | `Open that copy`, not as the main one | |
| A copy of an older version only | `Open a copy` | `Open your copy of version 1`, or `Open that copy` for a guest |
| An untouched copy of this version, and a changed one of an older version | As in the rows for an untouched copy | `Open your copy of version 1`, or `Open the copy of version 1` for a guest |
| Guest, and the model has more nodes than a guest's network may have | `Sign in` | |
| Sign-in is off on this server | `Open a copy`. If this browser made a copy of this same version that is still untouched, it opens that one | |

- **The buttons of the strip act at once,** also `Make another copy` and `Make a new copy`: the sentence beside them says which copy there is.
- **Two other buttons have no such sentence:** `Open a copy` on a card and in the note beside a state. They act at once too, unless the person has a changed copy of this version. Then they read `Open a copy…` and ask first (section 3).
- **A newer version is out:** the strip adds *Version 2 is out; this link stays on version 1.* and a link to it. The model on the page doesn't change.
- **Without sign-in on the server,** the sentence about guests isn't there.
- **Until the page knows whether there is a copy,** the model is shown and the button waits. If that question fails, the page offers `Open a copy`: the server hands back an untouched copy instead of making a second one.
- **One request at a time.** After a click the button is busy and says `Opening…`; a second click does nothing. This also holds for a new visitor's first two clicks.
- **`Open that copy` and `Open your copy` on an untouched copy** ask the server for a copy, like `Open a copy`. So a guest's 7 days start again.

**When it can't make the copy**

| Reason | What people see |
|---|---|
| A guest already has 3 networks | The sign-in dialog of [§4](web-sign-in-ux.md), with *If they aren't yours, sign in instead.* |
| No room on the server, or too many requests | The words of [§4](web-sign-in-ux.md), in the strip. The button works again |
| The server can't be reached | *We couldn't reach the server. Check your connection and try again.* The model stays on the page |
| The model was taken out of the gallery meanwhile | The page of section 7 |

## 3. The question "Open a copy?"

![The question on the page of the base-rate example, which starts with a positive test](../assets/design/web-gallery/light/02-question.png#only-light)
![The question on the page of the base-rate example, which starts with a positive test](../assets/design/web-gallery/dark/02-question.png#only-dark)

A link that ends in `?copy=1` opens the same page with this question. It is for a class. It also comes when someone with a changed copy clicks `Open a copy…`.

- **Its buttons are those of the strip,** with `Only look` before them.
- **It names the starting evidence** if there is any. The base-rate example starts with a positive test, so the class sees at once that the disease has only 7.8%.
- **`Only look`, ✕ and Esc** close the question and make nothing. The address loses `?copy=1`, so loading the page again doesn't ask again.
- **Going to the sign-in and coming back** ends on this question. If *Keep the networks you made here?* comes first, the question follows after its answer ([#3375](https://github.com/UnBBayes/unbbayes/issues/3375)).

![The question in a browser that already has a copy: Only look, Open that copy and Make a new copy weigh the same](../assets/design/web-gallery/light/03-shared-computer.png#only-light)
![The question in a browser that already has a copy: Only look, Open that copy and Make a new copy weigh the same](../assets/design/web-gallery/dark/03-shared-computer.png#only-dark)

If this browser already has a copy, the question says when it was last changed, so a student can tell whether it is theirs.

## 4. Copy a link

![Copy link: one address to look at the model, one that asks everybody to open their own copy](../assets/design/web-gallery/light/04-copy-link.png#only-light)
![Copy link: one address to look at the model, one that asks everybody to open their own copy](../assets/design/web-gallery/dark/04-copy-link.png#only-dark)

- **Two links, each with its purpose.** Both contain the version, so a course that began in March still has the same model in June.
- **`Copy`** answers with the message *Link copied.* If the browser doesn't allow it, the link is selected, with the words of [§8](web-sign-in-ux.md).
- **The last sentence** is the one a teacher needs before the course, not after: without an account a copy lasts 7 days after its last edit.
- `/g/asia`, without a version, leads to the newest one. The page always shows and copies the address with the version.

## 5. The copy

![A new copy: an ordinary network with the starting evidence, a message, and About this model](../assets/design/web-gallery/light/07-copy.png#only-light)
![A new copy: an ordinary network with the starting evidence, a message, and About this model](../assets/design/web-gallery/dark/07-copy.png#only-dark)

The copy is an ordinary network: everything works, `Share` is back, and a guest sees the guest strip.

- **The message after copying:** *This is your copy, with the model's starting evidence. The model hasn't changed.* Without starting evidence: *This is your copy. The model hasn't changed.*
  It doesn't come when an existing copy is opened.
- **`About` stays in the top bar,** and the panel is closed at first. The picture shows it open. It begins with *This network is a copy of Medical test (base rate), version 1. It may have been changed since.* and a link to
  the model. If the model is no longer in the gallery, the sentence stays and the link goes.
- **Whoever can open the copy sees the same credit,** also when it is shared.
- **A copy of somebody's shared copy** (`Open a copy` in a shared network) has the credit too, but it is never *your copy* of the model: it has somebody else's changes. So the model's page and the cards don't mention it, and `Open a copy` there never opens it.
  The evidence is left out, with today's message: *This is your copy, without the evidence. The original hasn't changed.* This needs a call on the server, [#3644](https://github.com/UnBBayes/unbbayes/issues/3644). Until it is built, such a copy has no credit.
- **In *My networks*** its row says `from the gallery, version 1 · edited 2 h ago`.
- **It starts with the model's name in the person's language.** They can rename it.

**Later:** *Back to the starting evidence* ([#3608](https://github.com/UnBBayes/unbbayes/issues/3608)) goes in a menu beside `Clear evidence`, in the *Evidence* panel and in the search with ⌘K, and only in copies of a model that has starting evidence. It changes the evidence and
nothing else.

## 6. The Gallery tab of the start page

![The Gallery tab: ten models as cards, each with a drawing, its size, topic, licence and Open a copy](../assets/design/web-gallery/light/06-gallery.png#only-light)
![The Gallery tab: ten models as cards, each with a drawing, its size, topic, licence and Open a copy](../assets/design/web-gallery/dark/06-gallery.png#only-dark)

- **Ten models, the smallest first.** Each card has a drawing of the model's own layout, its size, its topic, its licence and `Open a copy`.
- **`Open a copy` is one click,** as for today's examples. With a changed copy it reads `Open a copy…` and goes to the model's page with the question.
- **The name opens the model's page.** So does a click on the drawing.
- **A copy you have** is mentioned on the card: `You have a copy`, or `This browser has a copy`.
- **Too large for a guest:** `Sign in to copy`. The name still opens the page, where everybody can look.
- **Search** looks at name, author, topic and the id in the address, and ignores accents and capitals. The number of models found is read out by a screen reader.
- **Four more models** (Water, Mildew, ANDES, HEPAR II) have no licence that lets us copy them, so they open from their source. The line under the cards opens them, and any other address, with *From the gallery or a URL…*. It also stays when a search finds nothing.
- ***From the gallery or a URL…*,** on the start page and in the editor's `File` menu, lists all fourteen models, so its search finds each of them. One of our ten opens its page, where the credit and the copy are. One of the four goes on as today: licence, download, check.
  So there is one way to a copy of our models, and none without a credit.
- **Without sign-in on the server** the same cards stand under the heading *Gallery*, in place of *Examples*.

| State | What people see |
|---|---|
| Loading | Grey cards |
| It failed | *We couldn't load the gallery.* `Try again`. The rest of the start page works |
| Nothing found | *No model found for "text".* The line *Four more models…* stays below it, because the search might be for one of them |
| This server doesn't list its models | *This server doesn't list its models. A link to one still opens it.* |

**An old link** of the form `/open?gallery=<id>` keeps working:

| The id | Where it leads |
|---|---|
| One of our ten | The model's page |
| `water`, `mildew`, `andes`, `hepar2` | The dialog *From the gallery or a URL…*, at this model, as today |
| Any other | The dialog, with *That link names a model that isn't in this gallery. Choose one here.*, as today |

## 7. When a link doesn't lead to a model

![A model that is no longer in the gallery, for someone who has a copy](../assets/design/web-gallery/light/08-gone.png#only-light)
![A model that is no longer in the gallery, for someone who has a copy](../assets/design/web-gallery/dark/08-gone.png#only-dark)

| What happened | Title | Text | Buttons |
|---|---|---|---|
| Taken out of the gallery | *"Asia (chest clinic)" is no longer in the gallery* | *Its link doesn't open it any more. Copies that people made still work.* With a copy, also which one it is and when it was last changed | `Open your copy` (guest: `Open that copy`), `Browse the gallery` |
| Taken out, and later published again as a new version | *This version of "Asia (chest clinic)" is no longer in the gallery* | The same | `See version 3`, then the copy |
| No such version | *"Asia (chest clinic)" has no version 7* | | `See version 2`, `Browse the gallery` |
| No such model | *This model isn't in the gallery* | *The link may be incomplete. Ask the person who sent it, or look in the gallery.* | `Browse the gallery` |
| The model can't be loaded | *We couldn't load this model.* | *Check your connection and try again.* | `Try again` |

If only the beliefs can't be loaded, the network is shown without them and the strip says *We couldn't load the beliefs.* with `Try again`, before the button for the copy.

## 8. On a phone

![The page of Asia on a phone, in Portuguese](../assets/design/web-gallery/light/10-phone.png#only-light)
![The page of Asia on a phone, in Portuguese](../assets/design/web-gallery/dark/10-phone.png#only-dark)

- **The model's name is the first line of the strip,** because the top bar has no room for it. The strip grows with its text, and its buttons stand below.
- **The *Evidence* panel starts closed,** so the network is what people see first.
- **The top bar** has the program's mark, `View only`, `About` as an icon, the search, `Copy link…` as an icon, and `⋯`. That menu has everything else, with words: `File`, `Export`, the theme, Help and `Sign in`, or the account. The commands that are off here aren't in it.
  Today the bar is twice as wide as a phone, and the page scrolls sideways ([#3645](https://github.com/UnBBayes/unbbayes/issues/3645)).
- **Icons without a word** have it as their name for a screen reader.

![The question on a phone, a full sheet, in Portuguese](../assets/design/web-gallery/light/11-phone-question.png#only-light)
![The question on a phone, a full sheet, in Portuguese](../assets/design/web-gallery/dark/11-phone-question.png#only-dark)

![The gallery on a phone: one card below the other, in Portuguese](../assets/design/web-gallery/light/12-phone-gallery.png#only-light)
![The gallery on a phone: one card below the other, in Portuguese](../assets/design/web-gallery/dark/12-phone-gallery.png#only-dark)

## 9. The words

| English | Português |
|---|---|
| **Page of a model** | |
| View only · About · Copy link… | Só leitura · Sobre · Copiar link… |
| Gallery model, version {n} | Modelo da galeria, versão {n} |
| You can look at this model, not change it. To try evidence, open a copy. | Você pode ver este modelo, mas não mudá-lo. Para testar evidências, abra uma cópia. |
| As a guest, you keep it for 7 days after your last edit, in this browser only. | Como visitante, você fica com ela por 7 dias depois da sua última edição, só neste navegador. |
| We couldn't load the beliefs. · Try again | Não foi possível carregar as crenças. · Tentar de novo |
| **Copies** | |
| Open a copy · Opening… | Abrir uma cópia · Abrindo… |
| You have a copy of this model, last changed {date}, {time}. | Você tem uma cópia deste modelo, alterada pela última vez em {data}, {hora}. |
| You have a copy of this model, with no changes yet. | Você tem uma cópia deste modelo, ainda sem alterações. |
| Open your copy · Make another copy | Abrir sua cópia · Criar outra cópia |
| This browser has a copy, last changed {date}, {time}. If it isn't yours, make a new one. | Este navegador tem uma cópia, alterada pela última vez em {data}, {hora}. Se ela não é sua, crie uma nova. |
| This browser has a copy that nobody has changed yet. | Este navegador tem uma cópia que ninguém alterou ainda. |
| Open that copy · Make a new copy | Abrir essa cópia · Criar uma cópia nova |
| You have a copy of version 1. This is version 2. · Open your copy of version 1 | Você tem uma cópia da versão 1. Esta é a versão 2. · Abrir sua cópia da versão 1 |
| This browser has a copy of version 1, last changed {date}, {time}. This is version 2. | Este navegador tem uma cópia da versão 1, alterada pela última vez em {data}, {hora}. Esta é a versão 2. |
| You also have a changed copy of version 1. (after *You have a copy of this model, with no changes yet.*) | Você também tem uma cópia alterada da versão 1. |
| It also has a changed copy of version 1. · Open the copy of version 1 (after *This browser has a copy that nobody has changed yet.*) | Ele também tem uma cópia alterada da versão 1. · Abrir a cópia da versão 1 |
| This model has {n} nodes, and a guest's network can have up to {max}. To open a copy, sign in. | Este modelo tem {n} nós, e a rede de um visitante pode ter até {max}. Para abrir uma cópia, entre na sua conta. |
| Version 2 is out; this link stays on version 1. · See version 2 | A versão 2 já saiu; este link continua na versão 1. · Ver a versão 2 |
| **The question** | |
| Open a copy of "{name}"? | Abrir uma cópia de "{nome}"? |
| Everybody works in their own copy. The model stays as it is. | Cada pessoa trabalha na própria cópia. O modelo continua como está. |
| It starts with this evidence: {evidence}. | Ela começa com esta evidência: {evidência}. |
| As a guest, you keep a copy for 7 days after your last edit, in this browser only. To keep it longer, sign in. | Como visitante, você fica com uma cópia por 7 dias depois da sua última edição, só neste navegador. Para ficar com ela por mais tempo, entre na sua conta. |
| Only look | Só ver |
| If they aren't yours, sign in instead. (at the limit of 3 networks) | Se elas não são suas, prefira entrar na sua conta. |
| **Copy link** | |
| Copy a link to this model · To look at it | Copiar um link para este modelo · Para ver o modelo |
| For a class: it asks everybody to open their own copy | Para uma turma: pede que cada pessoa abra a própria cópia |
| Both links stay on version 1, even when a newer version is out. | Os dois links continuam na versão 1, mesmo quando sair uma versão mais nova. |
| Without an account, a copy is kept for 7 days after its last edit. For a longer course, ask people to sign in first. | Sem conta, uma cópia é mantida por 7 dias depois da última edição. Em um curso mais longo, peça que as pessoas entrem na conta antes. |
| Copy · Link copied. | Copiar · Link copiado. |
| **In the copy** | |
| This is your copy, with the model's starting evidence. The model hasn't changed. | Esta é a sua cópia, com as evidências iniciais do modelo. O modelo não mudou. |
| This is your copy. The model hasn't changed. | Esta é a sua cópia. O modelo não mudou. |
| This network is a copy of {name}, version {n}. It may have been changed since. · See the model | Esta rede é uma cópia de {nome}, versão {n}. Ela pode ter sido alterada desde então. · Ver o modelo |
| from the gallery, version {n} | da galeria, versão {n} |
| Back to the starting evidence (later, #3608) | Voltar às evidências iniciais |
| **About this model** | |
| About this model · Version · {n}, published {date} | Sobre este modelo · Versão · {n}, publicada em {data} |
| Model by · Source · Licence · Changes | Modelo de · Fonte · Licença · Alterações |
| Starting evidence · None · Citation · Copy the citation | Evidências iniciais · Nenhuma · Citação · Copiar a citação |
| Cite the model if you use it in your work. | Cite o modelo se usá-lo no seu trabalho. |
| **Gallery tab** | |
| Gallery · Search models… | Galeria · Buscar modelos… |
| {n} nodes · LGPL licence · redistribution permitted | {n} nós · licença LGPL · redistribuição permitida |
| You have a copy · This browser has a copy · Sign in to copy | Você tem uma cópia · Este navegador tem uma cópia · Entrar para copiar |
| Four more models open from their source, and you can open a file from any address. | Outros quatro modelos abrem direto da fonte, e você pode abrir um arquivo de qualquer endereço. |
| {n} models found · No model found for "{text}". | {n} modelos encontrados · Nenhum modelo encontrado para "{texto}". |
| We couldn't load the gallery. | Não foi possível carregar a galeria. |
| This server doesn't list its models. A link to one still opens it. | Este servidor não lista seus modelos. O link de um modelo continua funcionando. |
| **When a link doesn't lead to a model** | |
| "{name}" is no longer in the gallery · This version of "{name}" is no longer in the gallery | "{nome}" não está mais na galeria · Esta versão de "{nome}" não está mais na galeria |
| Its link doesn't open it any more. Copies that people made still work. | O link não abre mais o modelo. As cópias que as pessoas fizeram continuam funcionando. |
| You have a copy of version {n}, last changed {date}, {time}. | Você tem uma cópia da versão {n}, alterada pela última vez em {data}, {hora}. |
| "{name}" has no version {n} · See version {n} | "{nome}" não tem a versão {n} · Ver a versão {n} |
| This model isn't in the gallery | Este modelo não está na galeria |
| The link may be incomplete. Ask the person who sent it, or look in the gallery. · Browse the gallery | O link pode estar incompleto. Fale com quem o enviou ou procure na galeria. · Ver a galeria |
| We couldn't load this model. · Check your connection and try again. | Não foi possível carregar este modelo. · Verifique sua conexão e tente de novo. |

**The models' names and topics** are in both languages too. They are kept with the model, not in the page's words.

| Model | Nodes | English | Português |
|---|---|---|---|
| test | 2 | Medical test (base rate) · base rates | Teste médico (taxa de base) · taxas de base |
| sprinkler | 4 | Sprinkler · first steps | Irrigador · primeiros passos |
| oil | 6 | Oil wildcatter · influence diagram | Prospecção de petróleo · diagrama de influência |
| asia | 8 | Asia (chest clinic) · diagnosis | Asia (clínica de tórax) · diagnóstico |
| sachs | 11 | Sachs protein signalling · biology | Sachs, sinalização de proteínas · biologia |
| child | 20 | CHILD · diagnosis in newborns | CHILD · diagnóstico em recém-nascidos |
| insurance | 27 | Insurance · car insurance risk | Insurance · risco no seguro de carros |
| alarm | 37 | ALARM · patient monitoring | ALARM · monitoramento de pacientes |
| hailfinder | 56 | Hailfinder · severe weather | Hailfinder · tempo severo |
| win95pts | 76 | Win95pts · printer troubleshooting | Win95pts · problemas de impressora |

Nine of the ids are those that links and the start page use today, and they stay. `test` is only an example: the server's pull request decides the id of the base-rate model, and then it never changes. Names of nodes and states stay as they are in the file.

## 10. Where every function goes

| Function | Today | Here |
|---|---|---|
| Open an example with one click | Start page | The card's `Open a copy` (section 6) |
| Open one's own untouched copy again instead of a new one | In the browser | Sections 2 and 6, by model and version |
| *From the gallery or a URL…*, with the 4 models we only link to, any address, or a download | Start page, and `File` in the editor | Stays in both; our ten models open their page (section 6) |
| Search the models | In that dialog | Section 6 |
| `/open?gallery=<id>`, and the links on the examples page ([#3351](https://github.com/UnBBayes/unbbayes/issues/3351)) | An address | Our ten lead to the model's page, the four to the dialog (section 6) |
| `New network` and `Open a file…` | `File` in the editor | Stay there, also on a model's page (section 1) |
| Source, licence, citation, and how our file differs | In that dialog, before opening | *About this model*, before and after (sections 1 and 5) |
| Look without changing: *View only* | A shared network | The same form, but without the analyses until [#3607](https://github.com/UnBBayes/unbbayes/issues/3607) (section 1) |
| Analyses while looking | A shared network | In a copy. On the model's page later, [#3607](https://github.com/UnBBayes/unbbayes/issues/3607) |
| Search, zoom, *Beliefs*, *Compact*, tables, descriptions, node details, export, print | The editor | Work without a copy (section 1) |
| *Evidence* and *Nodes* panels: filter, order, folders, probability of the evidence, *Save evidence* | The editor | Work without a copy (section 1) |
| Copy selected nodes and paste them into another network | The editor | Copying works on the model's page, pasting in a network of one's own |
| Copy a shared network | [Sign-in screens](web-sign-in-ux.md), §8 | Keeps the credit once [#3644](https://github.com/UnBBayes/unbbayes/issues/3644) is built (section 5) |
| The commands of the top bar on a phone | The page scrolls sideways | `⋯` (section 8, [#3645](https://github.com/UnBBayes/unbbayes/issues/3645)) |
| Expected utilities | The editor | Shown with the starting evidence (section 1) |
| Undo, arrange, add nodes, clear evidence, load evidence | The editor | In a copy. On the model's page they are off, with the reason |
| Limits and dates of a guest's networks | [Sign-in screens](web-sign-in-ux.md) | Count for copies too (sections 2 and 5) |
| A server without sign-in, or one that doesn't list its networks | Settings of the server | Sections 2 and 6 |
| Base-rate example with a fixed link ([#1492](https://github.com/UnBBayes/unbbayes/issues/1492)) | Planned | The first card (section 6) |
| Two links for a class; exercises ([#1324](https://github.com/UnBBayes/unbbayes/issues/1324)) | Planned | Section 4 |
| Classroom trial, and copy links for a teacher's own network ([#1303](https://github.com/UnBBayes/unbbayes/issues/1303)) | Planned | The trial uses these screens and decides about the second |
| Publish to the gallery ([#1363](https://github.com/UnBBayes/unbbayes/issues/1363)) | Planned | `File › Publish to the gallery…`, for maintainers. Its form gets its own design |
| Take a model out ([#1364](https://github.com/UnBBayes/unbbayes/issues/1364)) | Planned | `File` on the model's page, for maintainers. What everybody else sees is in section 7 |
| Coming back to the model after signing in ([#3375](https://github.com/UnBBayes/unbbayes/issues/3375)) | Planned | Section 3 |
| Own evidence and analyses without a copy ([#3607](https://github.com/UnBBayes/unbbayes/issues/3607)) | Planned | Later, on the model's page. The strip then says so |
| Back to the starting evidence ([#3608](https://github.com/UnBBayes/unbbayes/issues/3608)) | Planned | Later, in the copy (section 5) |
| Speed with many readers ([#1340](https://github.com/UnBBayes/unbbayes/issues/1340)), log and roles ([#1361](https://github.com/UnBBayes/unbbayes/issues/1361), [#1362](https://github.com/UnBBayes/unbbayes/issues/1362)) | Planned | No change to these screens |
| Counting visits ([#1398](https://github.com/UnBBayes/unbbayes/issues/1398)) | Planned | One name for all models, `gallery`. Never the model or a network |
| Choosing the language ([#2056](https://github.com/UnBBayes/unbbayes/issues/2056)) | Planned | The names above follow it |

**Needs work in the editor too:** *Fit the network on screen* counts the belief cards smaller than they are, so the outer nodes touch the edge of the canvas, and on a phone they are cut off. The first view of section 1 depends on it, and it is worth
fixing for every network: [#3638](https://github.com/UnBBayes/unbbayes/issues/3638).

## 11. Light and dark, and accessibility

- **Colours** are the editor's. The most likely state has the accent colour, the others a neutral one, and green is only for what was observed ([#3034](https://github.com/UnBBayes/unbbayes/issues/3034)).
- **The strip** is there from the start, so it is a labelled region. When its offer changes, the new sentence is announced once.
- **The question** is a real dialog: focus goes to the main button, or to the dialog itself if no button is the main one. Esc closes it, and focus goes back to the button that opened it.
- **Controls that are off** can be reached with the keyboard and say why (`aria-disabled` with a description).
- **A card** has two separate targets, the name and the button. The button's full name is *Open a copy of Asia (chest clinic)*. The drawing is hidden from screen readers.
- **Order with the keyboard:** top bar, strip, tools, *Evidence*, network, *About this model*.
- **Never colour alone:** *View only*, the licence and *This browser has a copy* are words.
- **Contrast** is at least 4.5:1 for text and 3:1 for controls, in both themes.

## 12. Done when

- **Two browsers** open `/g/<id>@1?copy=1` of the base-rate example. Both start with *Test = positive* and 7.8%. They change different things, and the model and the other copy stay as they were.
- **Opening a link twice** makes no copy. A new visitor who clicks `Open a copy` twice gets one.
- **Every row** of the table in section 2, and every state of sections 6 and 7, has a test in a real browser, for a guest, signed in, and with sign-in off.
- **A changed copy is never hidden** by a newer untouched one. This holds across versions too. With sign-in off, the page of `asia@2` never opens a copy of version 1.
- **A card with a changed copy** goes to the question and makes nothing before the answer.
- **The credit** is there in a copy and in a shared copy; with [#3644](https://github.com/UnBBayes/unbbayes/issues/3644) also in a copy of a shared copy. `Open a copy` on the model's page never opens such a copy.
- **An old link** and the dialog lead to the model's page for each of our models, and to the download for each of the other four.
- **No page or answer** shows a publisher, a copy's owner, the number of copies or a network's id to somebody else.
- **At 375 px** nothing is covered or cut off, in English and Portuguese, and the whole model is in view.
- **Pictures** of each screen in light and dark, English and Portuguese, match these, and the design review says ok.

## About the pictures

They are mockups, not the finished program: the web editor of today with the new parts added. UnBBayes calculated all probabilities. Illustrative: the person, the
versions and all dates. The base-rate example has the numbers of [#1492](https://github.com/UnBBayes/unbbayes/issues/1492): 1% have the disease, the test finds 80% of them, and it is also positive for 9.6% of the others.
Source: `tools/design-mockups/web-gallery/`.
