# Homework: a copy for each student, and one list for the teacher

**Status:** In review — **Issue:** [#3892](https://github.com/UnBBayes/unbbayes/issues/3892) — **After:** [#3888](https://github.com/UnBBayes/unbbayes/issues/3888) (class mode) and
[#1339](https://github.com/UnBBayes/unbbayes/issues/1339) (the gallery) — **Updated:** 2026-12-29 — **Owner:** Org · Product designer

**Context.** A teacher can share one network with a class, and with class mode only the teacher changes it. A copy link gives each student a network of their own, but the teacher never sees it again.
To see the work, the teacher needs a file or a link from every student.

**Goal.** One link gives a network as homework. Each student works in a copy of their own, the teacher sees all copies in one list, and can show one of them to the class.

**In short**

- **The teacher needs an account, the students don't.** A student types a first name or a nickname.
- **Homework is for people of 17 and older,** like accounts. The teacher reads it before giving, and the student before starting.
- **Before starting, the student reads what the teacher will see.** A chip beside the name of the network says it all the time.
- **The teacher looks, and never changes, copies or exports a copy.** It belongs to the student, and when it is deleted, the teacher has none.
- **_I'm done_ is a message, not a lock.** The student can go on, and the teacher sees that.
- **A copy is shown to the class only if its student allows it,** with or without the name. Nothing is chosen beforehand.
- **30 days after the end the list is deleted,** with the names in it. No copy that was changed disappears without a date that its student could read before.

## 1. The five steps

```mermaid
flowchart LR
    A["1. Give as homework"] -->|one link| B["2. Each student gets a copy"]
    B --> C["3. The teacher sees all copies"]
    B -->|I'm done| C
    C --> E["5. Show one copy to the class"]
    B -->|allowed by the student| E
```

| Step | Who | Where |
|---|---|---|
| 1. Give a network as homework | Teacher | *Give as homework…* in `File`; also a line in *Share* |
| 2. Start, and work in the own copy | Student | The link `/h#<code>`, then the editor |
| 3. See all copies | Teacher | The tab *Homework* on the site's start page, then the list |
| 4. Say *I'm done* | Student | The strip above the copy |
| 5. Show one copy | Teacher | *Show to the class* on a copy |

## 2. Give a network as homework

![The dialog over the network: title, end, what to do, the name of the teacher, and Make the link](../assets/design/web-homework/light/01-give.png#only-light)
![The dialog over the network: title, end, what to do, the name of the teacher, and Make the link](../assets/design/web-homework/dark/01-give.png#only-dark)

- **What is given is the network as it is now,** without its evidence, like every copy. It is kept with the homework. Later changes to the network, or deleting it, change nothing for the students. So everybody starts from the same network, also somebody who starts a week later.
- **The students' age** stands in the first paragraph: *Your students must be at least 17.* A teacher with younger students can't use homework.
- **Title** starts as the network's name, up to 80 characters. **What to do** may stay empty, up to 1,000 characters, shown as plain text: an address in it isn't a link. A copy has no field for a written answer. A teacher who wants one says where it goes, for example into the description of a node.
- **The teacher's name** starts as the display name. It is what students read, also those without an account, so the teacher sees and can change it here. This is the one place where a name of an owner is shown to people without an account.
- **Due** is the last day. The line below it says what happens then: nobody can start any more, and the teacher sees the copies for 30 more days. It starts at two weeks from today and can be at most 50 days after the day the homework was given, also when it is changed later. Later days can't be picked. A browser keeps its access for 90 days after its last use, and 50 days, 30 days for the list and 7 days for *Restore* are 87. So nobody who comes back after the end finds the copy gone. The homework ends at the end of that day in the teacher's time zone.
- **After _Make the link_** the dialog shows the link with *Copy*, and *See the copies*. The link can be copied again from the list. A share link can't, because it opens a network; this one only lets somebody start. The code stands after the `#`, as in share links, so that it isn't in the server's logs.
- **At most 40 nodes and 1,000,000 cells.** A copy without an account can have 50 nodes, so there is room for 10 more. The menu entry stays visible, and the dialog says why it can't go on.
- **Who can give it:** the owner, signed in. A guest gets the sign-in dialog. For everybody else the entry is off, with the reason of *Share*. A gallery model is given by opening a copy first; the copy keeps its source and licence, and so do the students' copies.
- **How it differs from a copy link** ([#1339](https://github.com/UnBBayes/unbbayes/issues/1339)): both give a copy to each person. After a copy link nobody else sees the copy; after homework the teacher does, and the student knows it. The trial of [#1303](https://github.com/UnBBayes/unbbayes/issues/1303) tries copies without a tie; what a class does there helps with the words here.
- **From watching to the own copy.** Often the teacher first shows the network with class mode. If class mode is on, the dialog has one more tick after _Make the link_: *Offer it to everybody who looks at this network*. It is set beforehand, and can be changed from the list.
  Whoever looks at the network then has the strip *Prof. Lima gives this network as homework, due 29 Jan 2027.* with **Start the homework**, which opens the page of section 3. The chip *View only* says *To try evidence, start the homework* in place of *open a copy*, and that the teacher doesn't see a copy they open themselves. When the homework ends, both are as before.
- **In _Share_** a line under the paragraph at the top leads here: *Should everybody work in a copy of their own?* with *Give as homework…*

## 3. Start, and work in the copy

![The page of the link: from whom and until when, the task, what the teacher sees, the field for the name, and Start](../assets/design/web-homework/light/02-start.png#only-light)
![The page of the link: from whom and until when, the task, what the teacher sees, the field for the name, and Start](../assets/design/web-homework/dark/02-start.png#only-dark)

- **_Before you start_ is a box between the task and the name field.** It has four lines, each with a picture and its main words in bold: the age, what the teacher sees, what classmates see, and where the copy is. The age comes first, because it is the one line that can stop somebody. The date is bold under the title. In a first look at the earlier picture (by AI agents who knew nothing about it), *Start* came first, and what stood in grey below it was missed. Nothing stands below *Start* any more.
- **One line directly above _Start_,** only for somebody who isn't signed in: *By starting, you accept the Terms of use. The privacy notice says what we keep, and for how long.* This page has no guest banner, which has the first sentence elsewhere. Whoever is signed in accepted the terms at the sign-in, so the line isn't there for them.
  Both names are links that open a new tab, so that a typed name isn't lost. Each sentence is there only if the server has that text. Without both there is no line and no empty space ([as in the sign-in design](web-sign-in-ux.md#11b-where-the-terms-of-use-are-linked-3863)).
- **Whoever still doesn't read it** finds both again in the copy: the strip says that the teacher can see the work at any time, and after *I'm done* the strip offers *Take this copy off this browser…* to somebody without an account.
- **The field for the name is empty** when the page opens, always. *Start* with an empty field goes to it and says *Type a name first.* below it.
- **The name** has 1 to 40 characters and is needed. The page asks for a first name or a nickname, never for a full name or an e-mail address. Two students may type the same name; the list then adds the time each one started.
  The server keeps the name with the copy and sends it to this browser. **The browser itself stores it nowhere,** and the field has `autocomplete="off"`, so that the next person at a shared computer isn't offered the names typed before.
- **Without an account** the copy is in this browser only. The page says so before the start, also that the next person at a shared computer can open it.
  They find it again by the link, or [on the site's start page](#find-the-copy-again-on-the-sites-start-page).
- **With an account** the copy is under *My networks* on every computer. The teacher still sees only the typed name. Somebody who started without an account and signs in later keeps the copy by the step that exists today (*Keep*), and it stays in the teacher's list.
  The window *Keep* says today that networks nobody keeps are deleted 7 days after their last edit. For a homework copy its row says *This copy is homework. If you don't keep it, it is deleted on 28 Feb 2027.*
  Then the sentence for all of them speaks of the others: *Other guest networks you don't keep are deleted 7 days after their last edit.* If there is no other guest network, it says only *You can't open the networks you don't keep while signed in.*
  After *Not now*, the strip on the site's start page does the same. After *2 networks from before you signed in.* it says *The homework copy is deleted on 28 Feb 2027 if you don't keep it.*, or with several *Homework copies you don't keep are deleted, the first on 28 Feb 2027.* The sentence about 7 days comes after that, only if there is another guest network, and begins with *Other guest networks*.
  At a shared computer that window could take somebody else's copy. So homework copies have the same title there as on the site's start page, with the typed name, and only the copy that is open has its tick set.
- **Homework is for people of 17 and older,** the same age as accounts (D7, section 14). The page says so in the first line of *Before you start*. For students of 17 it adds *If you are under 18, show this page to a parent or guardian first*, because in Brazil they can't agree to everything alone ([the look-up of the rules](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8168857559)). And the teacher's dialog says it before the link is made. There is no box to tick, and nobody is asked for a date of birth: the server couldn't check either.
- **The site's footer is on this page too,** with *Privacy* and *Terms of use* ([sign-in design, section 11b](web-sign-in-ux.md)). A parent who is shown the page finds both there, and there is no guest banner here that could carry them.
- **Opening the link makes nothing.** The copy is made by *Start*.

**When the link is opened again**

| Who | What the page shows |
|---|---|
| A copy whose tie has ended | As if there were none: the link knows only copies that the teacher sees. The site's start page still has it |
| This browser or account has a copy | *This browser has Carla's copy.* with *Go on as Carla* and *I'm somebody else*, both with the same weight |
| Somebody is signed in, and the copy was made in this browser without an account | *This browser has Carla's copy, made without an account.* with *Move it to my account…*, which opens *Keep* for this copy, and *I'm somebody else*. The server doesn't open a guest's copy for an account |
| The homework has ended, no copy here | The sentence with the date, without a name field |
| The homework has ended, a copy here | The same sentence and *Go on as Carla* |
| 100 people have started | The sentence with *Ask Prof. Lima* |
| This browser has 5 copies of it (section 11) | The names to go on with, and *Sign in* for another one |
| The link is wrong, or the teacher's account is closed | The page *This link doesn't work* that exists |

### Find the copy again on the site's start page

![The site's start page without an account: the browser's own network, and below it the copies for homework, each with its student's name, and Delete or Restore](../assets/design/web-homework/light/13-home.png#only-light)
![The site's start page without an account: the browser's own network, and below it the copies for homework, each with its student's name, and Delete or Restore](../assets/design/web-homework/dark/13-home.png#only-dark)

**Without an account,** the tab *This browser's networks* has a part of its own below the other networks: **Copies for homework**, with the line *These copies don't count towards your 3 networks.* It is there only while this browser has such a copy, or one that can still be restored. If it has no other network, this part is all that the tab shows.

- **The typed name is in the title of the row,** *Wet grass, Carla's copy*, because at a shared computer all rows can have the same network. The title opens the copy.
- **Beside it** stand the teacher and the day it is due, and when the copy was last edited. After the end, the date on which it is deleted takes the place of the day it was due.
- **The typed name goes with the teacher's list.** Once the tie has ended, the title is *Wet grass, homework copy*, and beside it stand only the date on which it is deleted and the last edit. So when the list is deleted, nobody sees the name any more, as the teacher's dialog promises.
- **_Delete_ and _Restore_ work as for every network of a guest** ([sign-in design, section 6](web-sign-in-ux.md)). *Delete* asks first, and the question names the student and says that the teacher won't see the copy any more. Once the tie has ended, it is today's question. A deleted copy keeps its row for 7 days, with *Deleted on …* and *Restore*. For a screen reader both buttons have the whole title: *Delete: Wet grass, Carla's copy*.
- **What counts:** the number in the tab leaves these copies out, so that it fits *1 of 3 networks used*. Their own number stands in their heading, *Copies for homework (2)*. A deleted copy isn't counted, as today. If the browser has only homework copies, the tab has no number, and it is open in place of the gallery.
- **The order** is that of the other networks: the last edited first, deleted ones at the end. *Search my networks* finds the typed name too.

**Changes that wait in the browser** when a copy is deleted stay there as for every network, and are sent when the restored copy is opened.

**With an account** the copy is a row among the others under *My networks*, with the same title and the same words beside it, because there it counts like every network. When the tie ends, the row becomes an ordinary one.

**At a shared computer** everybody who opens this browser sees these rows, and can open or delete a copy, as the box *Before you start* says. *Take this copy off this browser…* takes the row away too.

### The copy

![The copy of a student: the strip that names the teacher and the end, with I am done; the task in a panel at the right](../assets/design/web-homework/light/03-copy.png#only-light)
![The copy of a student: the strip that names the teacher and the end, with I am done; the task in a panel at the right](../assets/design/web-homework/dark/03-copy.png#only-dark)

- **A chip beside the network's name says *Prof. Lima sees this*,** as long as it is true: also after *I'm done*, after the end, and when another strip has the place below the bar. On a phone it is an eye, with the same words for a screen reader. A click opens a note beside it:
  *Prof. Lima sees this copy while you work on it, and when you last changed it.* with **What to do** and **I'm done…** So both can always be reached. After the end it has **Change my answer…** in place of *I'm done…*
- **The strip has no ✕.** It comes after *the access has ended* in the order of [one strip at a time](web-sign-in-ux.md#3-guests-the-banner) and before the guest strip. On a homework copy the guest strip isn't needed until the end.
- **What to do** is a panel at the right that is open at the start. Below the task it says that changes are saved by themselves, and that *I'm done* only tells the teacher. On a phone it is a button in the strip and opens as a sheet.
  **The place at the right** belongs to the analyses while they are open, then to the selected node, as today. *What to do* is there when neither needs it: so a click on the canvas brings the task back while a student fills in a table. While it is hidden or closed, the strip has the button **What to do** on a computer too.
- **A homework copy doesn't count towards a guest's 3 networks,** and isn't deleted 7 days after the last edit while the homework runs. The browser's access to it lasts as long as the copy, also for somebody who comes back only after the end. For somebody with an account it counts towards the 200 networks an account can have.
- **Everything else is the editor as it is:** evidence, analyses, export, undo. The student can share the copy like any network of their own, with an account.
- **Offline or a lost connection:** as in every network today. The teacher sees what has reached the server.
- **A file can't be handed in.** Somebody who works in the desktop program opens the file on the web, but that is a network of their own, without the tie. The homework copy is the place to work.
- **⌘K** has the same commands as the menus: *What to do* and *I'm done…* for the student, *Give as homework…* and *All copies* for the teacher.
- **The Assistant** isn't in the web editor. When it comes, its own design says whether it helps in a homework copy.

**Taking the copy off a shared computer.** For somebody without an account, `File` has *Take this copy off this browser…* It asks first. After it nobody can open the copy in this browser, the student included; the teacher sees it until the list is deleted.
Nothing about the copy stays behind in the browser: its row on the site's start page goes, and so do its entry in the browser's own list of opened networks and any change that was waiting to be sent. So it is taken off only when the server has all changes. If the server can't be reached, the dialog stays and says so, like every action that needs it.
If the copy is open in another tab, that tab gets what it gets today when an access ends: *You no longer have access to this network.*, with its unsent changes as a list, and keeps nothing for later.
**It isn't deleting:** the dialog says that the teacher still sees the copy. Whoever wants it gone uses *Delete* on the site's start page before that. Afterwards only the teacher can take it off the list.

## 4. I'm done

![The question after I am done: you can still change your copy; may the teacher show your work to the class, with three choices of which none is chosen](../assets/design/web-homework/light/04-done.png#only-light)
![The question after I am done: you can still change your copy; may the teacher show your work to the class, with three choices of which none is chosen](../assets/design/web-homework/dark/04-done.png#only-dark)

- **It doesn't lock the copy.** A mistake that is found one minute later can be corrected without asking anybody. The teacher sees *Done 27 Jan, 14:20, changed since*.
- **It can be taken back:** *Change…* in the strip opens the same question, and *Not done yet* takes it back.
- **A name inside the network isn't hidden.** A student may have typed it into the name of a node or a state. Descriptions aren't sent to classmates. The choice *Yes, without my name* says so below it: *The class can still read a name that you typed into the network.*
- **The question about showing has no choice made beforehand.** *I'm done* works without an answer; the teacher then reads that the student hasn't said yet.
- **The answer can be changed as long as the list exists,** also after the end: *Change…* in the strip, and then *Change my answer…* in the note of the chip. After the end the window has only the question about showing.
- **Before _I'm done_ the teacher sees the copy too.** The homework's page says so before the start. A list that hides unfinished work would hide exactly the students who need help.
- **After the end** the button is gone, and the copy can still be changed. The list says *changed since* also for a change after the end.

## 5. The list of copies

![The list for the teacher: name, state, last change and nodes of each copy in three groups: not changed yet, working, done; above it the link for students, filters, Hide names and a search field](../assets/design/web-homework/light/05-list.png#only-light)
![The list for the teacher: name, state, last change and nodes of each copy in three groups: not changed yet, working, done; above it the link for students, filters, Hide names and a search field](../assets/design/web-homework/dark/05-list.png#only-dark)

- **Where:** the tab *Homework* on the site's start page, only for somebody who has given one. Each row there is one homework with its numbers, and opens this list.
- **In three groups, with those first who may need help:** *Not changed yet*, *Working* with the longest without a change first, and *Done*. Each heading has its number, the first one a mark at the edge. A change after *I'm done* is a chip of its own, *changed since*. From two days on, the last change also says how long ago it was.
  The program can't know who needs help. It shows who hasn't begun and who has stopped.
- **A click on a heading of a column sorts by it,** then without groups; a second click turns the order round, a third brings the groups back. The list updates by itself while it is open, without moving rows under the pointer: a new row or order waits until the pointer has left the table.
- **_Hide names on this screen_** shows *Student 1, Student 2…* here and above a copy, for when the teacher's screen is on the wall. It stays on in this browser until it is switched off. The numbers follow the order of starting, not of the names. It switches itself on [while a copy is shown without its name](#7-show-a-copy-to-the-class).
- **The list shows who started, not who is missing.** It says so below the table: UnBBayes doesn't have the class list, and a typed name proves nothing. It isn't a tool for marks.
- **Menu ⋯:** *Change the text or the end…*, *End the homework…*, *Delete this list…*, which doesn't wait for the 30 days. Each row has its own **⋯** beside *See the copy*, also on a phone, with *Take off this list…*, for somebody who started twice or doesn't belong to the class.
- **While the homework runs, a copy that was never changed is deleted at once** when it is taken off, and its place is free again. *Never changed* means no edit and no evidence; the server checks it in the moment of the click. Nothing is lost, so there is no *Restore*, and its student can start again from the link.
  With an account too, because it is still the network that was given. After the end nobody can start again, so then such a copy keeps its date like the others, and *Delete the copies nobody has changed…* isn't in the menu.
- **When somebody fills the list on purpose:** *Delete the copies nobody has changed…* in the menu ⋯ frees all those places in one step. If changed copies fill it, the teacher ends the homework and gives the network again, with a new link. When all places are taken, a line above the table says so.
- **States:** no copies yet · loading (three grey rows) · failed (*Try again*) · copies that students deleted, as one line with their number and without names.

## 6. Look at a copy

![A copy as the teacher sees it: the name of the student, 3 of 9 with arrows, View only, and the strip while the class sees it](../assets/design/web-homework/light/06-look.png#only-light)
![A copy as the teacher sees it: the name of the student, 3 of 9 with arrows, View only, and the strip while the class sees it](../assets/design/web-homework/dark/06-look.png#only-dark)

![A chance node's panel as the teacher sees it: the description, the states, the evidence and the table as text](../assets/design/web-homework/light/06-panel-chance.png#only-light)
![A chance node's panel as the teacher sees it: the description, the states, the evidence and the table as text](../assets/design/web-homework/dark/06-panel-chance.png#only-dark)
![A utility node's panel as the teacher sees it: the table as text](../assets/design/web-homework/light/06-panel-utility.png#only-light)
![A utility node's panel as the teacher sees it: the table as text](../assets/design/web-homework/dark/06-panel-utility.png#only-dark)

- **The strip has _Show to the class_** when the student has said yes: *Carla allows you to show this copy, without the name.* The other lines are in [section 7](#7-show-a-copy-to-the-class).
- **Only for looking,** live, with the student's evidence. It is the view that exists for people who may only look, so also the analyses that change nothing. **There is no *Open a copy* and no export,** and the server refuses both. A copy of the teacher's own would stay when the student deletes the work, and could be shown although
  the student said *No*. The line in the panel *Evidence* is *You can look at this copy, not change it.*
- **What can't be used isn't there:** no tools for drawing, no *Undo*, *Arrange*, *Clear evidence*, *Export* or *Share*. Today a network that is only for looking shows them in grey. The same holds for classmates in section 7.
- **A node's panel is text, not grey fields:** the description, the states, the evidence and the table, with nothing to type in and no buttons that change the copy. The choice between states as rows and as columns stays. The same holds for classmates in section 7.
- **Nodes can't be copied and the copy can't be printed.** Today ⌘C and *Print* work for everybody who may look. Here ⌘C on nodes puts nothing on the clipboard and says *Nodes of this copy can't be copied.*, and *Print* isn't in the menu; ⌘P says *This copy can't be printed.* This is a rule of the page, not of the server: what a browser shows can always be kept, see section 7. The CSV of the analysis of scenarios can still be downloaded: it is the result of an analysis the teacher may run, not the student's file.
- **`‹ 3 of 9 ›`** goes through the list as it is filtered and sorted. *All copies* goes back to it. **It never changes what the class sees:** the strip says so on the copy that is shown, and on every other one it says *The class sees another copy, not this one.* with *Stop showing*.
- **Why the teacher can't change it:** the work stays the student's, and nobody has to ask who changed what. To explain something, the teacher uses a network of their own with class mode.
- **If the teacher should have the work,** the student sends the file from *Export…* or, with an account, shares the copy. Then the student has given it, and the rules of *Share* hold.
- **Earlier versions** aren't shown to the teacher: only people who may edit can read them ([#3885](https://github.com/UnBBayes/unbbayes/issues/3885)).

## 7. Show a copy to the class

![What the other students see: the copy of a classmate, only for looking, with Back to my copy](../assets/design/web-homework/light/07-class.png#only-light)
![What the other students see: the copy of a classmate, only for looking, with Back to my copy](../assets/design/web-homework/dark/07-class.png#only-dark)

1. *Show to the class* is there when the student has said yes. Otherwise the strip says why not, and *Ask Carla* puts the question into Carla's copy. Asking works once a day for each copy, and not after a *No*.
2. Everybody who has started this homework gets a strip in their own copy with *Look*. Nobody's screen changes by itself.
3. They see the copy live, in the same tab, only for looking. A student who hasn't finished finds *I'm done…* in the note of the chip, because this strip takes the place of the other one. *Back to my copy* or *Stop showing* ends it, and so does deleting the list.
4. The student whose copy it is reads all the time that it is shown, with *Stop it*, which counts at once. So does changing the answer to *No*.

The rules for it:

- **Also after the end, as long as the list exists.** Talking about the work comes mostly then. *Ask Carla* and the student's answer work as before.
- **One copy at a time** for each homework.
- **Without the name** nobody else gets it, also not in what the server sends (section 10). The teacher sees it as always.
- **Without the name on the teacher's screen too.** That screen is often on the wall, above all while a copy is shown. So from *Show to the class* until *Stop showing*, names are hidden there as with *Hide names on this screen*: the chip above the copy says *Student 3 · name hidden*, and the list and all other copies have numbers too.
  A click on the chip shows the name in a note, until the note is closed. Above the list stands *Names are hidden on this screen while you show a copy without its name.*, and the tick can be taken off. Afterwards the names are back, unless they were hidden before.
  When the student allows the name, nothing is hidden.
- **It is live:** the strip says so, because the student may still be working in it.
- **Classmates can't copy, export or print it,** as in section 6, because the student agreed to showing and not to giving it away. The server refuses it too. That is a promise about UnBBayes, not about every browser: to draw the network, the browser has to receive it, so somebody with technical knowledge can save what was sent.
  UnBBayes can't prevent that, and no photo of the screen either. The same is true for the teacher.
- **A teacher who shows the own screen on the wall without *Show to the class*** shows whatever is on it. No program can ask the student then. The tutorial says: ask first, and use *Hide names*.

All lines above the canvas, for each person:

![The strips of the student, of the classmates and of the teacher](../assets/design/web-homework/light/11-strips.png#only-light)
![The strips of the student, of the classmates and of the teacher](../assets/design/web-homework/dark/11-strips.png#only-dark)

## 8. On a phone

| Start (Portuguese) | The copy | The list |
|---|---|---|
| ![The homework's page on a phone](../assets/design/web-homework/light/08-phone-start.png#only-light)![The homework's page on a phone](../assets/design/web-homework/dark/08-phone-start.png#only-dark) | ![The copy on a phone, with What to do and I am done in the strip](../assets/design/web-homework/light/09-phone-copy.png#only-light)![The copy on a phone, with What to do and I am done in the strip](../assets/design/web-homework/dark/09-phone-copy.png#only-dark) | ![The list on a phone, one block for each copy](../assets/design/web-homework/light/10-phone-list.png#only-light)![The list on a phone, one block for each copy](../assets/design/web-homework/dark/10-phone-list.png#only-dark) |

| The teacher looks at a copy | The site's start page (Portuguese) |
|---|---|
| ![A copy on the teacher's phone: the name and the arrows in the bar, Show to the class in the strip](../assets/design/web-homework/light/12-phone-look.png#only-light)![A copy on the teacher's phone: the name and the arrows in the bar, Show to the class in the strip](../assets/design/web-homework/dark/12-phone-look.png#only-dark) | ![The copies for homework on the site's start page on a phone, in Portuguese](../assets/design/web-homework/light/14-phone-home.png#only-light)![The copies for homework on the site's start page on a phone, in Portuguese](../assets/design/web-homework/dark/14-phone-home.png#only-dark) |

Dialogs are full sheets, as elsewhere, also *Give as homework…* In the list the number of nodes and the time of the last change are left out, and the last change has its label. Above a copy, the arrows stay in the bar with *3/9*, which a screen reader reads as *3 of 9*. The name of the student takes the place of the chip *View only*, and *All copies* goes into the menu ⋯. With a tap on the name, the note says both: *You can look at this copy, not change it.*, and while it is shown without the name, the chip has *Student 3* and the note the name.

## 9. How long things stay

| What happens | The student's copy | The teacher's list |
|---|---|---|
| The homework ends | Stays and can be changed | Stays for 30 days, then it is deleted with all names |
| 30 days after the end, student with an account | An ordinary network; the strip is gone | Deleted |
| 30 days after the end, without an account | Deleted, as the strip has said since the end. *Export…* or *Sign in to keep it* prevents the loss | Deleted |
| The student deletes the copy [on the site's start page](#find-the-copy-again-on-the-sites-start-page), with or without an account | Deleted, with *Restore* for 7 days as today, but without an account never later than 7 days after its date | The row goes at once; one more in *copies were deleted*. After *Restore* it comes back, if the list still exists |
| The student deletes the account | Deleted, as today | The same, without a way back |
| The student hands the copy to somebody else ([#3825](https://github.com/UnBBayes/unbbayes/issues/3825)) | Belongs to the new owner, without the tie | The row goes |
| **The tie ends:** the teacher takes a copy off the list, deletes the list, or deletes the account | Stays. Without an account it is deleted **30 days after that day**, or on the date it already had, and the strip names the date | The row or the list goes at once; without the account nobody can start any more |
| While the homework runs, the teacher takes off a copy that was **never changed** | Deleted at once, without *Restore*. An open tab says so and leads back to the homework's page. If that tab still has changes that the server doesn't know, it says that instead, and keeps them for *Export…* | The row goes, and its place is free |
| The operator blocks the teacher ([#3876](https://github.com/UnBBayes/unbbayes/issues/3876)) | As when the tie ends, once the block is final. Until then it stays | Nobody can open it or start |

**The 30 days always count from the day the tie ends or the homework's end,** never from the last edit. Otherwise a copy that wasn't touched for a week would be gone within the hour. If the copy already has a date, because the homework has ended, that date stays: so a browser's access always lasts longer than the copy. The strip then says:
*Prof. Lima doesn't see this copy any more. Without an account, it is deleted on 28 Feb 2027. Export it, or sign in to keep it.* With an account the chip just goes away.

*Deleted* means that nobody can open it. As with every network, the server keeps it for 7 more days for *Restore*. Only a copy that was never changed, and is taken off while the homework runs, is gone at once.

**A restored copy keeps its date.** If somebody without an account restores it after that date, it opens once more until the 7 days for *Restore* are over, counted from the date: for a copy deleted on 28 Feb 2027, until 7 Mar 2027. The strip above says so, with that day. There is time to export the copy or to sign in and keep it, and then it is gone for good, without another *Restore*. It never becomes a guest's network like the others.
So what section 12 says stays true: deleted 30 days after the end, and gone for good up to 7 days later, whatever somebody clicks.

*Delete account* names running homework, as it names shared networks. Handing networks over (#3825) doesn't hand over homework in the first version. *Download my data* (#3825) will have the teacher's homework with title and task, without the students' names, and a student's copies, with the typed name as long as the copy is on the teacher's list.

## 10. Who may do what

The server decides this in the one place that decides it today (`Authorizer`). The page only shows it.

| | Own copy | Another student's copy | The list and the names |
|---|---|---|---|
| Student | Everything | Nothing, unless its student shares it. Look, while it is shown | Nothing |
| Teacher | — | Look and use the analyses, until the list is deleted. No copy, no export, no print, no earlier versions | Everything |
| Somebody with the link who hasn't started | — | Nothing, also while one is shown | Nothing |
| Anybody else | — | Nothing | Nothing |

**This is a new rule, not only a new row.** Today only a network of an account can be opened by somebody else, and most copies will be guests' networks.

- **Homework is a source of access of its own,** beside membership and link, also for a guest's copy. It is checked where the others are (`given`), so that an open connection ends when the access ends.
- **Classmates get less than _read_.** Reading today means opening, asking and exporting. They need a smaller right. The teacher's is between the two:

    | What is sent | To the teacher | To classmates, while it is shown |
    |---|---|---|
    | Nodes, states, arcs, positions and colours; the beliefs and the student's evidence | Yes | Yes |
    | The probability tables, because the class talks about them | Yes | Yes |
    | Descriptions, notes and where a table's numbers come from | Yes | No. *Find* then looks only in the names |
    | Answers of the analyses that change nothing | Yes | No |
    | The typed name | Yes | Only if the student allowed it |
    | Export, a copy, earlier versions, anything about the account | No | No |

- **Looking at somebody's copy leaves no trace in the browser.** Today the editor notes every network that a link opened, and the site's start page lists it under *Opened in this browser*. A student's copy isn't noted there, neither for a classmate nor for the teacher: when the showing ends, nothing of it is left. The teacher finds the copies in the list, and a classmate has no way back.
- **Neither the teacher nor classmates get anything about the student's account.** Today, whoever opens somebody else's network while signed in gets the owner's name and sign-in provider (`shared.by`), and each edit carries its author's account ID. For homework the server sends the typed name to the
  teacher, and to classmates only if the student allowed it.
- **API tokens** can't read the list or the copies in the first version, also not the teacher's.
- The answers for *not allowed* and *doesn't exist* are the same.
- A copy starts with class mode off. If the student switches it on, the teacher can still look.
- The teacher isn't a member of the copy: *People* in *Share* says *Prof. Lima sees this copy until the homework's list is deleted*, without *Remove*.

## 11. Limits

| Limit | Value | Why |
|---|---|---|
| Copies for each homework | 100 | Two or three classes; a link that gets around can't fill the server. A guest's copy that was changed counts until it is gone from the server, also when it was taken off the list. One that was never changed stops counting when it is taken off while the homework runs, and so does one with an account at any time, which is then an ordinary network of that account |
| Lists for each account | 10 | A homework each week. Ended ones count until their list is deleted, because their copies are still there |
| Copies in all the homework of an account | 300 | The homework's page then says that there is no room. If changed copies fill three lists, places come back only when those copies are gone, at most 37 days after their list was deleted. Until then only the server's operator can help |
| Homework copies for each browser without an account | 5 of the same homework | Several students at one computer. *Start* checks it; copies that were deleted or taken off this browser don't count, and *Restore* always works |
| Nodes of the network that is given | 40 | Section 2 |
| Nodes and cells of a copy | As for a guest or an account today | |

**A class behind one address fits** in the limits of today, by their numbers: 60 new networks in a row and 60 open editors for each address. One tab has one open network, also when it looks at a classmate's copy.

**What gets tight first has to be measured.** The public copy takes 3,000 networks in all (`deploy/cloudrun/service.yaml`), and another server 200 unless its operator changes that. The public copy also has 180 open editors in all and 400 MB of storage. Four classes of 45 at the same time would take every editor.
So part 0 measures networks, editors and storage with small copies, on a local server, and gives homework a share of each, so that it can't push out everybody else. The numbers above may change with that.

## 12. Privacy

Students can be 17 years old, so the design collects as little as it can: a nickname, times and the copy. No e-mail address, no account, no marks, no log of what a student did when.

**The exact texts are on [a page of their own](web-homework-words.md),** in English and Portuguese, approved by Rommel on 2026-12-29. In short, they say:

1. Whoever gives homework sees the typed name, the copy and the time of its last change. UnBBayes gives them no way to copy or export it, but can't prevent that somebody saves what their browser shows.
2. Classmates see a copy only if its student allows it, and can be shown the name only if that is allowed too. The same holds for them: no way to copy or export it, and no promise about what a browser can save.
3. Homework, names and copies made without an account are deleted 30 days after the end.
4. The teacher or the school decides whether their students may use it, and tells them or their parents what their rules ask for.
5. Everybody who has the link can read the teacher's name and the task, without an account.
6. What is deleted can still be restored for 7 days, so *deleted* means gone for good a week later.
7. Homework is for people of 17 and older, like accounts. The notice's sentence about younger guests goes with Web 1.3.0, before homework comes. When homework is turned on, [our assessment about young people](../developer/web-young-people.md) is read again.
8. A student deletes the copy without having to ask anybody, with or without an account. Taking it off the browser doesn't delete it.

**What the browser keeps:** the cookie that every guest has, and the copy's ID and network name in the list of opened networks, as for every network. It doesn't keep the typed name (section 3), so the notice's list of what is stored in the browser needs nothing new.

**The terms of use need three changes.** They say that everybody who can open a network can also copy and export it: that isn't so for a homework copy, neither for the teacher nor for the class. And they have to name the age for homework, for the teacher who gives it and for the student: the sentences for accounts are in [the sign-in design](web-sign-in-ux.md#11c-the-minimum-age-3892), and homework adds itself to them. The third is a sentence for schools: we sign no contracts about data ([Rommel, 2026-12-29](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8195970102)).

**Homework is off until the operator turns it on:** `unbbayes.web.homework.enabled`, by default `false`, because part 1 is built before these words are approved. The public copy turns it on only together with the words that Rommel approved.

- **A server without sign-in** has no homework either, because the teacher needs an account.
- **While it is off,** nothing of it can be seen or answered: no *Give as homework…*, no line in *Share*, no tab, and `/h` shows *This link doesn't work*. The server answers as for something that doesn't exist.
- **If it is turned off again** while homework runs, students can still open, export and delete their copies from the site's start page, though the homework's link doesn't work any more, the teacher sees nothing any more, and everything is still deleted on its date.

## 13. What comes after it

Three wishes are related and aren't part of this. Each gets an issue of its own, in this order:

| Order | Wish | Why here |
|---|---|---|
| 1 | One student edits the teacher's network while the others watch | The smallest: class mode with one more person who may edit. Needs a student with an account, or a turn that is given to a browser |
| 2 | Students see where the teacher is looking | New, but only from one to many, and nothing is stored |
| 3 | Evidence that only the student sees | The largest: beliefs for each viewer on the server. Homework already covers a part, since each student has a copy to try things in |

Also not in the first version: comments on a copy, marks, a class list, giving the same homework to a second class as a new list (give the network again), and an own link to come back without an account.

## 14. Decisions

- **D1. No account for students.** They start from the link within a minute, and a class doesn't have to wait until everybody has signed in. The price: without an account, a copy can't be opened at another computer, and a lost browser means a new start.
- **D2. The teacher only looks,** without a copy or an export. Section 6. The alternative, *Open a copy* for the teacher, is handy for trying something out, but then the homework's page would have to say that the teacher can keep the work.
- **D3. _I'm done_ doesn't lock.** Section 4. The alternative, handing in a frozen copy, needs a way to take it back and a rule for late work.
- **D4. The student decides about showing,** and nothing is chosen beforehand. The alternative, that the teacher decides, is faster in class, but a student can't know who sees the work.
- **D5. 30 days after the end.** Long enough to talk about the work in class, short enough for the names of students. The alternatives are 7 days, or until the teacher deletes it.
- **D6. The homework keeps its own start network.** The alternative, a copy of the network as it is at each start, gives students different tasks without telling anybody.

- **D7. Homework is for people of 17 and older,** the same age as accounts, although it needs none. It is made for students at a university. 16 would be possible too: a law in Brazil asks for a parent's account only [until the 16th birthday](https://www.gov.br/anpd/pt-br/centrais-de-conteudo/materiais-educativos-e-publicacoes/guia-mecanismos-de-afericao-de-idade.pdf/@@display-file/file) (page 19 of the authority's guide of December 2026), if it counts for us. But hardly anybody at a university is 16, and one age for everything is easier to say. Not 18, because first-year students can be 17. The price: a teacher with younger students can't use it. Opening it for them is a new decision, with the rules for children's data looked up first.

- **D8. Without an account, the copies stand on the site's start page too,** with *Delete* and *Restore*. The alternative, only through the homework's link, shows fewer names at a shared computer. But the link shows them there as well, and somebody who has lost it could neither go on nor delete the copy.
- **D9. The server sends the typed name, the browser doesn't store it.** The alternative, keeping it in the browser, saves nothing, because the server has it for the teacher anyway. It would leave names behind at a shared computer.

[Rommel decided](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8166978299) D1, D4, D5, D7, the points of section 12 and the changes in the terms on 2026-12-28. For D7 he first said 16, and [then 17](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8169071346). On 2026-12-29 he [confirmed 17](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8195970102), and approved the line above *Start* and the sentence for schools. The exact words of the notice and the terms, in English and Portuguese, still go to Rommel.

## 15. Accessibility

- The strips and dialogs follow the rules of the [sign-in screens](web-sign-in-ux.md#accessibility). A strip that appears while somebody works (*is showing your work*, *would like to show*) is `role="status"`.
- *Done* is a word with a check mark, never only a colour. The table has real headings; on a phone each block is read as name, state, last change and *See Carla's copy*. The groups are headings of rows.
- The arrows have names (*Previous copy*, *Next copy* · *Cópia anterior*, *Próxima cópia*) and work with the keyboard. After a step the focus stays on the arrow, and the new name is read out.
- On the homework's page the focus begins at the heading, so that a screen reader reads *Before you start*, which is a heading too, before the field. Enter in the field starts. The line about the terms comes between the field and *Start*, and the button refers to it (`aria-describedby`), so that a screen reader reads it with the button.

## 16. Plan

| Part | Builds | Done when |
|---|---|---|
| 0 | Measure copies on a local server, never on the public copy; the share for homework | The Uber TL has seen the results before part 1 starts. `docs/developer/web-limits.md` has the limits and how they were measured |
| 1 | The switch, off by default; give, the homework's page, the copy with its strip and panel, *I'm done*, the list, looking at a copy; what is deleted when | Server tests for student, other student, teacher and nobody, for each row of section 10. No answer to the teacher has the student's account name, provider or ID. 40 browsers behind one address start and work. The deleting of section 9 is tested with a clock, also a copy that was never changed before and after the end, and a tab with changes that the server doesn't know. While the switch is off, a test finds no answer of homework anywhere. The teacher gets no export, no copy, no nodes by ⌘C and no print. The test in a real browser goes through giving, starting, *I'm done* and looking at 375 px too. Class mode leads into the homework. Without an account, a copy is opened, deleted and restored from the site's start page; it doesn't count towards the 3. Restored after its date, it is gone for good 7 days after that date, tested with a clock. When the tie ends, no answer has the typed name any more, also not to the student's own browser. After *Take this copy off this browser*, a test finds nothing of the copy in the browser's storage, and the typed name is never there. The line above *Start* is there only without an account |
| 2 | Showing a copy, with asking and stopping | A student's *No* and *Stop it* count at once for everybody who looks. The typed name isn't in any answer to classmates when it isn't allowed, and nothing about the account ever is. After a showing, a test finds nothing of the copy in the storage of the browser that looked. One test goes through every way to the data with the right of a classmate: the open connection, each question, export, copy and earlier versions; another one tries ⌘C and *Print*. 39 classmates open one copy at the same time. While a copy is shown without its name, the teacher's page has that name nowhere on the screen: not above the copy, in the list, in the title of the browser's tab or for a screen reader, until the note is opened. Showing, asking and changing the answer work after the end |
| 3 | The tutorial in English and Portuguese ([#3611](https://github.com/UnBBayes/unbbayes/issues/3611) or its own), the privacy notice and the terms | The five steps work as written, by somebody who didn't build them. The sentence about the age is checked against the official rules, and [the approved words](web-homework-words.md) go in unchanged |

Parts 1 and 2 have pictures of every screen here, light and dark, English and Portuguese, at 1280 and 375 px. Part 1 can be used without part 2: its question then doesn't have the part about showing.

## 17. The words

**Giving homework**

| English | Português |
|---|---|
| Give as homework… | Dar como tarefa… |
| Should everybody work in a copy of their own? | Cada pessoa deve trabalhar na própria cópia? |
| Give "{network}" as homework | Dar "{rede}" como tarefa |
| Everybody who starts from the link gets a copy of their own. You see all copies on your start page, under Homework. If you change your network later, theirs stay as they are. | Quem começar pelo link recebe uma cópia própria. Você vê todas as cópias na sua página inicial, em Tarefas. Se você mudar sua rede depois, as deles ficam como estão. |
| Your students must be at least 17. | Seus alunos precisam ter pelo menos 17 anos. |
| Title | Título |
| What to do | O que fazer |
| Your changes are saved by themselves. "I'm done" only tells {teacher} that you've finished. | Suas alterações são salvas automaticamente. "Terminei" só avisa {professor} que você acabou. |
| Change my answer… | Mudar minha resposta… |
| Your name, as your students know you | Seu nome, como seus alunos conhecem você |
| Due | Prazo |
| Nobody can start after this day. You can see the copies for 30 more days. | Depois desse dia, ninguém mais pode começar. Você pode ver as cópias por mais 30 dias. |
| Make the link | Criar o link |
| Send this link to your students. You find it again in the list of copies. | Envie este link aos seus alunos. Você o encontra de novo na lista de cópias. |
| See the copies | Ver as cópias |
| Offer it to everybody who looks at this network | Oferecer a quem estiver vendo esta rede |
| This network has {n} nodes. Homework can have 40 at most, so that everybody can add to it without an account. | Esta rede tem {n} nós. Uma tarefa pode ter no máximo 40, para que todos possam acrescentar nós sem conta. |
| You have 10 lists of homework, the most you can have. Delete one first. | Você tem 10 listas de tarefas, o máximo possível. Exclua uma delas antes. |

**The homework's page**

| English | Português |
|---|---|
| Homework from {teacher} | Tarefa de {professor} |
| Due {date} | Prazo: {data} |
| Before you start | Antes de começar |
| **You must be at least 17.** If you are under 18, show this page to a parent or guardian first. | **É preciso ter pelo menos 17 anos.** Se você tem menos de 18 anos, mostre esta página primeiro à sua mãe, ao seu pai ou a outro responsável. |
| **{teacher} sees** the name you type here, your copy while you work on it, and when you last changed it. | **{professor} vê** o nome que você digitar aqui, sua cópia enquanto você trabalha nela e quando você a alterou pela última vez. |
| **Your classmates** see your work only if you allow it. | **Seus colegas** só veem seu trabalho se você permitir. |
| Your first name or a nickname that {teacher} knows | Seu primeiro nome ou um apelido que {professor} conheça |
| By starting, you accept the **Terms of use**. The **privacy notice** says what we keep, and for how long. | Ao começar, você aceita os **Termos de uso**. O **aviso de privacidade** diz o que guardamos, e por quanto tempo. |
| Start | Começar |
| Type a name first. | Digite um nome antes. |
| **Without an account, your copy is only in this browser.** On a shared computer, the next person can open it. To go on at another computer, sign in first. | **Sem conta, sua cópia fica só neste navegador.** Em um computador compartilhado, a próxima pessoa pode abri-la. Para continuar em outro computador, entre na sua conta antes. |
| You're signed in, so you can go on at any computer. {teacher} sees only the name you type here, not your account. | Você entrou na sua conta, então pode continuar em qualquer computador. {professor} vê só o nome que você digitar aqui, não sua conta. |
| This browser has {student}'s copy. | Este navegador tem a cópia de {aluno}. |
| Go on as {student} | Continuar como {aluno} |
| This browser has {student}'s copy, made without an account. | Este navegador tem a cópia de {aluno}, feita sem conta. |
| Move it to my account… | Passar para a minha conta… |
| I'm somebody else | Sou outra pessoa |
| This homework ended on {date}. Nobody can start it any more. | Esta tarefa terminou em {data}. Ninguém mais pode começá-la. |
| 100 people have started this homework, the most it can have. Ask {teacher}. | 100 pessoas começaram esta tarefa, o máximo que ela pode ter. Fale com {professor}. |
| This browser has 5 copies of this homework, the most it can have without an account. Sign in to start another one. | Este navegador tem 5 cópias desta tarefa, o máximo possível sem conta. Entre na sua conta para começar outra. |
| There is no room for another copy right now. Tell {teacher}, and try again later. | Não há espaço para mais uma cópia agora. Avise {professor} e tente de novo mais tarde. |

**The copy on the site's start page**

| English | Português |
|---|---|
| Copies for homework ({n}) | Cópias de tarefas ({n}) |
| These copies don't count towards your {n} networks. | Estas cópias não contam para as suas {n} redes. |
| {network}, {student}'s copy | {rede}, cópia de {aluno} |
| {network}, homework copy | {rede}, cópia de tarefa |
| for {teacher}, due {date} | para {professor}, prazo: {data} |
| for {teacher}, is deleted on {date2} | para {professor}, será excluída em {data2} |
| is deleted on {date2} | será excluída em {data2} |
| Delete "{network}", {student}'s copy? You can restore it for {n} days. {teacher} won't see it any more. | Excluir "{rede}", a cópia de {aluno}? Você pode restaurá-la por {n} dias. {professor} não a verá mais. |

**After signing in, in the strip and in the window _Keep_**

| English | Português |
|---|---|
| The homework copy is deleted on {date2} if you don't keep it. | A cópia de tarefa será excluída em {data2} se você não a mantiver. |
| Homework copies you don't keep are deleted, the first on {date2}. | As cópias de tarefas que você não mantiver serão excluídas, a primeira em {data2}. |
| Other guest networks are deleted {n} days after their last edit. | As outras redes de visitante são excluídas {n} dias depois da última edição. |
| Other guest networks you don't keep are deleted {n} days after their last edit. You can't open them while signed in. | As outras redes de visitante que você não mantiver são excluídas {n} dias depois da última edição. Você não consegue abri-las com a conta aberta. |
| You can't open the networks you don't keep while signed in. | Você não consegue abrir as redes que não mantiver com a conta aberta. |

*edited …*, *Deleted on …*, *Delete* and *Restore* are the words of today.

**The copy**

| English | Português |
|---|---|
| Homework for {teacher}, due {date}. {teacher} can see your work at any time. | Tarefa para {professor}, prazo: {data}. {professor} pode ver seu trabalho a qualquer momento. |
| What to do | O que fazer |
| I'm done… | Terminei… |
| You said on {date}, {time} that you're done. You can still change your copy. | Você avisou em {data}, {hora} que terminou. Você ainda pode alterar sua cópia. |
| Change… | Mudar… |
| This homework ended on {date}. Without an account, your copy is deleted on {date2}. Export it, or sign in to keep it. | Esta tarefa terminou em {data}. Sem conta, sua cópia será excluída em {data2}. Exporte-a ou entre na sua conta para mantê-la. |
| {teacher} doesn't see this copy any more. Without an account, it is deleted on {date2}. Export it, or sign in to keep it. | {professor} não vê mais esta cópia. Sem conta, ela será excluída em {data2}. Exporte-a ou entre na sua conta para mantê-la. |
| Export… | Exportar… |
| {teacher} sees this | {professor} vê isto |
| {teacher} sees this copy while you work on it, and when you last changed it. | {professor} vê esta cópia enquanto você trabalha nela e quando você a alterou pela última vez. |
| Sign in to keep it | Entrar para mantê-la |
| This copy is homework. If you don't keep it, it is deleted on {date}. | Esta cópia é de uma tarefa. Se você não a mantiver, ela será excluída em {data}. |
| Take this copy off this browser… | Tirar esta cópia deste navegador… |
| Take this copy off this browser? | Tirar esta cópia deste navegador? |
| Nobody can open it here any more, not even you. {teacher} still sees it, until {date}. To keep it, export it first. | Ninguém mais poderá abri-la aqui, nem você. {professor} continua a vê-la, até {data}. Para guardá-la, exporte-a antes. |
| Take it off | Tirar |
| {teacher} took this copy off the list. Nothing was changed in it, so it was deleted. | {professor} tirou esta cópia da lista. Nada tinha sido alterado nela, então ela foi excluída. |
| {teacher} took this copy off the list, and it was deleted. Your last changes hadn't reached the server. Export the copy to keep them. | {professor} tirou esta cópia da lista, e ela foi excluída. Suas últimas alterações não tinham chegado ao servidor. Exporte a cópia para guardá-las. |
| Start again | Começar de novo |
| Save | Salvar |
| {teacher} would like to show your work to the class. | {professor} gostaria de mostrar seu trabalho à turma. |
| Answer… | Responder… |
| {teacher} is showing your work to the class, without your name. | {professor} está mostrando seu trabalho à turma, sem seu nome. |
| {teacher} is showing your work to the class, with your name. | {professor} está mostrando seu trabalho à turma, com seu nome. |
| Stop it | Parar |

**I'm done**

| English | Português |
|---|---|
| Tell {teacher} that you're done? | Avisar {professor} que você terminou? |
| You can still change your copy afterwards. {teacher} sees that you did. | Você ainda pode alterar sua cópia depois. {professor} vê que você alterou. |
| May {teacher} show your work to the class? | {professor} pode mostrar seu trabalho à turma? |
| Yes, without my name | Sim, sem meu nome |
| Yes, with my name | Sim, com meu nome |
| No | Não |
| The class can still read a name that you typed into the network. | A turma ainda pode ler um nome que você digitou na rede. |
| You can change your answer at any time. | Você pode mudar sua resposta quando quiser. |
| I'm done | Terminei |
| Not done yet | Ainda não terminei |

**The list**

| English | Português |
|---|---|
| Homework ({n}) | Tarefas ({n}) |
| Due {date} · {n} started, {m} done | Prazo: {data} · {n} começaram, {m} terminaram |
| Copy the link for students | Copiar o link para os alunos |
| Hide names on this screen | Ocultar nomes nesta tela |
| All | Todas |
| Done | Terminadas |
| Not done | Não terminadas |
| Search names | Buscar nomes |
| Name | Nome |
| State | Situação |
| Last change | Última alteração |
| Nodes | Nós |
| Working | Trabalhando |
| longest without a change first | primeiro quem está há mais tempo sem alterar |
| Done {date}, {time} | Terminou em {data}, {hora} |
| Done {date}, {time}, changed since | Terminou em {data}, {hora}, e alterou depois |
| changed since | alterou depois |
| {n} days ago | há {n} dias |
| Not changed yet | Ainda sem alterações |
| See the copy | Ver a cópia |
| The list shows who has started. Your students type their names themselves, and UnBBayes doesn't check them. You always see a copy as it is now. | A lista mostra quem já começou. Os alunos digitam o próprio nome, e o UnBBayes não confere. Você sempre vê a cópia como está agora. |
| Nobody has started yet. Send the link to your students. | Ninguém começou ainda. Envie o link aos seus alunos. |
| {n} copies were deleted by their students. | {n} cópias foram excluídas pelos alunos. |
| Change the text or the end… | Mudar o texto ou o fim… |
| End the homework… | Encerrar a tarefa… |
| Delete this list… | Excluir esta lista… |
| Take off this list… | Tirar desta lista… |
| End "{title}" now? | Encerrar "{título}" agora? |
| Nobody can start it any more. The {n} copies stay with your students, and you can look at them until {date}. | Ninguém mais pode começá-la. As {n} cópias ficam com os alunos, e você pode vê-las até {data}. |
| End the homework | Encerrar a tarefa |
| Delete the list of "{title}"? | Excluir a lista de "{título}"? |
| The {n} names are deleted, and you can't see the copies any more. The students keep them, without an account for up to 30 days. | Os {n} nomes são excluídos, e você não vê mais as cópias. Os alunos ficam com elas, sem conta por até 30 dias. |
| Delete the list | Excluir a lista |
| Take {student} off this list? | Tirar {aluno} desta lista? |
| You can't see this copy any more. {student} keeps it, without an account for up to 30 days. | Você não vê mais esta cópia. {aluno} continua com ela, sem conta por até 30 dias. |
| Delete the copies nobody has changed… | Excluir as cópias que ninguém alterou… |
| {student} hasn't changed anything in this copy, so it is deleted at once. {student} can start again from the link. | {aluno} ainda não alterou nada nesta cópia, então ela será excluída agora. {aluno} pode começar de novo pelo link. |
| Take it off | Tirar |
| Delete the {n} copies nobody has changed? | Excluir as {n} cópias que ninguém alterou? |
| Nothing is lost with them, and their places are free again. Whoever started one can start again from the link. | Nada se perde com elas, e os lugares ficam livres de novo. Quem começou uma delas pode começar de novo pelo link. |
| Delete them | Excluir |
| All 100 places are taken, so nobody else can start. Copies nobody has changed can be deleted to make room. | Os 100 lugares estão ocupados, e ninguém mais pode começar. Para abrir espaço, você pode excluir as cópias que ninguém alterou. |

**Looking and showing**

| English | Português |
|---|---|
| {student} doesn't allow it any more, so it's no longer shown. | {aluno} não permite mais, então a cópia deixou de ser mostrada. |
| All copies | Todas as cópias |
| {i} of {n} | {i} de {n} |
| Show to the class | Mostrar à turma |
| Stop showing | Parar de mostrar |
| The class sees this copy now, without the name. Going to another copy doesn't change that. | A turma vê esta cópia agora, sem o nome. Passar para outra cópia não muda isso. |
| The class sees this copy now, with the name {student}. Going to another copy doesn't change that. | A turma vê esta cópia agora, com o nome {aluno}. Passar para outra cópia não muda isso. |
| The class sees another copy, not this one. | A turma vê outra cópia, não esta. |
| Student {n} · name hidden | Aluno {n} · nome oculto |
| Names are hidden on this screen while you show a copy without its name. | Os nomes ficam ocultos nesta tela enquanto você mostra uma cópia sem o nome. |
| {student} allows you to show this copy, without the name. | {aluno} permite que você mostre esta cópia, sem o nome. |
| {student} allows you to show this copy, with the name. | {aluno} permite que você mostre esta cópia, com o nome. |
| {student} hasn't said yet whether you may show it. | {aluno} ainda não disse se você pode mostrar. |
| Ask {student} | Perguntar a {aluno} |
| Asked. {student} sees the question in the copy. | Pergunta enviada. {aluno} a vê na cópia. |
| {student} doesn't want it shown. | {aluno} não quer que seja mostrada. |
| {teacher} is showing the work of a classmate, live. | {professor} está mostrando ao vivo o trabalho de um colega da turma. |
| {teacher} is showing {student}'s work, live. | {professor} está mostrando ao vivo o trabalho de {aluno}. |
| Look | Ver |
| You can look at it, but not change or copy it. | Você pode ver, mas não alterar nem copiar. |
| Back to my copy | Voltar à minha cópia |
| {teacher} has stopped showing it. | {professor} parou de mostrar. |
| {teacher} gives this network as homework, due {date}. | {professor} deu esta rede como tarefa, prazo: {data}. |
| Start the homework | Começar a tarefa |
| You can view this network, not change it. To try evidence, start the homework. {teacher} doesn't see a copy that you open yourself. | Você pode ver esta rede, mas não mudá-la. Para testar evidências, comece a tarefa. {professor} não vê uma cópia que você mesmo abrir. |
| Nodes of this copy can't be copied. | Os nós desta cópia não podem ser copiados. |
| This copy can't be printed. | Esta cópia não pode ser impressa. |
| Every utility is still 0. | Todas as utilidades ainda são 0. |
| You can look at this copy, not change it. | Você pode ver esta cópia, não alterá-la. |

The sentence for *People* in section 10: *{teacher} sees this copy until the homework's list is deleted.* · *{professor} vê esta cópia até a lista da tarefa ser excluída.* For *Hide names*: *Student {n}* · *Aluno {n}*.

- **{teacher} and {student}** are typed names. In Portuguese the sentences avoid an article before them, because it would need to know the person's gender.
- **Dates** follow the language of the browser.

The mockups are painted by `tools/design-mockups/web-homework/shoot.mjs` from the web client itself, with the repository's example `WetGrass.xml`. All names in them are invented.
