# mebn-learning 0.5.0: the release page

**MEBN Learning 0.5.0 · Numeric columns.** A column of numbers is now a number in the saved model: give it 149 seats, and it finds the group. You can
also take your rows to the MEBN editor.

*Em português: [abaixo](#em-português).*

## What is new

- **In the saved model, a column of numbers is a number.** A second node holds its group, for when you know only that. The answers are those of the model
  with groups. A column with empty cells keeps only its groups.
- **In the window,** *Columns* says which columns take any number, and on *Ask* you can type one. It says when a number is beyond what the model learned from.
- **You can save your rows with the model,** and ask about them in the MEBN editor (*Load Knowledge Base*). From the command line: `mebn-learning save-data`.
- **You can choose how the learner treats small counts** (`--prior CELL1`, or **Learning settings…**). `BDeu1` stays the usual one.
- **A missing link now means that nobody knows it.** `e2e` and `ask-both` gave a wrong answer, with no message, when a population left out a link. Ask again if you saved any.
- **`report.json` and `report.md` have rounded limits for the groups of numbers.** A limit could be the exact number of one of your rows. If you gave one of these files
  to others, check its limits against your table, and learn again with this version.

Every change: [CHANGELOG.md](../CHANGELOG.md).

## What ships

- **The package** `mebn-learning` 0.5.0 (LGPL-3.0-or-later), as the wheel `mebn_learning-0.5.0-py3-none-any.whl`.
- **The Java part** `mebn-learning-bridge-0.5.0.jar`. `setup-java` fetches it, with the released core 4.53.0 and MEBN plug-in 1.26.0.
- **The preview UnBBayes plug-in** `unbbayes.learning.mebn-0.5.0-dist.zip`, in English and Portuguese. It is a preview: its pages may change.

Each has a `.sha256` file next to it. To check a download: `shasum -a 256 -c <file>.sha256`. There is no PyPI package, and nothing is on Maven Central.

## Install, or update

**If a run was stopped in an earlier version, finish it there before you update.** Finished runs stay as they are.

**In UnBBayes.** You need UnBBayes 4.53.0 or later (but not 5.0) and [uv](https://docs.astral.sh/uv/) 0.13 or later. For an older UnBBayes, stay with MEBN Learning 0.4.0.

1. **The MEBN plug-in 1.26.0 or later is needed now.** If the `plugins` folder of your UnBBayes has an older folder `unbbayes.prs.mebn-…`, delete it and unzip
   [unbbayes.prs.mebn-1.26.0-dist.zip](https://github.com/UnBBayes/unbbayes/releases/download/mebn-v1.26.0/unbbayes.prs.mebn-1.26.0-dist.zip) there.
2. If `plugins` has an older folder `unbbayes.learning.mebn-…`, delete that one, too. Unzip `unbbayes.learning.mebn-0.5.0-dist.zip` from this release there.
3. Start UnBBayes and choose Tools > "MEBN Learning...". The window installs the program, or offers to update yours.

**For the command line.** You need uv, and Java 21 on the PATH. Add `--force` to the first line if you have an older version.

```bash
uv tool install https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.5.0/mebn_learning-0.5.0-py3-none-any.whl
mebn-learning --version
mebn-learning setup-java
```

## Where to start

- Your own tables, in the window: `docs/tutorials/mebn-learning-own-data-window.md`. It shows a column of numbers, how to type a number, and how to take your rows to the editor.
- Your own tables, from the command line: `docs/tutorials/mebn-learning-own-data.md`.
- A check of the learner on a model you know: `docs/tutorials/mebn-learning-gui.md` and, from the command line, `docs/tutorials/mebn-learning-headless.md`.
- Reference: [learn-data.md](learn-data.md), [own-data.md](own-data.md), [ask.md](ask.md), [save-data.md](save-data.md).

## Known limits

- **A saved model with numbers needs the MEBN plug-in 1.26.0 or later.** If you give the file to somebody else, tell them: `report.md` doesn't say so, or names 1.25.0 (#4524).
- **The answers about a number are those of its group.** Two numbers of one group give the same answer, and the model gives no average of a number. A number beyond all your data counts in the first or last group.
- **A group that has probability zero, given as a group, is answered without a message** in the saved model (#4463).
- **The knowledge base file (`.plm`) has your rows:** their keys, links and learned values. Look through it before you share it.
- **The MEBN editor gets slow with large knowledge bases.** `save-data` stops at more than 10,000 rows, and warns from 3,000. There is no way to save a part of the data; **Ask** works with larger tables.
- **What you share from a run:** `data/` has your rows, with their keys and exact numbers. `check.json`, `left-out.csv` and `import-report.md` can have some of them too. The limits of
  the groups are rounded, but a number as short as a limit, such as 72.5, or a whole number right beside another one of your table, can still appear. **Give others only `report.md`, `report.json` and the folder `learned/`,** and keep everything else. See [what it writes](own-data.md#what-it-writes).
- **A good test is not proof of a cause.** *Quality* and the report say which columns not to rely on.
- **The score is independent only the first time.** The report counts the other uses of the test rows.

## How it was tried

Programs tried the release candidate from its packages on macOS, with the published UnBBayes 4.54.2 and MEBN plug-in 1.26.0, one window at a time, started and
pressed from inside UnBBayes. **Nobody has yet tried it by hand, on Windows, or with a screen reader**, and the start page's install and update buttons weren't
tried: the program and its Java part were installed from a terminal.

- **In the window, in English and Portuguese,** on the flights example: the columns of numbers, a number typed past everything the model has seen, one with a
  decimal comma in Portuguese, and one in a column of years.
- **In the MEBN editor, in English and Portuguese:** the towns and houses of part 7 of the tutorial, learned from a terminal, saved with their rows and opened.
  Asked about a town without its style, the editor and `mebn-learning ask` give the same answer (blue, 99.81%).
- **With the program of 0.4.0 still installed,** in English: the window learns with `BDeu1`, and with `CELL1` it says that the program is too old for it and what
  to do.

If something doesn't work for you, please [tell us](https://github.com/UnBBayes/unbbayes/issues).

## Em português

**MEBN Learning 0.5.0 · Colunas numéricas.** Uma coluna de números agora é um número no modelo salvo: dê a ele 149 assentos, e ele acha o grupo. Você também pode
levar as suas linhas para o editor MEBN.

### O que há de novo

- **No modelo salvo, uma coluna de números é um número.** Um segundo nó guarda o grupo dele, para quando você só sabe isso. As respostas são as do modelo com grupos.
  Uma coluna com células vazias fica só com os grupos.
- **Na janela,** *Colunas* diz quais colunas aceitam qualquer número, e em *Perguntar* você pode digitar um. Ela avisa quando um número passa de tudo o que o modelo viu.
- **Você pode salvar as suas linhas com o modelo** e perguntar sobre elas no editor MEBN (*Carregar Base de Conhecimento*). Na linha de comando: `mebn-learning save-data`.
- **Você pode escolher como o aprendiz trata contagens pequenas** (`--prior CELL1`, ou **Configurações do aprendizado…**). `BDeu1` continua sendo o usual.
- **Uma ligação ausente agora quer dizer que ninguém a conhece.** `e2e` e `ask-both` davam uma resposta errada, sem avisar, quando uma população deixava de fora uma ligação.
  Pergunte de novo se você guardou alguma.
- **`report.json` e `report.md` têm limites arredondados para os grupos de números.** Um limite podia ser o número exato de uma linha sua. Se você deu um desses arquivos
  a alguém, compare os limites com a sua tabela e aprenda de novo com esta versão.

### Instalar ou atualizar

**Se uma execução foi parada em uma versão anterior, termine-a lá antes de atualizar.** As execuções terminadas ficam como estão.

Você precisa do UnBBayes 4.53.0 ou mais novo (mas não 5.0) e do [uv](https://docs.astral.sh/uv/) 0.13 ou mais novo. Para um UnBBayes mais antigo, fique com o MEBN Learning 0.4.0.

1. **Agora é preciso o plug-in MEBN 1.26.0 ou mais novo.** Se a pasta `plugins` do seu UnBBayes tem uma pasta mais antiga `unbbayes.prs.mebn-…`, apague-a e descompacte ali o
   [unbbayes.prs.mebn-1.26.0-dist.zip](https://github.com/UnBBayes/unbbayes/releases/download/mebn-v1.26.0/unbbayes.prs.mebn-1.26.0-dist.zip).
2. Se `plugins` tem uma pasta mais antiga `unbbayes.learning.mebn-…`, apague-a também. Descompacte ali o `unbbayes.learning.mebn-0.5.0-dist.zip` desta versão.
3. Abra o UnBBayes e escolha Ferramentas > "Aprendizado MEBN...". A janela instala o programa, ou oferece atualizar o seu.

Para a linha de comando, use as três linhas [acima](#install-or-update).

### Por onde começar

- As suas tabelas, na janela: `docs/pt/mebn-learning-seus-dados-na-janela.md`. Ali estão uma coluna de números, como digitar um número e como levar as linhas para o editor.
- As suas tabelas, na linha de comando: `docs/pt/mebn-learning-seus-dados.md`.
- Um teste do aprendiz em um modelo que você conhece: `docs/pt/mebn-learning-na-janela.md` e, na linha de comando, `docs/pt/mebn-learning-sem-janela.md`.

### Limitações conhecidas

- **Um modelo salvo com números precisa do plug-in MEBN 1.26.0 ou mais novo.** Se você der o arquivo a outra pessoa, avise: o `report.md` não diz isso, ou cita a 1.25.0 (#4524).
- **As respostas sobre um número são as do grupo dele.** Dois números de um grupo dão a mesma resposta, e o modelo não dá a média de um número. Um número além de todos os seus dados conta no primeiro ou no último grupo.
- **Um grupo com probabilidade zero, informado como grupo, é respondido sem aviso** no modelo salvo (#4463).
- **O arquivo da base de conhecimento (`.plm`) tem as suas linhas:** chaves, ligações e valores aprendidos. Olhe-o antes de compartilhar.
- **O editor MEBN fica lento com bases grandes.** O `save-data` para com mais de 10.000 linhas e avisa a partir de 3.000. Não há como salvar uma parte dos dados; **Perguntar** funciona com tabelas maiores.
- **O que você compartilha de uma execução:** `data/` tem as suas linhas, com chaves e números exatos. `check.json`, `left-out.csv` e `import-report.md` também podem ter alguns. Os limites dos grupos são
  arredondados, mas um número tão curto quanto um limite, como 72,5, ou um número inteiro logo ao lado de outro da sua tabela, ainda pode aparecer. **Dê a outras pessoas só o `report.md`, o `report.json` e a pasta `learned/`** e guarde todo o resto.
- **Um bom teste não prova uma causa.** *Qualidade* e o relatório dizem em quais colunas não confiar.
- **A nota só é independente na primeira vez.** O relatório conta os outros usos das linhas de teste.

### Como foi testada

Programas testaram a versão candidata a partir dos seus pacotes, no macOS, com o UnBBayes 4.54.2 e o plug-in MEBN 1.26.0 publicados, uma janela por vez, aberta e
acionada de dentro do UnBBayes. **Ninguém a testou ainda à mão, no Windows ou com um leitor de tela**, e os botões de instalar e atualizar da página inicial não
foram testados: o programa e a parte dele em Java foram instalados pelo terminal.

- **Na janela, em inglês e em português,** no exemplo dos voos: as colunas de números, um número digitado além de tudo o que o modelo viu, um com vírgula decimal
  em português, e um numa coluna de anos.
- **No editor MEBN, em inglês e em português:** as cidades e casas da parte 7 do tutorial, aprendidas pelo terminal, salvas com as linhas e abertas. Perguntados
  sobre uma cidade sem o estilo dela, o editor e o `mebn-learning ask` dão a mesma resposta (blue, 99,81%).
- **Com o programa da 0.4.0 ainda instalado,** em inglês: a janela aprende com `BDeu1`, e com `CELL1` diz que o programa é antigo demais para isso e o que
  fazer.

Se algo não funcionar para você, [conte para nós](https://github.com/UnBBayes/unbbayes/issues).
