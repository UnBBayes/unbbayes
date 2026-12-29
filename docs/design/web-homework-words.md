# Homework: the words for the privacy notice and the terms

**Status:** Approved by Rommel on 2026-12-29 ([his words](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8198190204)) — **Issue:** [#3892](https://github.com/UnBBayes/unbbayes/issues/3892) — **Updated:** 2026-12-29 — **Owner:** Org · Product designer

**For whoever builds part 3 of [homework](web-homework.md#16-plan):** these are the exact texts, in English and Portuguese. They go in unchanged. If a sentence doesn't fit what the server does, the server is repaired, or that sentence goes back to Rommel.

**What the approval covers:** the texts of parts 1 and 2. The line in part 3 and the sentence T6 [have his yes as well](https://github.com/UnBBayes/unbbayes/issues/3892#issuecomment-8195970102). Part 4 is our own assessment for a developer page, and Rommel sees it in the pull request of part 3.

**Before they go live**

- **They go into one pull request with `gate:rommel`:** `privacy/en.html`, `privacy/pt.html`, `terms/en.html`, `terms/pt.html`, the user guide's sentence about the age, `docs/developer/web-young-people.md`, and the tests that hold today's age sentences.
- **Somebody compares P3 to P9 and T5 with the server:** what it really keeps, for how long, and who sees it. The words were written from the design, before anything was built. P5 above all: if the server can keep the link in another way, that sentence goes back to Rommel.
- **Both texts get the date of the release.** Homework stays switched off until Web 1.4.0 is published.
- **[#3825](https://github.com/UnBBayes/unbbayes/issues/3825) (download your data) changes *Take away* and *Delete your account* in the same notice.** Whoever comes second puts both together.

The column *Where* names the place in today's text (`main` at e6a1ec246b). Bold words are bold in the text too.

## 1. The privacy notice

| | Where | English | Português |
|---|---|---|---|
| P1 | *In short*, new last sentence | If you do homework here, whoever gave it sees your copy and the name you type. | Se você fizer uma tarefa aqui, quem deu a tarefa vê a sua cópia e o nome que você digitar. |
| P2 | Table, row *As a guest*, *How long*, added at the end | Homework has its own times, see below | As tarefas têm prazos próprios, veja abaixo |
| P3 | Table, new row after *Share links*: **what** | **Homework you give:** the title, the task, the name your students see, the last day with your time zone, the link, whether you offer the homework to everybody who looks at your network, and the network as it was when you gave it | **Tarefas que você dá:** o título, o que fazer, o nome que os seus alunos veem, o último dia com o seu fuso horário, o link, se você oferece a tarefa a quem estiver vendo a sua rede, e a rede como estava quando você deu a tarefa |
| | **why** | to let your students start, and to show you their copies | deixar os seus alunos começarem e mostrar as cópias deles a você |
| | **how long** | until you delete the list or your account, at the latest 30 days after the homework ends; then up to 7 more days until it is removed for good | até você excluir a lista ou a sua conta, no máximo 30 dias depois do fim da tarefa; e mais até 7 dias até a remoção definitiva |
| P4 | Table, new row after P3: **what** | **Homework you do:** the name you type, your copy, when you started and last changed it, if and when you said that you're done, whether the class may see it, and when you were asked about that | **Tarefas que você faz:** o nome que você digita, a sua cópia, quando você começou e quando a alterou pela última vez, se e quando você avisou que terminou, se a turma pode vê-la, e quando perguntaram isso a você |
| | **why** | to show your work to whoever gave the homework, and to the class only if you allow it | mostrar o seu trabalho a quem deu a tarefa, e à turma só se você permitir |
| | **how long**, four lines in the cell | **The name and the other details:** as long as the list above.<br>**The copy, with an account:** until you delete it.<br>**The copy, without an account:** until 30 days after the homework ends, or after whoever gave it takes your copy off the list, deletes the list or deletes their account, whichever comes first. A copy in which nothing was changed can go sooner.<br>**Then** up to 7 more days until it is removed for good. | **O nome e os outros dados:** o mesmo tempo que a lista acima.<br>**A cópia, com conta:** até você excluí-la.<br>**A cópia, sem conta:** até 30 dias depois do fim da tarefa, ou depois de quem deu a tarefa tirar a sua cópia da lista, excluir a lista ou excluir a própria conta, o que vier primeiro. Uma cópia em que nada foi alterado pode ser excluída antes.<br>**Depois,** mais até 7 dias até a remoção definitiva. |
| P5 | After *… we keep only a code (a hash), never the original.* | The link to a homework is different: we keep it, so that whoever gave the homework can copy it again. It lets somebody start, but doesn't open anybody's copy. | O link de uma tarefa é diferente: nós o guardamos, para que quem deu a tarefa possa copiá-lo de novo. Ele permite começar a tarefa, mas não abre a cópia de ninguém. |
| P6 | *Who can see it*, new points after *Anyone with a share link* | **Whoever gave you homework** sees your copy and its evidence, also while you work on it, the name you typed, when you started and last changed the copy, whether you said that you're done, and your answer about showing it to the class. They see it until they take your copy off the list or the list is deleted, at the latest 30 days after the homework ends. They don't see your account. | **Quem deu a tarefa a você** vê a sua cópia e as evidências dela, também enquanto você trabalha, o nome que você digitou, quando você começou e quando alterou a cópia pela última vez, se você avisou que terminou, e a sua resposta sobre mostrá-la à turma. Essa pessoa vê isso até tirar a sua cópia da lista ou a lista ser excluída, no máximo 30 dias depois do fim da tarefa. Ela não vê a sua conta. |
| | | **Your classmates,** that is, everybody who has started the same homework, see your copy only if you allow it and only while it is being shown, and the name you typed only if you allow that too. They can also read a name that you typed into the network itself. You can change your answer at any time while the list exists. | **Os seus colegas de turma,** ou seja, todas as pessoas que começaram a mesma tarefa, só veem a sua cópia se você permitir e só enquanto ela está sendo mostrada, e o nome que você digitou só se você também permitir. Eles também podem ler um nome que você digitou na própria rede. Você pode mudar a sua resposta quando quiser, enquanto a lista existir. |
| | | **UnBBayes gives neither of them a way to copy, export or print your copy.** But we can't prevent somebody from saving what their browser shows. | **O UnBBayes não dá a nenhum deles um meio de copiar, exportar ou imprimir a sua cópia.** Mas não temos como impedir que alguém guarde o que o navegador mostra. |
| | | **Anyone with the link to a homework** can read its title, the task, the last day and the name of whoever gave it, without an account. So can anyone who can open the teacher's network while the homework is offered there. | **Quem tiver o link de uma tarefa** pode ler o título, o que fazer, o último dia e o nome de quem deu a tarefa, sem conta. O mesmo vale para quem puder abrir a rede de quem deu a tarefa, enquanto a tarefa é oferecida nela. |
| P7 | *How to see …*, *Delete a network*, added at the end | This goes for your copy of a homework too: whoever gave it then no longer sees it. | Isso vale também para a sua cópia de uma tarefa: quem deu a tarefa deixa então de vê-la. |
| P8 | *Delete your account*, before *An empty record …* | Homework you gave ends, and its lists with your students' names are deleted. Your students keep their copies. The name you gave them can stay beside copies made without an account until those are deleted, up to 30 days later, and then up to 7 more days until they are removed for good. | As tarefas que você deu terminam, e as listas com os nomes dos seus alunos são excluídas. Os seus alunos ficam com as cópias deles. O nome que você mostrou a eles pode continuar junto das cópias feitas sem conta até elas serem excluídas, até 30 dias depois, e mais até 7 dias até a remoção definitiva. |
| P9 | *Without an account*, added at the end | Your copy of a homework stays longer, see the table above. **Take this copy off this browser** doesn't delete it: whoever gave the homework still sees it. If you can't open your copy any more, you can ask them to take it off the list. It is then deleted, at the latest 30 days later. | A sua cópia de uma tarefa fica mais tempo, veja a tabela acima. **Tirar esta cópia deste navegador** não a exclui: quem deu a tarefa continua a vê-la. Se você não consegue mais abrir a sua cópia, pode pedir a quem deu a tarefa que a tire da lista. Ela é então excluída, no máximo 30 dias depois. |
| P10 | *Your rights*, new last paragraph | If you do homework here, your teacher or your school decided to use this site for it. Ask them about their own rules. If you want to know what we store about you, write to privacy@unbbayes.org. | Se você faz uma tarefa aqui, foi quem dá a aula ou a sua escola que decidiu usar este site. Pergunte a eles sobre as regras deles. Se você quiser saber o que guardamos sobre você, escreva para privacy@unbbayes.org. |
| P11 | *Age*, the whole part | You must be at least 17 to make an account, and to give or do homework. | Você precisa ter pelo menos 17 anos para criar uma conta e para dar ou fazer tarefas. |

## 2. The terms of use

| | Where | English | Português |
|---|---|---|---|
| T1 | *Your age*, the whole part | You must be at least 17 to make an account, and to give or do homework. If you give homework, your students must be at least 17 too. If you are under 18, read these terms with a parent or guardian first. | Você precisa ter pelo menos 17 anos para criar uma conta e para dar ou fazer tarefas. Se você dá uma tarefa, os seus alunos também precisam ter pelo menos 17 anos. Se você tem menos de 18 anos, leia estes termos primeiro com a sua mãe, o seu pai ou outro responsável. |
| T2 | *It stays yours*, the end of the sentence | … for example to the people you share it with, to whoever gave you homework and, if you allow it, to your classmates. | … por exemplo às pessoas com quem você o compartilha, a quem deu uma tarefa a você e, se você permitir, aos seus colegas de turma. |
| T3 | *Keep your own copy*, the last sentence | Networks made without an account are deleted 7 days after the last edit, and copies for homework at the times in the privacy notice; | Redes criadas sem conta são excluídas 7 dias depois da última edição, e cópias de tarefas nos prazos do aviso de privacidade; |
| T4 | *When you share a network*, after *… even if they can only view it.* | Homework is the one exception, see below. | A única exceção são as tarefas, veja abaixo. |
| T5 | New part **Homework** · **Tarefas**, after *When you share a network* | When you do homework, whoever gave it sees your copy. Your classmates, that is, everybody who has started the same homework, see it only if you allow it. UnBBayes gives none of them a way to copy, export or print it, but we can't prevent somebody from saving what their browser shows. | Quando você faz uma tarefa, quem deu a tarefa vê a sua cópia. Os seus colegas de turma, ou seja, todas as pessoas que começaram a mesma tarefa, só a veem se você permitir. O UnBBayes não dá a nenhum deles um meio de copiá-la, exportá-la ou imprimi-la, mas não temos como impedir que alguém guarde o que o navegador mostra. |
| | | Homework ends. Some time later the teacher's list and its names are deleted, and so are the copies made without an account. The privacy notice says when. To keep such a copy, export it, or sign in and keep it in your account. | Uma tarefa termina. Algum tempo depois, a lista de quem deu a tarefa e os nomes são excluídos, e também as cópias feitas sem conta. O aviso de privacidade diz quando. Para manter uma cópia assim, exporte-a, ou entre na sua conta e guarde-a nela. |
| | | **If you give homework,** you or your school decide whether your students may use this site for it. You tell them, or their parents, what your rules ask for. | **Se você dá uma tarefa,** você ou a sua escola decide se os seus alunos podem usar este site para isso. Cabe a você dizer a eles, ou aos pais deles, o que as suas regras exigem. |
| T6 | At the end of the last paragraph | We don't sign contracts with schools about data. If your rules ask for one, please don't give homework here. | Não assinamos contratos sobre dados com escolas. Se as suas regras exigem um, por favor não dê tarefas aqui. |

## 3. The start page of a homework

One line directly above *Start*, only for somebody who isn't signed in. Both names are links. [The design](web-homework.md#3-start-and-work-in-the-copy) has the picture and the rules.

| English | Português |
|---|---|
| By starting, you accept the **Terms of use**. The **privacy notice** says what we keep, and for how long. | Ao começar, você aceita os **Termos de uso**. O **aviso de privacidade** diz o que guardamos, e por quanto tempo. |

## 4. Our assessment about young people

For [Young people and the web editor](../developer/web-young-people.md), in English like the whole page. It says itself that it has to be read again before homework is turned on.

- In *What we do in any case*, *Homework will have the same age when it comes* becomes: *Homework has the same age.*
- New point there: ***In homework, a first name or a nickname is enough.** The teacher sees the student's copy, classmates only if the student allows it, and the names are deleted 30 days after the end at the latest, and are gone for good up to 7 days later.*
- *Homework is about to be turned on* leaves the list *When we look at it again*, and this new part stands before that list:

> ## Homework, looked at on 2026-12-29
>
> **Our view stays the same, but homework makes one of the three things more likely:** when a teacher gives homework, first-year students of 17 will probably use the site.
>
> **We still see no significant risk.** Homework has no messages between students and no public list. A student types a first name or a nickname. The teacher sees the copy, and classmates see it only if the student allows it.
>
> **We don't check ages.** The authority's guide on age checks ([December 2026](https://www.gov.br/anpd/pt-br/centrais-de-conteudo/materiais-educativos-e-publicacoes/guia-mecanismos-de-afericao-de-idade.pdf/@@display-file/file), page 43) says that services with a low risk don't need to. It also says that an age somebody only states isn't a reliable check (page 16). So our minimum age is a rule, not a barrier.
>
> **What we didn't look at:** the duties of schools, such as FERPA in the US, the laws of single countries in the EU and of single states in the US, and the EU's Digital Services Act.
