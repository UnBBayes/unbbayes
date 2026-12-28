# Homework: a copy for each student, and one list for the teacher

**Status:** In review — **Issue:** [#3892](https://github.com/UnBBayes/unbbayes/issues/3892) — **After:** [#3888](https://github.com/UnBBayes/unbbayes/issues/3888) (class mode) and
[#1339](https://github.com/UnBBayes/unbbayes/issues/1339) (the gallery) — **Updated:** 2026-12-28 — **Owner:** Org · Product designer

**Context.** A teacher can share one network with a class, and with class mode only the teacher changes it. A copy link gives each student a network of their own, but the teacher never sees it again.
To see the work, the teacher needs a file or a link from every student.

**Goal.** One link gives a network as homework. Each student works in a copy of their own, the teacher sees all copies in one list, and can show one of them to the class.

**In short**

- **The teacher needs an account, the students don't.** A student types a first name or a nickname.
- **Before starting, the student reads what the teacher will see.** The same is said above the copy all the time.
- **The teacher looks and never changes a copy.** The copy belongs to the student.
- **_I'm done_ is a message, not a lock.** The student can go on, and the teacher sees that.
- **A copy is shown to the class only if its student allows it,** with or without the name. Nothing is chosen beforehand.
- **30 days after the end the list is deleted,** with the names in it.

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
| 2. Start, and work in the own copy | Student | The link `/h/<code>`, then the editor |
| 3. See all copies | Teacher | The tab *Homework* on the start page, then the list |
| 4. Say *I'm done* | Student | The strip above the copy |
| 5. Show one copy | Teacher | *Show to the class* on a copy |

## 2. Give a network as homework

![The dialog over the network: title, end, what to do, the name of the teacher, and Make the link](../assets/design/web-homework/light/01-give.png#only-light)
![The dialog over the network: title, end, what to do, the name of the teacher, and Make the link](../assets/design/web-homework/dark/01-give.png#only-dark)

- **What is given is the network as it is now,** without its evidence, like every copy. It is kept with the homework. Later changes to the network, or deleting it, change nothing for the students. So everybody starts from the same network, also somebody who starts a week later.
- **Title** starts as the network's name, up to 80 characters. **What to do** may stay empty, up to 1,000 characters, shown as plain text: an address in it isn't a link.
- **The teacher's name** starts as the display name. It is what students read, also those without an account, so the teacher sees and can change it here. This is the one place where a name of an owner is shown to people without an account.
- **Ends** starts at two weeks from today and can be up to 90 days away, because a browser keeps its access for 90 days after it was last used. The homework ends at the end of that day in the teacher's time zone.
- **After _Make the link_** the dialog shows the link with *Copy*, and *See the copies*. The link can be copied again from the list. A share link can't, because it opens a network; this one only lets somebody start.
- **At most 50 nodes and 1,000,000 cells,** the limits of a guest, so that everybody can work without an account. The menu entry stays visible, and the dialog says why it can't go on.
- **Who can give it:** the owner, signed in. A guest gets the sign-in dialog. For everybody else the entry is off, with the reason of *Share*. A gallery model is given by opening a copy first; the copy keeps its source and licence, and so do the students' copies.
- **In _Share_** a line under the paragraph at the top leads here: *Should everybody work in a copy of their own?* with *Give as homework…*

## 3. Start, and work in the copy

![The page of the link: from whom and until when, the task, what the teacher sees, the field for the name, and Start](../assets/design/web-homework/light/02-start.png#only-light)
![The page of the link: from whom and until when, the task, what the teacher sees, the field for the name, and Start](../assets/design/web-homework/dark/02-start.png#only-dark)

- **What the teacher sees stands above the name field,** in normal text and not as a hint: the name, the copy while it is worked on, and the time of the last change.
- **The name** has 1 to 40 characters and is needed. The page asks for a first name or a nickname, never for a full name or an e-mail address. Two students may type the same name; the list then adds the time each one started.
- **Without an account** the copy is in this browser only. The page says so before the start, also that the next person at a shared computer can open it.
- **With an account** the copy is under *My networks* on every computer. The teacher still sees only the typed name. Somebody who started without an account and signs in later keeps the copy by the step that exists today (*Keep*), and it stays in the teacher's list.
- **Opening the link makes nothing.** The copy is made by *Start*.

**When the link is opened again**

| Who | What the page shows |
|---|---|
| This browser or account has a copy | *This browser has Carla's copy.* with *Go on as Carla* and *I'm somebody else*, both with the same weight |
| The homework has ended, no copy here | The sentence with the date, without a name field |
| The homework has ended, a copy here | The same sentence and *Go on as Carla* |
| 100 people have started | The sentence with *Ask Prof. Lima* |
| This browser has 5 copies of it (section 11) | The names to go on with, and *Sign in* for another one |
| The link is wrong, or the teacher's account is closed | The page *This link doesn't work* that exists |

![The copy of a student: the strip that names the teacher and the end, with I am done; the task in a panel at the right](../assets/design/web-homework/light/03-copy.png#only-light)
![The copy of a student: the strip that names the teacher and the end, with I am done; the task in a panel at the right](../assets/design/web-homework/dark/03-copy.png#only-dark)

- **The strip has no ✕.** It is what tells the student, all the time, that somebody else sees the copy. It comes after *the access has ended* in the order of [one strip at a time](web-sign-in-ux.md#3-guests-the-banner) and before the guest strip. On a homework copy the guest strip isn't needed until the end.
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
- **Menu ⋯:** *Change the text or the end…*, *End the homework…*. In a row's menu: *Take off this list…*, for somebody who started twice or doesn't belong to the class.
- **States:** no copies yet · loading (three grey rows) · failed (*Try again*) · copies that students deleted, as one line with their number and without names.

## 6. Look at a copy

![A copy as the teacher sees it: the name of the student, 3 of 38 with arrows, View only, and the strip while the class sees it](../assets/design/web-homework/light/06-look.png#only-light)
![A copy as the teacher sees it: the name of the student, 3 of 38 with arrows, View only, and the strip while the class sees it](../assets/design/web-homework/dark/06-look.png#only-dark)

- **Only for looking,** live, with the student's evidence. It is the view that exists for people who may only look, so also the analyses that change nothing, and *Open a copy* to try something out.
- **`‹ 3 of 38 ›`** goes through the list as it is filtered and sorted. *All copies* goes back to it.
- **Why the teacher can't change it:** the work stays the student's, and nobody has to ask who changed what. To explain something, the teacher opens a copy or uses the shared network with class mode.
- **Earlier versions** aren't shown to the teacher: only people who may edit can read them ([#3885](https://github.com/UnBBayes/unbbayes/issues/3885)).

## 7. Show a copy to the class

![What the other students see: the copy of a classmate, only for looking, with Back to my copy](../assets/design/web-homework/light/07-class.png#only-light)
![What the other students see: the copy of a classmate, only for looking, with Back to my copy](../assets/design/web-homework/dark/07-class.png#only-dark)

1. *Show to the class* is on when the student has said yes. Otherwise the strip says why not, and *Ask Carla* puts the question into Carla's copy. Asking works once a day for each copy, and not after a *No*.
2. Everybody who has started this homework gets a strip in their own copy with *Look*. Nobody's screen changes by itself.
3. They see the copy live, in the same tab, only for looking. *Back to my copy*, *Stop showing* or the end of the homework ends it.
4. The student whose copy it is reads all the time that it is shown, with *Stop it*, which counts at once. So does changing the answer to *No*.

The rules for it:

- **One copy at a time** for each homework.
- **Without the name** nobody else gets it, also not in what the server sends. The teacher sees it as always.
- **Classmates can't copy or export it,** because the student agreed to showing and not to giving it away. The server refuses it too. A photo of the screen can't be prevented.
- **A teacher who shows the own screen on the wall** shows whatever is on it. No program can ask the student then. The tutorial says: ask first, and use *Hide names*.

All lines above the canvas, for each person:

![The eleven strips of the student, of the classmates and of the teacher](../assets/design/web-homework/light/11-strips.png#only-light)
![The eleven strips of the student, of the classmates and of the teacher](../assets/design/web-homework/dark/11-strips.png#only-dark)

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
| 30 days after the end, without an account | Deleted, as the strip has said since the end. *Sign in to keep it* prevents it | Deleted |
| The student deletes the copy, or the account | Deleted, with *Restore* for 7 days as today | The row goes at once; one more in *copies were deleted* |
| The teacher takes a copy off the list | Stays | The row goes at once |
| The teacher deletes the account | Stays; without an account for 7 days after the last edit, as today | Deleted at once; nobody can start any more |
| The operator blocks the teacher ([#3876](https://github.com/UnBBayes/unbbayes/issues/3876)) | Stays | Nobody can open it or start |

*Delete account* names running homework, as it names shared networks. Handing networks over ([#3825](https://github.com/UnBBayes/unbbayes/issues/3825)) doesn't hand over homework in the first version.

## 10. Who may do what

The server decides this in the one place that decides it today (`Authorizer`). The page only shows it.

| | Own copy | Another student's copy | The list and the names |
|---|---|---|---|
| Student | Everything | Nothing; look, while it is shown | Nothing |
| Teacher | — | Look and open a copy, until the list is deleted | Everything |
| Somebody with the link who hasn't started | — | Nothing, also while one is shown | Nothing |
| Anybody else | — | Nothing | Nothing |

- The answers for *not allowed* and *doesn't exist* are the same.
- A copy starts with class mode off. If the student switches it on, the teacher can still look.
- The teacher isn't a member of the copy: *People* in *Share* says *Prof. Lima sees this copy until the homework's list is deleted*, without *Remove*.

## 11. Limits

| Limit | Value | Why |
|---|---|---|
| Copies for each homework | 100 | Two or three classes; a link that gets around can't fill the server |
| Homework that runs, for each account | 5 | |
| Homework copies for each browser without an account | 5 | Several students at one computer |
| Nodes and cells of a copy | As for a guest or an account today | |

**A class behind one address fits** in the limits of today, by their numbers: 60 new networks in a row and 60 open editors for each address. One tab has one open network, also when it looks at a classmate's copy.

**The server as a whole doesn't have room yet.** It takes 200 networks in all (`unbbayes.web.limits.networks`), and deleted ones count for 7 days. One class of 40 is a fifth of that, and a single homework could take half. So the first part of the work is to measure how many small copies the server
carries, and to give homework a share of its own, so that it can't push out everybody else. The numbers above may change with that.

## 12. Privacy

Students can be under 18, so the design collects as little as it can: a nickname, times and the copy. No e-mail address, no account, no marks, no log of what a student did when.

The privacy notice has to say, in words that Rommel approves:

1. Whoever gives homework sees the typed name, the copy and the time of its last change.
2. Classmates see a copy only if its student allows it, and can be shown the name only if that is allowed too.
3. Homework, names and copies made without an account are deleted 30 days after the end.
4. The teacher or the school decides whether their students may use it, and tells them or their parents what their rules ask for.

Homework goes live only together with these words.

## 13. What comes after it

Three wishes are related and aren't part of this. Each gets an issue of its own, in this order:

| Order | Wish | Why here |
|---|---|---|
| 1 | One student edits the teacher's network while the others watch | The smallest: class mode with one more person who may edit. Needs a student with an account, or a turn that is given to a browser |
| 2 | Students see where the teacher is looking | New, but only from one to many, and nothing is stored |
| 3 | Evidence that only the student sees | The largest: beliefs for each viewer on the server. Homework already covers a part, since each student has a copy to try things in |

Also not in the first version: comments on a copy, marks, a class list, giving the same homework to a second class as a new list (give the network again), and an own link to come back without an account.

## 14. Decisions

- **D1. No account for students.** Many are too young for one, or their school doesn't allow it. The price: without an account, a copy can't be opened at another computer, and a lost browser means a new start.
- **D2. The teacher only looks.** Section 6.
- **D3. _I'm done_ doesn't lock.** Section 4. The alternative, handing in a frozen copy, needs a way to take it back and a rule for late work.
- **D4. The student decides about showing,** and nothing is chosen beforehand. The alternative, that the teacher decides, is faster in class, but a student can't know who sees the work.
- **D5. 30 days after the end.** Long enough to talk about the work in class, short enough for names of minors. The alternatives are 7 days, or until the teacher deletes it.
- **D6. The homework keeps its own start network.** The alternative, a copy of the network as it is at each start, gives students different tasks without telling anybody.

D1, D4 and D5 and the points of section 12 are for Rommel to confirm.

## 15. Accessibility

- The strips and dialogs follow the rules of the [sign-in screens](web-sign-in-ux.md#accessibility). A strip that appears while somebody works (*is showing your work*, *would like to show*) is `role="status"`.
- *Done* is a word with a check mark, never only a colour. The table has real headings; on a phone each block is read as name, state, time and *Look at Carla's copy*.
- The arrows have names (*Previous copy*, *Next copy* · *Cópia anterior*, *Próxima cópia*) and work with the keyboard. After a step the focus stays on the arrow, and the new name is read out.
- On the start page the focus begins at the heading, so that a screen reader reads what the teacher sees before the field. Enter in the field starts.

## 16. Plan

| Part | Builds | Done when |
|---|---|---|
| 0 | Measure copies on the server; the share for homework | The number is in `docs/developer/web-limits.md`, with how it was measured |
| 1 | Give, the start page, the copy with its strip and panel, *I'm done*, the list, looking at a copy; what is deleted when | Server tests for student, other student, teacher and nobody, for each row of section 10. 40 browsers behind one address start and work. The deleting of section 9 is tested with a clock |
| 2 | Showing a copy, with asking and stopping | A student's *No* and *Stop it* count at once for everybody who looks. The name isn't in any answer to classmates when it isn't allowed |
| 3 | The tutorial in English and Portuguese ([#3611](https://github.com/UnBBayes/unbbayes/issues/3611) or its own), the privacy notice | The five steps work as written, by somebody who didn't build them |

Parts 1 and 2 have pictures of every screen here, light and dark, English and Portuguese, at 1280 and 375 px. Part 1 can be used without part 2: its question then doesn't have the part about showing.

## 17. The words

**Giving homework**

| English | Português |
|---|---|
| Give as homework… | Dar como tarefa… |
| Should everybody work in a copy of their own? | Cada pessoa deve trabalhar na própria cópia? |
| Give "{network}" as homework | Dar "{rede}" como tarefa |
| Everybody who opens the link gets a copy of their own, and you see all copies. If you change your network later, theirs stay as they are. | Quem abrir o link recebe uma cópia própria, e você vê todas as cópias. Se você mudar sua rede depois, as deles ficam como estão. |
| Title | Título |
| What to do | O que fazer |
| Your name, as your students know you | Seu nome, como seus alunos conhecem você |
| Ends | Termina em |
| Make the link | Criar o link |
| Send this link to your students. You find it again in the list of copies. | Envie este link aos seus alunos. Você o encontra de novo na lista de cópias. |
| See the copies | Ver as cópias |
| This network has {n} nodes. Homework can have 50 at most, so that everybody can work on it without an account. | Esta rede tem {n} nós. Uma tarefa pode ter no máximo 50, para que todos possam trabalhar nela sem conta. |
| Homework is running for 5 of your networks, the most you can have. End one first. | Você tem 5 tarefas em andamento, o máximo possível. Encerre uma delas antes. |

**The start page**

| English | Português |
|---|---|
| Homework from {teacher}, until {date} | Tarefa de {professor}, até {data} |
| {teacher} sees the name you type here, your copy while you work on it, and when you last changed it. Your classmates see your work only if you allow it. | {professor} vê o nome que você digitar aqui, sua cópia enquanto você trabalha nela e quando você a alterou pela última vez. Seus colegas só veem seu trabalho se você permitir. |
| Your first name or a nickname that {teacher} knows | Seu primeiro nome ou um apelido que {professor} conheça |
| Start | Começar |
| You don't need an account. Your copy is then only in this browser. On a shared computer, the next person can open it. To go on at another computer, sign in first. | Você não precisa de uma conta. Sua cópia fica então só neste navegador. Em um computador compartilhado, a próxima pessoa pode abri-la. Para continuar em outro computador, entre na sua conta antes. |
| You're signed in, so you can go on at any computer. {teacher} sees only the name you type here, not your account. | Você entrou na sua conta, então pode continuar em qualquer computador. {professor} vê só o nome que você digitar aqui, não sua conta. |
| This browser has {student}'s copy. | Este navegador tem a cópia de {aluno}. |
| Go on as {student} | Continuar como {aluno} |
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
| This homework ended on {date}. Without an account, your copy is deleted on {date2}. | Esta tarefa terminou em {data}. Sem conta, sua cópia será excluída em {data2}. |
| Sign in to keep it | Entrar para mantê-la |
| Take this copy off this browser… | Tirar esta cópia deste navegador… |
| Take this copy off this browser? | Tirar esta cópia deste navegador? |
| Nobody can open it here any more, not even you. {teacher} still sees it, until {date}. To keep it, export it first. | Ninguém mais poderá abri-la aqui, nem você. {professor} continua a vê-la, até {data}. Para guardá-la, exporte-a antes. |
| Take it off | Tirar |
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
| Take off this list… | Tirar desta lista… |
| End "{title}" now? | Encerrar "{título}" agora? |
| Nobody can start it any more. The {n} copies stay with your students, and you can look at them until {date}. | Ninguém mais pode começá-la. As {n} cópias ficam com os alunos, e você pode vê-las até {data}. |
| End the homework | Encerrar a tarefa |
| Take {student} off this list? | Tirar {aluno} desta lista? |
| You can't see this copy any more. {student} keeps it. | Você não vê mais esta cópia. {aluno} continua com ela. |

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
