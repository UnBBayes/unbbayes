# Homework: a copy for each student, and one list for the teacher

**Status:** In review — **Issue:** [#3892](https://github.com/UnBBayes/unbbayes/issues/3892) — **After:** [#3888](https://github.com/UnBBayes/unbbayes/issues/3888) (class mode) and
[#1339](https://github.com/UnBBayes/unbbayes/issues/1339) (the gallery) — **Updated:** 2026-12-28 — **Owner:** Org · Product designer

**Context.** A teacher can share one network with a class, and with class mode only the teacher changes it. A copy link gives each student a network of their own, but the teacher never sees it again.
To see the work, the teacher needs a file or a link from every student.

**Goal.** One link gives a network as homework. Each student works in a copy of their own, the teacher sees all copies in one list, and can show one of them to the class.

**In short**

- **The teacher needs an account, the students don't.** A student types a first name or a nickname.
- **Homework is for people of 16 and older,** like accounts. The teacher reads it before giving, and the student before starting.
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
| 3. See all copies | Teacher | The tab *Homework* on the start page, then the list |
| 4. Say *I'm done* | Student | The strip above the copy |
| 5. Show one copy | Teacher | *Show to the class* on a copy |

## 2. Give a network as homework

![The dialog over the network: title, end, what to do, the name of the teacher, and Make the link](../assets/design/web-homework/light/01-give.png#only-light)
![The dialog over the network: title, end, what to do, the name of the teacher, and Make the link](../assets/design/web-homework/dark/01-give.png#only-dark)

- **What is given is the network as it is now,** without its evidence, like every copy. It is kept with the homework. Later changes to the network, or deleting it, change nothing for the students. So everybody starts from the same network, also somebody who starts a week later.
- **The students' age** stands in the first paragraph: *Your students must be at least 16.* A teacher with younger students can't use homework, but can still share a network with a link.
- **Title** starts as the network's name, up to 80 characters. **What to do** may stay empty, up to 1,000 characters, shown as plain text: an address in it isn't a link.
- **The teacher's name** starts as the display name. It is what students read, also those without an account, so the teacher sees and can change it here. This is the one place where a name of an owner is shown to people without an account.
- **Ends** starts at two weeks from today and can be at most 50 days after the day the homework was given, also when it is changed later. Later days can't be picked. A browser keeps its access for 90 days after its last use, and 50 days, 30 days for the list and 7 days for *Restore* are 87. So nobody who comes back after the end finds the copy gone. The homework ends at the end of that day in the teacher's time zone.
- **After _Make the link_** the dialog shows the link with *Copy*, and *See the copies*. The link can be copied again from the list. A share link can't, because it opens a network; this one only lets somebody start. The code stands after the `#`, as in share links, so that it isn't in the server's logs.
- **At most 40 nodes and 1,000,000 cells.** A copy without an account can have 50 nodes, so there is room for 10 more. The menu entry stays visible, and the dialog says why it can't go on.
- **Who can give it:** the owner, signed in. A guest gets the sign-in dialog. For everybody else the entry is off, with the reason of *Share*. A gallery model is given by opening a copy first; the copy keeps its source and licence, and so do the students' copies.
- **In _Share_** a line under the paragraph at the top leads here: *Should everybody work in a copy of their own?* with *Give as homework…*

## 3. Start, and work in the copy

![The page of the link: from whom and until when, the task, what the teacher sees, the field for the name, and Start](../assets/design/web-homework/light/02-start.png#only-light)
![The page of the link: from whom and until when, the task, what the teacher sees, the field for the name, and Start](../assets/design/web-homework/dark/02-start.png#only-dark)

- **What the teacher sees stands above the name field,** in normal text and not as a hint: the name, the copy while it is worked on, and the time of the last change.
- **The name** has 1 to 40 characters and is needed. The page asks for a first name or a nickname, never for a full name or an e-mail address. Two students may type the same name; the list then adds the time each one started.
- **Without an account** the copy is in this browser only. The page says so before the start, also that the next person at a shared computer can open it.
- **With an account** the copy is under *My networks* on every computer. The teacher still sees only the typed name. Somebody who started without an account and signs in later keeps the copy by the step that exists today (*Keep*), and it stays in the teacher's list.
  At a shared computer that window could take somebody else's copy. So for homework copies it shows the typed name beside the network's name, and only the copy that is open has its tick set.
- **Homework is for people of 16 and older,** the same age as accounts (D7, section 14). The page says so in normal text above the name field, and the teacher's dialog says it before the link is made. There is no box to tick, and nobody is asked for a date of birth: the server couldn't check either.
- **Opening the link makes nothing.** The copy is made by *Start*.

**When the link is opened again**

| Who | What the page shows |
|---|---|
| This browser or account has a copy | *This browser has Carla's copy.* with *Go on as Carla* and *I'm somebody else*, both with the same weight |
| Somebody is signed in, and the copy was made in this browser without an account | *This browser has Carla's copy, made without an account.* with *Move it to my account…*, which opens *Keep* for this copy, and *I'm somebody else*. The server doesn't open a guest's copy for an account |
| The homework has ended, no copy here | The sentence with the date, without a name field |
| The homework has ended, a copy here | The same sentence and *Go on as Carla* |
| 100 people have started | The sentence with *Ask Prof. Lima* |
| This browser has 5 copies of it (section 11) | The names to go on with, and *Sign in* for another one |
| The link is wrong, or the teacher's account is closed | The page *This link doesn't work* that exists |

![The copy of a student: the strip that names the teacher and the end, with I am done; the task in a panel at the right](../assets/design/web-homework/light/03-copy.png#only-light)
![The copy of a student: the strip that names the teacher and the end, with I am done; the task in a panel at the right](../assets/design/web-homework/dark/03-copy.png#only-dark)

- **A chip beside the network's name says *Prof. Lima sees this*,** as long as it is true: also after *I'm done*, after the end, and when another strip has the place below the bar. On a phone it is an eye, with the same words for a screen reader. A click opens a note beside it:
  *Prof. Lima sees this copy while you work on it, and when you last changed it.* with **What to do** and **I'm done…** So both can always be reached.
- **The strip has no ✕.** It comes after *the access has ended* in the order of [one strip at a time](web-sign-in-ux.md#3-guests-the-banner) and before the guest strip. On a homework copy the guest strip isn't needed until the end.
- **What to do** is a panel at the right that is open at the start. On a phone it is a button in the strip and opens as a sheet.
- **A homework copy doesn't count towards a guest's 3 networks,** and isn't deleted 7 days after the last edit while the homework runs. The browser's access to it lasts as long as the copy, also for somebody who comes back only after the end. For somebody with an account it counts towards the 200 networks an account can have.
- **Everything else is the editor as it is:** evidence, analyses, export, undo. The student can share the copy like any network of their own, with an account.
- **Offline or a lost connection:** as in every network today. The teacher sees what has reached the server.

**Taking the copy off a shared computer.** For somebody without an account, `File` has *Take this copy off this browser…* It asks first. After it nobody can open the copy in this browser, the student included; the teacher sees it until the list is deleted.

## 4. I'm done

![The question after I am done: you can still change your copy; may the teacher show your work to the class, with three choices of which none is chosen](../assets/design/web-homework/light/04-done.png#only-light)
![The question after I am done: you can still change your copy; may the teacher show your work to the class, with three choices of which none is chosen](../assets/design/web-homework/dark/04-done.png#only-dark)

- **It doesn't lock the copy.** A mistake that is found one minute later can be corrected without asking anybody. The teacher sees *Done 27 Jan, 14:20, changed since*.
- **It can be taken back:** *Change…* in the strip opens the same question, and *Not done yet* takes it back.
- **A name inside the network isn't hidden.** A student may have typed it into the name of a node or a state. Descriptions aren't sent to classmates. The question says so: *Without your name, the class can still read what you typed into the network.*
- **The question about showing has no choice made beforehand.** *I'm done* works without an answer; the teacher then reads that the student hasn't said yet.
- **Before _I'm done_ the teacher sees the copy too.** The start page says so. A list that hides unfinished work would hide exactly the students who need help.
- **After the end** the button is gone, and the copy can still be changed. The list says *changed since* also for a change after the end.

## 5. The list of copies

![The list for the teacher: name, state, last change and nodes of each copy, with Look; above it Copy the link, filters, Hide names and a search field](../assets/design/web-homework/light/05-list.png#only-light)
![The list for the teacher: name, state, last change and nodes of each copy, with Look; above it Copy the link, filters, Hide names and a search field](../assets/design/web-homework/dark/05-list.png#only-dark)

- **Where:** the tab *Homework* on the start page, only for somebody who has given one. Each row there is one homework with its numbers, and opens this list.
- **Sorted by name.** A click on a heading sorts by it. The list updates by itself while it is open, without moving rows under the pointer: a new row or order waits until the pointer has left the table.
- **_Hide names_** shows *Student 1, Student 2…* here and above a copy, for when the teacher's screen is on the wall. It stays on in this browser until it is switched off. The numbers follow the order of starting, not of the names.
- **The list shows who started, not who is missing.** It says so below the table: UnBBayes doesn't have the class list, and a typed name proves nothing. It isn't a tool for marks.
- **Menu ⋯:** *Change the text or the end…*, *End the homework…*, *Delete this list…*, which doesn't wait for the 30 days. In a row's menu: *Take off this list…*, for somebody who started twice or doesn't belong to the class.
- **While the homework runs, a copy that was never changed is deleted at once** when it is taken off, and its place is free again. *Never changed* means no edit and no evidence; the server checks it in the moment of the click. Nothing is lost, so there is no *Restore*, and its student can start again from the link.
  With an account too, because it is still the network that was given. After the end nobody can start again, so then such a copy keeps its date like the others, and *Delete the copies nobody has changed…* isn't in the menu.
- **When somebody fills the list on purpose:** *Delete the copies nobody has changed…* in the menu ⋯ frees all those places in one step. If changed copies fill it, the teacher ends the homework and gives the network again, with a new link. When all places are taken, a line above the table says so.
- **States:** no copies yet · loading (three grey rows) · failed (*Try again*) · copies that students deleted, as one line with their number and without names.

## 6. Look at a copy

![A copy as the teacher sees it: the name of the student, 3 of 38 with arrows, View only, and the strip while the class sees it](../assets/design/web-homework/light/06-look.png#only-light)
![A copy as the teacher sees it: the name of the student, 3 of 38 with arrows, View only, and the strip while the class sees it](../assets/design/web-homework/dark/06-look.png#only-dark)

- **The strip has _Show to the class_** when the student has said yes: *Carla allows you to show this copy, without the name.* The other lines are in [section 7](#7-show-a-copy-to-the-class).
- **Only for looking,** live, with the student's evidence. It is the view that exists for people who may only look, so also the analyses that change nothing. **There is no *Open a copy* and no export,** and the server refuses both. A copy of the teacher's own would stay when the student deletes the work, and could be shown although
  the student said *No*. The line in the panel *Evidence* is *You can look at this copy, not change it.*
- **`‹ 3 of 38 ›`** goes through the list as it is filtered and sorted. *All copies* goes back to it.
- **Why the teacher can't change it:** the work stays the student's, and nobody has to ask who changed what. To explain something, the teacher uses a network of their own with class mode.
- **If the teacher should have the work,** the student sends the file from *Export…* or, with an account, shares the copy. Then the student has given it, and the rules of *Share* hold.
- **Earlier versions** aren't shown to the teacher: only people who may edit can read them ([#3885](https://github.com/UnBBayes/unbbayes/issues/3885)).

## 7. Show a copy to the class

![What the other students see: the copy of a classmate, only for looking, with Back to my copy](../assets/design/web-homework/light/07-class.png#only-light)
![What the other students see: the copy of a classmate, only for looking, with Back to my copy](../assets/design/web-homework/dark/07-class.png#only-dark)

1. *Show to the class* is there when the student has said yes. Otherwise the strip says why not, and *Ask Carla* puts the question into Carla's copy. Asking works once a day for each copy, and not after a *No*.
2. Everybody who has started this homework gets a strip in their own copy with *Look*. Nobody's screen changes by itself.
3. They see the copy live, in the same tab, only for looking. A student who hasn't finished finds *I'm done…* in the note of the chip, because this strip takes the place of the other one. *Back to my copy*, *Stop showing* or the end of the homework ends it.
4. The student whose copy it is reads all the time that it is shown, with *Stop it*, which counts at once. So does changing the answer to *No*.

The rules for it:

- **One copy at a time** for each homework.
- **Without the name** nobody else gets it, also not in what the server sends (section 10). The teacher sees it as always.
- **Classmates can't copy or export it,** because the student agreed to showing and not to giving it away. The server refuses it too. That is a promise about UnBBayes, not about every browser: to draw the network, the browser has to receive it, so somebody with technical knowledge can save what was sent.
  UnBBayes can't prevent that, and no photo of the screen either. The same is true for the teacher.
- **A teacher who shows the own screen on the wall** shows whatever is on it. No program can ask the student then. The tutorial says: ask first, and use *Hide names*.

All lines above the canvas, for each person:

![The strips of the student, of the classmates and of the teacher](../assets/design/web-homework/light/11-strips.png#only-light)
![The strips of the student, of the classmates and of the teacher](../assets/design/web-homework/dark/11-strips.png#only-dark)

## 8. On a phone

| Start (Portuguese) | The copy | The list |
|---|---|---|
| ![The start page on a phone](../assets/design/web-homework/light/08-phone-start.png#only-light)![The start page on a phone](../assets/design/web-homework/dark/08-phone-start.png#only-dark) | ![The copy on a phone, with What to do and I am done in the strip](../assets/design/web-homework/light/09-phone-copy.png#only-light)![The copy on a phone, with What to do and I am done in the strip](../assets/design/web-homework/dark/09-phone-copy.png#only-dark) | ![The list on a phone, one block for each copy](../assets/design/web-homework/light/10-phone-list.png#only-light)![The list on a phone, one block for each copy](../assets/design/web-homework/dark/10-phone-list.png#only-dark) |

Dialogs are full sheets, as elsewhere. In the list the number of nodes is left out. Above a copy, the arrows stay in the bar and *All copies* goes into the menu ⋯.

## 9. How long things stay

| What happens | The student's copy | The teacher's list |
|---|---|---|
| The homework ends | Stays and can be changed | Stays for 30 days, then it is deleted with all names |
| 30 days after the end, student with an account | An ordinary network; the strip is gone | Deleted |
| 30 days after the end, without an account | Deleted, as the strip has said since the end. *Export…* or *Sign in to keep it* prevents the loss | Deleted |
| The student deletes the copy | Deleted, with *Restore* for 7 days as today | The row goes at once; one more in *copies were deleted*. After *Restore* it comes back, if the list still exists |
| The student deletes the account | Deleted, as today | The same, without a way back |
| The student hands the copy to somebody else ([#3825](https://github.com/UnBBayes/unbbayes/issues/3825)) | Belongs to the new owner, without the tie | The row goes |
| **The tie ends:** the teacher takes a copy off the list, deletes the list, or deletes the account | Stays. Without an account it is deleted **30 days after that day**, or on the date it already had, and the strip names the date | The row or the list goes at once; without the account nobody can start any more |
| While the homework runs, the teacher takes off a copy that was **never changed** | Deleted at once, without *Restore*. An open tab says so and leads back to the start page. If that tab still has changes that the server doesn't know, it says that instead, and keeps them for *Export…* | The row goes, and its place is free |
| The operator blocks the teacher ([#3876](https://github.com/UnBBayes/unbbayes/issues/3876)) | As when the tie ends, once the block is final. Until then it stays | Nobody can open it or start |

**The 30 days always count from the day the tie ends or the homework's end,** never from the last edit. Otherwise a copy that wasn't touched for a week would be gone within the hour. If the copy already has a date, because the homework has ended, that date stays: so a browser's access always lasts longer than the copy. The strip then says:
*Prof. Lima doesn't see this copy any more. Without an account, it is deleted on 28 Feb 2027. Export it, or sign in to keep it.* With an account the chip just goes away.

*Deleted* means that nobody can open it. As with every network, the server keeps it for 7 more days for *Restore*. Only a copy that was never changed, and is taken off while the homework runs, is gone at once.

*Delete account* names running homework, as it names shared networks. Handing networks over (#3825) doesn't hand over homework in the first version. *Download my data* has the teacher's homework with title and task, without the students' names, and a student's copies with the name the student typed.

## 10. Who may do what

The server decides this in the one place that decides it today (`Authorizer`). The page only shows it.

| | Own copy | Another student's copy | The list and the names |
|---|---|---|---|
| Student | Everything | Nothing, unless its student shares it. Look, while it is shown | Nothing |
| Teacher | — | Look and use the analyses, until the list is deleted. No copy, no export, no earlier versions | Everything |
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
| Copies in all the homework of an account | 300 | The start page then says that there is no room. If changed copies fill three lists, places come back only when those copies are gone, at most 37 days after their list was deleted. Until then only the server's operator can help |
| Homework copies for each browser without an account | 5 | Several students at one computer |
| Nodes of the network that is given | 40 | Section 2 |
| Nodes and cells of a copy | As for a guest or an account today | |

**A class behind one address fits** in the limits of today, by their numbers: 60 new networks in a row and 60 open editors for each address. One tab has one open network, also when it looks at a classmate's copy.

**What gets tight first has to be measured.** The public copy takes 3,000 networks in all (`deploy/cloudrun/service.yaml`), and another server 200 unless its operator changes that. The public copy also has 180 open editors in all and 400 MB of storage. Four classes of 45 at the same time would take every editor.
So part 0 measures networks, editors and storage with small copies, on a local server, and gives homework a share of each, so that it can't push out everybody else. The numbers above may change with that.

## 12. Privacy

Students can be 16 or 17 years old, so the design collects as little as it can: a nickname, times and the copy. No e-mail address, no account, no marks, no log of what a student did when.

The privacy notice has to say, in words that Rommel approves:

1. Whoever gives homework sees the typed name, the copy and the time of its last change. UnBBayes gives them no way to copy or export it, but can't prevent that somebody saves what their browser shows.
2. Classmates see a copy only if its student allows it, and can be shown the name only if that is allowed too. The same holds for them: no way to copy or export it, and no promise about what a browser can save.
3. Homework, names and copies made without an account are deleted 30 days after the end.
4. The teacher or the school decides whether their students may use it, and tells them or their parents what their rules ask for.
5. Everybody who has the link can read the teacher's name and the task, without an account.
6. What is deleted can still be restored for 7 days, so *deleted* means gone for good a week later.
7. Homework is for people of 16 and older, like accounts. The notice says today that younger people can use the editor as guests; that stays true, but not for homework, and the sentence has to say so.

**The terms of use need two changes.** They say that everybody who can open a network can also copy and export it: that isn't so for a homework copy, neither for the teacher nor for the class. And they have to name the age for homework, for the teacher who gives it and for the student.

**Homework is off until the operator turns it on:** `unbbayes.web.homework.enabled`, by default `false`, because part 1 is built before these words are approved. The public copy turns it on only together with the words that Rommel approved.

- **While it is off,** nothing of it can be seen or answered: no *Give as homework…*, no line in *Share*, no tab, and `/h` shows *This link doesn't work*. The server answers as for something that doesn't exist.
- **If it is turned off again** while homework runs, students can still open and export their copies, the teacher sees nothing any more, and everything is still deleted on its date.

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
- **D2. The teacher only looks,** without a copy or an export. Section 6. The alternative, *Open a copy* for the teacher, is handy for trying something out, but then the start page would have to say that the teacher can keep the work.
- **D3. _I'm done_ doesn't lock.** Section 4. The alternative, handing in a frozen copy, needs a way to take it back and a rule for late work.
- **D4. The student decides about showing,** and nothing is chosen beforehand. The alternative, that the teacher decides, is faster in class, but a student can't know who sees the work.
- **D5. 30 days after the end.** Long enough to talk about the work in class, short enough for the names of students. The alternatives are 7 days, or until the teacher deletes it.
- **D6. The homework keeps its own start network.** The alternative, a copy of the network as it is at each start, gives students different tasks without telling anybody.

- **D7. Homework is for people of 16 and older,** the same age as accounts, although it needs none. It is made for students at a university. The price: a teacher with younger students can't use it. Opening it for them is a new decision, with the rules for children's data looked up first.

[Rommel decided](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8166978299) D1, D4, D5, D7, the points of section 12 and the changes in the terms on 2026-12-28. The exact words of the notice and the terms, in English and Portuguese, still go to Rommel.

## 15. Accessibility

- The strips and dialogs follow the rules of the [sign-in screens](web-sign-in-ux.md#accessibility). A strip that appears while somebody works (*is showing your work*, *would like to show*) is `role="status"`.
- *Done* is a word with a check mark, never only a colour. The table has real headings; on a phone each block is read as name, state, time and *Look at Carla's copy*.
- The arrows have names (*Previous copy*, *Next copy* · *Cópia anterior*, *Próxima cópia*) and work with the keyboard. After a step the focus stays on the arrow, and the new name is read out.
- On the start page the focus begins at the heading, so that a screen reader reads what the teacher sees before the field. Enter in the field starts.

## 16. Plan

| Part | Builds | Done when |
|---|---|---|
| 0 | Measure copies on a local server, never on the public copy; the share for homework | The Uber TL has seen the results before part 1 starts. `docs/developer/web-limits.md` has the limits and how they were measured |
| 1 | The switch, off by default; give, the start page, the copy with its strip and panel, *I'm done*, the list, looking at a copy; what is deleted when | Server tests for student, other student, teacher and nobody, for each row of section 10. No answer to the teacher has the student's account name, provider or ID. 40 browsers behind one address start and work. The deleting of section 9 is tested with a clock, also a copy that was never changed before and after the end, and a tab with changes that the server doesn't know. While the switch is off, a test finds no answer of homework anywhere. The teacher gets no export and no copy |
| 2 | Showing a copy, with asking and stopping | A student's *No* and *Stop it* count at once for everybody who looks. The typed name isn't in any answer to classmates when it isn't allowed, and nothing about the account ever is. One test goes through every way to the data with the right of a classmate: the open connection, each question, export, copy and earlier versions |
| 3 | The tutorial in English and Portuguese ([#3611](https://github.com/UnBBayes/unbbayes/issues/3611) or its own), the privacy notice and the terms | The five steps work as written, by somebody who didn't build them. The sentence about the age is checked against the official rules, and Rommel has approved the words |

Parts 1 and 2 have pictures of every screen here, light and dark, English and Portuguese, at 1280 and 375 px. Part 1 can be used without part 2: its question then doesn't have the part about showing.

## 17. The words

**Giving homework**

| English | Português |
|---|---|
| Give as homework… | Dar como tarefa… |
| Should everybody work in a copy of their own? | Cada pessoa deve trabalhar na própria cópia? |
| Give "{network}" as homework | Dar "{rede}" como tarefa |
| Everybody who starts from the link gets a copy of their own, and you see all copies. If you change your network later, theirs stay as they are. | Quem começar pelo link recebe uma cópia própria, e você vê todas as cópias. Se você mudar sua rede depois, as deles ficam como estão. |
| Your students must be at least 16. | Seus alunos precisam ter pelo menos 16 anos. |
| Title | Título |
| What to do | O que fazer |
| Your name, as your students know you | Seu nome, como seus alunos conhecem você |
| Ends | Termina em |
| Make the link | Criar o link |
| Send this link to your students. You find it again in the list of copies. | Envie este link aos seus alunos. Você o encontra de novo na lista de cópias. |
| See the copies | Ver as cópias |
| This network has {n} nodes. Homework can have 40 at most, so that everybody can add to it without an account. | Esta rede tem {n} nós. Uma tarefa pode ter no máximo 40, para que todos possam acrescentar nós sem conta. |
| You have 10 lists of homework, the most you can have. Delete one first. | Você tem 10 listas de tarefas, o máximo possível. Exclua uma delas antes. |

**The start page**

| English | Português |
|---|---|
| Homework from {teacher}, until {date} | Tarefa de {professor}, até {data} |
| {teacher} sees the name you type here, your copy while you work on it, and when you last changed it. Your classmates see your work only if you allow it. | {professor} vê o nome que você digitar aqui, sua cópia enquanto você trabalha nela e quando você a alterou pela última vez. Seus colegas só veem seu trabalho se você permitir. |
| You must be at least 16 to do homework here. | É preciso ter pelo menos 16 anos para fazer tarefas aqui. |
| Your first name or a nickname that {teacher} knows | Seu primeiro nome ou um apelido que {professor} conheça |
| Start | Começar |
| You don't need an account. Your copy is then only in this browser. On a shared computer, the next person can open it. To go on at another computer, sign in first. | Você não precisa de uma conta. Sua cópia fica então só neste navegador. Em um computador compartilhado, a próxima pessoa pode abri-la. Para continuar em outro computador, entre na sua conta antes. |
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

**The copy**

| English | Português |
|---|---|
| Homework for {teacher}, until {date}. {teacher} sees this copy. | Tarefa para {professor}, até {data}. {professor} vê esta cópia. |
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
| Without your name, the class can still read what you typed into the network. | Mesmo sem seu nome, a turma pode ler o que você escreveu na rede. |
| You can change this at any time. | Você pode mudar isto quando quiser. |
| I'm done | Terminei |
| Not done yet | Ainda não terminei |

**The list**

| English | Português |
|---|---|
| Homework ({n}) | Tarefas ({n}) |
| until {date} · {n} started, {m} done | até {data} · {n} começaram, {m} terminaram |
| Copy the link | Copiar o link |
| Hide names | Ocultar nomes |
| All | Todas |
| Done | Terminadas |
| Not done | Não terminadas |
| Search names | Buscar nomes |
| Name | Nome |
| State | Situação |
| Last change | Última alteração |
| Nodes | Nós |
| Working | Trabalhando |
| Done {date}, {time} | Terminou em {data}, {hora} |
| Done {date}, {time}, changed since | Terminou em {data}, {hora}, e alterou depois |
| Not changed yet | Ainda sem alterações |
| Look | Ver |
| The list shows who has started. Your students type their names themselves, and UnBBayes doesn't check them. | A lista mostra quem já começou. Os alunos digitam o próprio nome, e o UnBBayes não confere. |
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
| The class can see this copy now, without a name. | A turma pode ver esta cópia agora, sem nome. |
| The class can see this copy now, with the name {student}. | A turma pode ver esta cópia agora, com o nome {aluno}. |
| {student} allows you to show this copy, without the name. | {aluno} permite que você mostre esta cópia, sem o nome. |
| {student} allows you to show this copy, with the name. | {aluno} permite que você mostre esta cópia, com o nome. |
| {student} hasn't said yet whether you may show it. | {aluno} ainda não disse se você pode mostrar. |
| Ask {student} | Perguntar a {aluno} |
| Asked. {student} sees the question in the copy. | Pergunta enviada. {aluno} a vê na cópia. |
| {student} doesn't want it shown. | {aluno} não quer que seja mostrada. |
| {teacher} is showing the work of a classmate. | {professor} está mostrando o trabalho de um colega da turma. |
| {teacher} is showing {student}'s work. | {professor} está mostrando o trabalho de {aluno}. |
| Look | Ver |
| You can look at it, but not change or copy it. | Você pode ver, mas não alterar nem copiar. |
| Back to my copy | Voltar à minha cópia |
| {teacher} has stopped showing it. | {professor} parou de mostrar. |
| You can look at this copy, not change it. | Você pode ver esta cópia, não alterá-la. |

The sentence for *People* in section 10: *{teacher} sees this copy until the homework's list is deleted.* · *{professor} vê esta cópia até a lista da tarefa ser excluída.* For *Hide names*: *Student {n}* · *Aluno {n}*.

- **{teacher} and {student}** are typed names. In Portuguese the sentences avoid an article before them, because it would need to know the person's gender.
- **Dates** follow the language of the browser.

The mockups are painted by `tools/design-mockups/web-homework/shoot.mjs` from the web client itself, with the repository's example `WetGrass.xml`. All names in them are invented.
