# mebn-learning 0.4.0: the release page

**MEBN Learning 0.4.0 · Most common values and link columns.** When it learns from your own tables, MEBN Learning now has more to
choose from: what *most* of the linked rows have, and the columns that connect two tables.

*Em português: [abaixo](#em-português).*

## What is new

- **A column can depend on the most common value of many linked rows.** For example, a town's style can follow the paint that most of
  its houses have. Before, the learner only tried whether at least one house is red.
  - It is tried by default, on every link with few enough rows for UnBBayes: up to 18 for a column with 2 values, 11 with 3, 6 with 6.
    *Review* and `report.md` name the links where it wasn't tried, and why.
  - **A new model can differ from one that 0.3.0 or 0.3.1 learned from the same tables.** To learn as before, untick *Also try the most
    common value of linked rows* under **Learning settings…**, or give `learn-data` the option `--no-most-common`. A model that you saved stays as it is.
  - On made-up tables this finds a cause that was missed before. Whether it helps on your data, the page *Quality* shows.
- **A column that connects two tables can be learned.** A flight finds its weather by airport, day and hour, and now the hour can
  explain the delay, too. Tick it on *Columns*, in the table that the link points at. These columns start unticked.
- **When UnBBayes is ended by force, a run or a question stops within seconds.** It used to go on unseen until it was finished. A run keeps its
  finished steps, and **Run again** goes on from there. The values you gave in a question no longer stay in the temporary folder.
- **A row without a link counts as a row of no group** in a saved model. Before, UnBBayes' MEBN window answered some questions about such a row with an average
  over all groups, and nothing said so. A model that an earlier version saved keeps its old answer until you learn or export it again.
- **A path that you chose no longer stops every run** after a row was changed and changed back.

**Did you add a copy of such a column for version 0.3.0?** Untick the copy, or take it out of the file, before you tick the column itself.
Otherwise the same values are learned twice, and each gets about half of the support.

## What ships

- **The package** `mebn-learning` 0.4.0 (LGPL-3.0-or-later), as the wheel `mebn_learning-0.4.0-py3-none-any.whl`.
- **The Java part** `mebn-learning-bridge-0.4.0.jar`, with the released core 4.50.0 and MEBN plug-in 1.25.0. `setup-java` fetches it.
- **The preview UnBBayes plug-in** `unbbayes.learning.mebn-0.4.0-dist.zip`, in English and Portuguese. It is a preview: its pages may change.

Each has a `.sha256` file next to it. To check a download: `shasum -a 256 -c <file>.sha256`. There is no PyPI package, and nothing is on Maven Central.

## Install, or update

**If a run was stopped in an earlier version, finish it there before you update.** 0.4.0 can't go on with it, so it would have to start
again. Finished runs stay as they are.

**In UnBBayes.** You need UnBBayes 4.50.0 or later and [uv](https://docs.astral.sh/uv/) 0.13 or later.

1. **The MEBN plug-in 1.25.0 or later is needed now.** If the `plugins` folder of your UnBBayes has a folder such as `unbbayes.prs.mebn-1.23.3` or
   `unbbayes.prs.mebn-1.24.0`, delete it and unzip
   [unbbayes.prs.mebn-1.25.0-dist.zip](https://github.com/UnBBayes/unbbayes/releases/download/mebn-v1.25.0/unbbayes.prs.mebn-1.25.0-dist.zip) there.
2. If `plugins` has an older folder `unbbayes.learning.mebn-…`, delete that one, too. Unzip `unbbayes.learning.mebn-0.4.0-dist.zip` from this release there.
3. Start UnBBayes and choose Tools > "MEBN Learning...". The window installs the program, or offers to update yours. To learn from your own
   tables, this window needs version 0.4.0 of the program.

**For the command line.** You need uv, and Java 21 on the PATH. Add `--force` to the first line if you have an older version.

```bash
uv tool install https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.4.0/mebn_learning-0.4.0-py3-none-any.whl
mebn-learning --version
mebn-learning setup-java
```

## Where to start

- Your own tables, in the window: `docs/tutorials/mebn-learning-own-data-window.md`. Part 7 shows the most common value on small tables of towns and houses.
- Your own tables, from the command line: `docs/tutorials/mebn-learning-own-data.md`.
- A check of the learner on a model you know: `docs/tutorials/mebn-learning-gui.md` and, from the command line, `docs/tutorials/mebn-learning-headless.md`.
- Reference: [learn-data.md](learn-data.md), [own-data.md](own-data.md), [ask.md](ask.md). Every change: [CHANGELOG.md](../CHANGELOG.md).

## Known limits

- **A model that uses the most common value needs the MEBN plug-in 1.25.0 or later.** 1.24.0 opens the file, but a question ends with
  *'if' or '[' expected, but found 'l'*. *Review* and `report.md` say it when a model needs this. If you give the file to somebody else, tell them.
- **With more linked rows than it was learned from, such a model may give no answer.** UnBBayes then refuses the question at once and says how large the table
  would be. How many more rows are fine depends on the column and on the computer's memory. For a link that is already at the limit above, it can be none.
- **Give every row its links when you use a saved model in the MEBN window.** The window doesn't say when a link is missing, and what that means depends on what the
  model uses. A house without a town has *no other houses*, but the size of its town is *unknown*: then the answer is an average over all towns. If you
  don't know the town, ask once for each town that it could be.
- **A good test is not proof of a cause.** An arc says that a column helps to predict another, not that it causes it. *Quality* and the
  report of `learn-data` say which columns not to rely on.
- **The score is independent only the first time.** Learn again with other choices, and the same hidden rows were used to choose. The report counts it.
- The export's limits are in [export-mtheory.md](export-mtheory.md#limits-read-these-first). Known issue #2078: a query on an
  entity whose subclass is unobserved gets the family's default distribution.
- Queries in the MEBN window, with an UnBBayes before 4.51.1: many strong findings that contradict each other can give a wrong answer with no
  error ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)). MEBN Learning's own answers are checked.
- On Windows, the plug-in runs only an `.exe` given by its normal path (#2735), and **Cancel** ends the program at once.

## How it was tried

Programs tried this release from its packages, with the published UnBBayes 4.52.2 and MEBN plug-in 1.25.0. **Nobody has yet tried it by hand on Windows, or with a
screen reader.**

- **On Windows and macOS,** with the window's own buttons: the install, the update from 0.3.1 (in English), the tutorial on your own data in English and Portuguese with the
  towns and houses of part 7, and a column of a link: ticked, learned, and asked about with another value.
- **On Windows** (Windows Server 2025, a screen 1,024 pixels wide, at 100%, 125% and 150%, a user folder with a space and an accent), a program also pressed the real keys,
  followed the tutorial that checks the learner, stopped runs with Ctrl+C, and ended UnBBayes by force while it read the tables and during a question.
  For a learning run, a small program that had started it in the same way was ended instead, at several steps.
- **On macOS,** also the tutorial without a window: all 52 results on the page are the same. There the window's controls were started from inside UnBBayes.

The first try on Windows showed that a long text could push *Ask a question* out of a small window. That is repaired, and all these tries were repeated with the new packages.
At 150% on that screen, two things on *Review* are still not right: in Portuguese the button loses its right edge, though it works and its text is whole, and the list of
arcs is too narrow to read.

If something doesn't work for you, please [tell us](https://github.com/UnBBayes/unbbayes/issues).

## Em português

**MEBN Learning 0.4.0 · Valores mais comuns e colunas de ligação.** Ao aprender das suas tabelas, o MEBN Learning agora tem mais opções: o que *a maioria* das
linhas ligadas tem, e as colunas que ligam duas tabelas.

### O que há de novo

- **Uma coluna pode depender do valor mais comum de muitas linhas ligadas.** Por exemplo, o estilo de uma cidade pode seguir a cor que a maioria das suas
  casas tem. Antes, o aprendiz só tentava se ao menos uma casa é vermelha.
  - Ele é tentado por padrão, em toda ligação com poucas linhas o bastante para o UnBBayes: até 18 para uma coluna com 2 valores, 11 com 3, 6 com 6.
    *Revisar* e o `report.md` dizem em quais ligações ele não foi tentado, e por quê.
  - **Um modelo novo pode ser diferente do que a 0.3.0 ou a 0.3.1 aprendeu das mesmas tabelas.** Para aprender como antes, desmarque *Tentar também o valor mais
    comum das linhas ligadas*
    em **Configurações do aprendizado…**, ou use a opção `--no-most-common` do `learn-data`. Um modelo que você salvou fica como está.
  - Em tabelas inventadas, isso encontra uma causa que antes passava despercebida. Se ajuda nos seus dados, a página *Qualidade* mostra.
- **Uma coluna que liga duas tabelas pode ser aprendida.** Um voo encontra o seu clima pelo aeroporto, dia e hora, e agora a hora também pode explicar o atraso.
  Marque-a em *Colunas*, na tabela para a qual a ligação aponta. No início, essas colunas estão desmarcadas.
- **Quando o UnBBayes é encerrado à força, uma execução ou uma pergunta para em segundos.** Antes, ela continuava sem ninguém ver até terminar. Uma execução guarda as
  etapas prontas, e **Executar de novo** continua dali. Os valores que você informou em uma pergunta não ficam mais na pasta temporária.
- **Uma linha sem ligação conta como uma linha de nenhum grupo** em um modelo salvo. Antes, a janela MEBN do UnBBayes respondia a algumas perguntas sobre essa linha com uma média
  de todos os grupos, sem avisar. Um modelo salvo por uma versão anterior mantém a resposta antiga até você aprender ou exportar de novo.
- **Um caminho que você escolheu não para mais todas as execuções** depois que uma linha foi mudada e mudada de volta.

**Você acrescentou uma cópia de uma coluna dessas para a versão 0.3.0?** Desmarque a cópia, ou tire-a do arquivo, antes de marcar a própria coluna.
Senão, os mesmos valores são aprendidos duas vezes, e cada um fica com cerca de metade do apoio.

### Instalar ou atualizar

**Se uma execução foi parada em uma versão anterior, termine-a lá antes de atualizar.** A 0.4.0 não consegue continuá-la, e ela teria de começar de novo. As
execuções terminadas ficam como estão.

Você precisa do UnBBayes 4.50.0 ou mais novo e do [uv](https://docs.astral.sh/uv/) 0.13 ou mais novo.

1. **Agora é preciso o plug-in MEBN 1.25.0 ou mais novo.** Se a pasta `plugins` do seu UnBBayes tem uma pasta como `unbbayes.prs.mebn-1.23.3` ou
   `unbbayes.prs.mebn-1.24.0`, apague-a e descompacte ali o
   [unbbayes.prs.mebn-1.25.0-dist.zip](https://github.com/UnBBayes/unbbayes/releases/download/mebn-v1.25.0/unbbayes.prs.mebn-1.25.0-dist.zip).
2. Se `plugins` tem uma pasta mais antiga `unbbayes.learning.mebn-…`, apague-a também. Descompacte ali o `unbbayes.learning.mebn-0.4.0-dist.zip` desta versão.
3. Abra o UnBBayes e escolha Ferramentas > "Aprendizado MEBN...". A janela instala o programa, ou oferece atualizar o seu. Para aprender das suas próprias tabelas, esta janela
   precisa da versão 0.4.0 do programa.

Para a linha de comando, use as três linhas [acima](#install-or-update).

### Por onde começar

- As suas tabelas, na janela: `docs/pt/mebn-learning-seus-dados-na-janela.md`. A parte 7 mostra o valor mais comum em tabelas pequenas de cidades e casas.
- As suas tabelas, na linha de comando: `docs/pt/mebn-learning-seus-dados.md`.
- Um teste do aprendiz em um modelo que você conhece: `docs/pt/mebn-learning-na-janela.md` e, na linha de comando, `docs/pt/mebn-learning-sem-janela.md`.

### Limitações conhecidas

- **Um modelo que usa o valor mais comum precisa do plug-in MEBN 1.25.0 ou mais novo.** A 1.24.0 abre o arquivo, mas uma pergunta termina com
  *'if' or '[' expected, but found 'l'*. *Revisar* e o `report.md` avisam quando um modelo precisa disso. Se você der o arquivo a outra pessoa, avise também.
- **Com mais linhas ligadas do que havia ao aprender, um modelo desses pode não responder.** O UnBBayes então recusa a pergunta na hora e diz que tamanho a tabela
  teria. Quantas linhas a mais cabem depende da coluna e da memória do computador. Para uma ligação que já está no limite acima, pode não caber nenhuma.
- **Dê a cada linha as suas ligações ao usar um modelo salvo na janela MEBN.** A janela não avisa quando falta uma ligação, e o que isso significa depende do que o modelo usa. Uma casa sem
  cidade *não tem outras casas*, mas o tamanho da sua cidade é *desconhecido*: então a resposta é uma média de todas as cidades. Se você não sabe qual é a cidade, pergunte uma
  vez para cada cidade possível.
- **Um bom teste não prova uma causa.** Um arco diz que uma coluna ajuda a prever outra, não que é a causa. *Qualidade* e o relatório do `learn-data` dizem em quais colunas não confiar.
- **A nota só é independente na primeira vez.** Se você aprender de novo com outras escolhas, as mesmas linhas escondidas já foram usadas para escolher. O relatório conta isso.
- Uma pergunta sobre uma entidade cuja subclasse não foi observada recebe a distribuição padrão (#2078).
- Perguntas na janela MEBN, com um UnBBayes anterior ao 4.51.1: muitos achados fortes que se contradizem podem dar uma resposta errada sem erro
  ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)). As respostas do próprio MEBN Learning são conferidas.
- No Windows, o plug-in só executa um `.exe` dado pelo caminho normal (#2735), e **Cancelar** encerra o programa na hora.

### Como foi testada

Programas testaram esta versão a partir dos seus pacotes, com o UnBBayes 4.52.2 e o plug-in MEBN 1.25.0 publicados. **Ninguém ainda a testou à mão no Windows, nem com um leitor de tela.**

- **No Windows e no macOS,** com os botões da própria janela: a instalação, a atualização da 0.3.1 (em inglês), o tutorial com os seus dados em inglês e em português, com as cidades e
  casas da parte 7, e uma coluna de ligação: marcada, aprendida e usada em uma pergunta com outro valor.
- **No Windows** (Windows Server 2025, uma tela com 1.024 pixels de largura, em 100%, 125% e 150%, uma pasta de usuário com espaço e acento), um programa também apertou as teclas reais,
  seguiu o tutorial que testa o aprendiz, parou execuções com Ctrl+C e encerrou o UnBBayes à força enquanto ele lia as tabelas e durante uma pergunta.
  Para uma execução do aprendizado, foi encerrado, em várias etapas, um pequeno programa que a tinha iniciado do mesmo modo.
- **No macOS,** também o tutorial sem janela: todos os 52 resultados da página são iguais. Lá, os controles da janela foram acionados de dentro do UnBBayes.

O primeiro teste no Windows mostrou que um texto longo podia empurrar *Fazer uma pergunta* para fora de uma janela pequena. Isso foi corrigido, e todos esses testes foram repetidos com os
novos pacotes. Em 150% nessa tela, duas coisas em *Revisar* ainda não estão certas: em português o botão perde a borda direita, embora funcione e o texto apareça inteiro, e a
lista de arcos fica estreita demais para ler.

Se algo não funcionar para você, [conte para nós](https://github.com/UnBBayes/unbbayes/issues).
