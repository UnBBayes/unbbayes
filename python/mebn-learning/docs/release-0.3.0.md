# mebn-learning 0.3.0: the release page

**MEBN Learning 0.3.0 · Learn an MTheory from your own tables.** Choose a folder of tables. MEBN Learning finds the problems in
them, learns an MTheory, tests how well it predicts rows that it has not seen, and answers questions about your rows. It works
in a window of UnBBayes or from the command line.

## What ships

- **The package** `mebn-learning` 0.3.0 (import name `mebn_learning`, LGPL-3.0-or-later) under `python/mebn-learning/`, also as a
  wheel with its `.sha256`. New commands since 0.2.0:
  - `check-data`: every problem in your tables, a choice for each, and how each column will be learned;
  - `learn-data`: from your tables to a tested model that UnBBayes opens, in one command;
  - `ask`: a question about one row of your tables, also as a *what if*;
  - `describe` and `ask-both`: for a check of the learner on a model you know, what there is to learn before it runs, and the same
    question to both models after it.
- **The Java bridge jar** `mebn-learning-bridge-0.3.0.jar`, with its `.sha256`. It holds the module's classes, the released core
  4.50.0 and the released MEBN plug-in 1.23.1. `setup-java` fetches it.
- **The preview UnBBayes plug-in** `unbbayes.learning.mebn-0.3.0-dist.zip`, with its `.sha256`, for UnBBayes 4.50.0 or later with the
  MEBN plug-in 1.24.0 or later. Tools > "MEBN Learning..." opens one window for both ways to learn, in English and Portuguese. It
  can install the `mebn-learning` program for you. It is a preview: its pages may change.
- **Not shipped:** a PyPI package, anything on Maven Central, and research verdicts.

## Install

**In UnBBayes.** You need UnBBayes 4.50.0 or later, the MEBN plug-in
[1.24.0](https://github.com/UnBBayes/unbbayes/releases/tag/mebn-v1.24.0) or later, and [uv](https://docs.astral.sh/uv/) 0.13 or
later. Unzip `unbbayes.learning.mebn-0.3.0-dist.zip` from this release into the `plugins` folder of your UnBBayes folder and start
UnBBayes. Then choose Tools > "MEBN Learning..." and click **Install**.

**An older MEBN plug-in?** If `plugins` has a folder such as `unbbayes.prs.mebn-1.23.3`, unzip `unbbayes.prs.mebn-1.24.0-dist.zip` there and
delete the older folder. UnBBayes 4.52.0 was released with 1.23.3.

**For the command line.** You need uv, and Java 21 on the PATH.

```bash
uv tool install https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.3.0/mebn_learning-0.3.0-py3-none-any.whl
mebn-learning --version
mebn-learning setup-java
```

Each release asset has a `.sha256` file next to it. To check a download: `shasum -a 256 -c <file>.sha256`.

### If you have 0.2.0

- **Plug-in:** delete the folder `unbbayes.learning.mebn-0.2.0` from `plugins` before you unzip the new one. The window offers to update
  an older `mebn-learning`.
- **Command line:** run the install line above with `--force`, then `mebn-learning setup-java` again. Until then `learn-data` and
  `e2e` stop before they learn, and say so.
- **Tools > "Learn MTheory from data... (preview)" is gone.** *Check the learner* in the new window does what it did.
- **Don't compare part (c) of a comparison report, the questions, with one of 0.2.0.** The questions now carry the links between the
  rows, so they are not the same questions.

## Where to start

- Your own tables, in the window: `docs/tutorials/mebn-learning-own-data-window.md` (PT: `docs/pt/mebn-learning-seus-dados-na-janela.md`).
- Your own tables, from the command line: `docs/tutorials/mebn-learning-own-data.md` (PT: `docs/pt/mebn-learning-seus-dados.md`).
- A check of the learner, in the window: `docs/tutorials/mebn-learning-gui.md` (PT: `docs/pt/mebn-learning-na-janela.md`).
- A check of the learner, from the command line: `docs/tutorials/mebn-learning-headless.md` (PT: `docs/pt/mebn-learning-sem-janela.md`).
- Reference: [own-data.md](own-data.md), [learn-data.md](learn-data.md), [ask.md](ask.md), [e2e.md](e2e.md),
  [ask-both.md](ask-both.md), [comparison-report.md](comparison-report.md).
- Every change since 0.2.0, and where each is documented: [CHANGELOG.md](../CHANGELOG.md).

## Known limits

- **A good test is not proof of a cause.** An arc says that a column helps to predict another, not that it causes it. *Quality* and the
  report of `learn-data` say which columns not to rely on.
- **The score is independent only the first time.** Learn again with other choices, and the same hidden rows were used to choose. The report counts it.
- The columns of a link aren't learned. [own-data.md](own-data.md) has the way around it.
- The export's limits are in [export-mtheory.md](export-mtheory.md#limits-read-these-first). Known issue #2078: a query on an
  entity whose subclass is unobserved gets the family's default distribution.
- `MODE` is not learned from your own tables ([scaling-related-instances.md](scaling-related-instances.md)).
- Queries in the MEBN window, with an UnBBayes before 4.51.1: many strong findings that contradict each other can give a wrong answer with no
  error ([#2923](https://github.com/UnBBayes/unbbayes/issues/2923)). MEBN Learning's own answers are checked.
- The plug-in is a preview. On Windows it runs only an `.exe` given by its normal path (#2735), and **Cancel** ends the program at once.
- If UnBBayes itself is ended by force, for example in the Task Manager, a run or a question that was going on ends by itself, in the background.
  That can take as long as the run would have. A run that was already learning leaves a complete result. One that was still reading the tables or
  estimating the time leaves nothing: start it again. Wait until the old run has ended before you click **Run again**: on Windows, that can stop
  with "being used by another process". A question that was cut off leaves its answer, and the values you gave, in a folder `mebn-learning-ask…` in
  the system's temporary folder ([#3994](https://github.com/UnBBayes/unbbayes/issues/3994)).

## How it was tried

Programs tried this release from its packages. **Nobody has yet tried it by hand on Windows, or with a screen reader.**

- **On Windows** (Windows Server 2025, 100%, 125% and 150% display scale, a user folder with a space and an accent), a program
  pressed the real keys and the window's own buttons: the install, the update from 0.2.0, both tutorials in English and
  Portuguese, a run stopped with Ctrl+C, and UnBBayes ended by force (see *Known limits*).
- **On macOS**, the same tutorials and the command line. There the window's keys were started from inside UnBBayes.
- Every control on the pages that were visited can be reached with the keyboard, and has a name and a role for a screen reader.

If something doesn't work for you, please [tell us](https://github.com/UnBBayes/unbbayes/issues).

### Como foi testada (em português)

Programas testaram esta versão a partir dos seus pacotes. **Ninguém ainda a testou à mão no Windows, nem com um leitor de tela.**

- **No Windows** (Windows Server 2025, tela em 100%, 125% e 150%, uma pasta de usuário com espaço e acento), um programa
  apertou as teclas reais e os botões da própria janela: a instalação, a atualização da 0.2.0, os dois tutoriais em inglês e
  em português, uma execução parada com Ctrl+C e o UnBBayes encerrado à força (veja a limitação abaixo).
- **No macOS**, os mesmos tutoriais e a linha de comando. Lá, as teclas da janela foram acionadas de dentro do UnBBayes.
- Todos os controles das páginas visitadas podem ser alcançados pelo teclado e têm nome e função para um leitor de tela.

**Limitação conhecida:** se o próprio UnBBayes for encerrado à força, por exemplo no Gerenciador de Tarefas, a execução ou a pergunta em
andamento se encerra sozinha, em segundo plano. Isso pode levar tanto tempo quanto a execução levaria. Uma execução que já estava aprendendo deixa um
resultado completo. Uma que ainda lia as tabelas ou estimava o tempo não deixa nada: comece de novo. Espere a execução antiga terminar antes de
clicar em **Executar de novo**: no Windows, isso pode parar com a mensagem "being used by another process". Uma pergunta interrompida assim deixa a
resposta, e os valores que você informou, em uma pasta `mebn-learning-ask…` na pasta temporária do sistema
([#3994](https://github.com/UnBBayes/unbbayes/issues/3994)).

Se algo não funcionar para você, [conte para nós](https://github.com/UnBBayes/unbbayes/issues).
