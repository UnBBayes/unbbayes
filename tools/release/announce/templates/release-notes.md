**In UnBBayes {{core}}, a node can be a number,** such as a temperature: you no longer cut it into states by hand. Influence diagrams with decisions that are still open give right numbers, so **some of their answers change**. It follows 4.52.2 (December 2026).

- **What's new, in full:** [What's new in {{core}}](https://unbbayes.org/unbbayes/project/whats-new/{{core}}/) (English) and [Novidades da versão {{core}}](https://unbbayes.org/unbbayes/pt/novidades/{{core}}/) (Português).
- **Start here:** the tutorial [Build a network with a number in it](https://unbbayes.org/unbbayes/tutorials/numeric-nodes/) ([em português](https://unbbayes.org/unbbayes/pt/nos-numericos-na-janela/)).

## Check your own work

- **Influence diagrams:** with several decisions, or with evidence while a decision is open, compile again and look at the expected utilities. They could be wrong before, also without a message.
- **New probabilities on a node** (*Use soft evidence instead of likelihood evidence*): with several such nodes, or with other evidence added later, the answers change. The nodes now end on the numbers you typed.
- **Netica files (`.dne`) with number ranges** (`levels`): if a node also has names for its states, or a limit written like `1e+06`, open the original file again and look at the nodes below it. Their answers could be wrong before, without a message. A network that you saved from such a file in another format keeps the wrong table (#4118).
- **Files saved after likelihood evidence:** look for nodes named `V_…` and delete them. Earlier versions could write them into the file (#3972).
- **Java programs that compile the same network again** after likelihood evidence: check their answers (#3967).

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-{{core}}.zip` below and unzip it.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. To add a plug-in, unzip its ZIP into the `plugins/` folder of the unzipped download. Some plug-ins need another plug-in too; the table below lists them.

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.org/unbbayes/get-started/install/).

## Version numbers

UnBBayes numbers each component `major.features.bugs`, counted since its first release. Core {{core}} has {{features}} new features ({{feature_first}}–{{feature_last}}) since 4.22.18 (the patch number restarts at each new feature); they are listed in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt).

## What's new

- **A node can be a number** (#2804). *Values*, beside the name, changes a node with states into a number and back. You say how it is spread with an average and a standard deviation, one line for each case, and a formula can use the numbers above it. After **Compile**, its card shows a curve and the average. Follow the tutorial [Build a network with a number in it](https://unbbayes.org/unbbayes/tutorials/numeric-nodes/), or read the guide, [Numeric nodes](https://unbbayes.org/unbbayes/user-guide/numeric-nodes/).
- **Enter what you measured** (#2804). Double-click a number in the compiled window, and say that it is 88, or from 80 to 92. The sign ≈ stands wherever an answer is close and not exact.
- **An example to start with** (#3600). **File > Open Example** has *Machine temperature*, the network of the tutorial.
- **Undo in the compiled window** (#2804). **Undo** and **Redo** also take back and repeat changes of the evidence.
- **Calculated tables stay right while you edit** (#3483). If you rename a state or invert an arc, the tables that depend on it are calculated again in the same step, or the window refuses the change and says why.
- **Only the junction tree calculates a number** (#3847). The other algorithms refuse such a network with a message.
- **A network learned from a file keeps a note of it** (#3408): the names of the columns and a random number, never the file's name or its data.

## Fixed

- **Influence diagrams with several decisions** (#3531, #3528, #3520, #3490, #3488). A utility could be left out, an impossible option could look like the best one, and the probabilities of a node could add up to less than 100 %. When a number can't be right yet, the window shows `?` and says what to do.
- **Netica files whose nodes have names and number ranges** open with the right states (#4118). Each state was added twice, and the nodes below could show wrong answers. A message now says that the ranges are left out, and another one names evidence in the file that UnBBayes doesn't read.
- **You can rule out one option of a decision** and leave the others open (#3675). A utility with no connection to a decision counts now (#3491).
- **New probabilities on several nodes** end on the numbers you typed, also after other evidence changes (#3494, #3804). If no probabilities fit all of them, a message names them.
- **Adding or removing a state or an option** keeps the numbers in the tables below (#4015).
- **Back in edit mode, the panel shows the selected node** (#4084). The name of one node could stand above the table of another, so typed numbers changed the wrong node.
- **The keyboard stays where you type** when the drawing area below scrolls or gets another height (#4130). It went to the drawing area, and the next *Backspace* or *Delete* deleted the selected node.
- **The node that likelihood evidence adds** is gone in edit mode and never saved (#3972).
- **The newest version of a plug-in loads,** whichever plug-ins folder it is in (#3421).
- **Bounds** change together with the probabilities, with **Propagate evidence** (#2867).
- **Networks with a node that has very many children** compile faster (#2617).

## For developers

- **On Maven Central shortly after this release:** `org.unbbayes:unbbayes:{{core}}`.
- The new package `unbbayes.prs.bn.numeric` has the types, distributions and formulas of numeric nodes (#2803). See [Ask about a number with the API](https://unbbayes.org/unbbayes/tutorials/numeric-nodes-api/).
- An algorithm says with `IInferenceAlgorithm.canCalculateDistributions()` whether it is right for a network with a number. The default is `false` (#3847).
- `JunctionTreeAlgorithm.run()` removes the nodes that likelihood evidence added, so you no longer have to call `clearVirtualNodes()` first (#3967).
- With `JeffreyRuleLikelihoodExtractor`, `propagate()` fits the new probabilities of all nodes together, and throws `NewProbabilitiesException` if they don't fit (#3494).
- The new action `set_distribution` makes a node a number (#2803). AI assistants get it with the MCP server's next release.

Every change, and all the API changes, are in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt).

## Plug-ins in this release

The 26 plug-in ZIPs below were installed together in one copy of this download, and all of them load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.org/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

## Known limits

- **Files with numbers in an older version.** An UnBBayes before {{core}} opens such a file as a network with states, and loses the numbers if it saves it.
- **The sampling windows** (*Logic Sampling*, *Gibbs Sampling* and *Likelihood Weighting Sampling*) accept a network with a number, while the other algorithms refuse it. They write a number as the calculation step it falls in, such as `65..67.05`, and not as a single value (#4061).
- **Small hills in a curve.** Before any evidence, the curve of a number below another number can show a small hill at each end that isn't there. The average and the range of 9 of 10 cases are not read from the curve (#4077).
- **Shapes of a number.** The lines under *Distribution* know two, *Normal* and *Uniform*. A probability for each interval has no fields yet: write it as a text, for example `bins { 0..30: 0.2, 30..100: 0.8 }`. The nodes below can then only compare the number with an end of an interval, such as 30. Otherwise the text is refused. A node with states below a number gets its chances by limits or from a table of its own, and not by a curve.
- **Very improbable evidence.** An influence diagram may give no answer for many findings that are very improbable together. A message says so (#2923).
- After findings were made permanent (`JunctionTreeAlgorithm.setAsPermanentEvidence`) in a network with extreme tables, more later findings get that message than in 4.51.0. None of the answers given was wrong (#2923).
- **Java programs with the incremental junction tree plug-in:** in a network of more than 100 nodes, the probabilities can be wrong, without a message, when the program enters evidence and compiles again later. Call `setDynamicJunctionTreeNetSizeThreshold(Integer.MAX_VALUE)` before the first `run()`; then it always compiles from scratch. The program's own window isn't affected (#3923).
- The LPE and MarkovEngine plug-ins show no message when the findings can't all be true (#2923).
- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server; the tutorials show how to set them up (#511, #606).

## Em português

### Confira o seu trabalho

- **Diagramas de influência:** com várias decisões, ou com evidências enquanto uma decisão está em aberto, compile de novo e veja as utilidades esperadas. Antes elas podiam estar erradas, também sem nenhuma mensagem.
- **Novas probabilidades em um nó** (*Use soft evidence instead of likelihood evidence*): com vários nós assim, ou com outra evidência informada depois, as respostas mudam. Os nós agora terminam nos números que você digitou.
- **Arquivos do Netica (`.dne`) com faixas de números** (`levels`): se um nó também tem nomes para os estados, ou um limite escrito como `1e+06`, abra de novo o arquivo original e veja os nós abaixo dele. Antes, as respostas deles podiam estar erradas, sem nenhuma mensagem. Uma rede que você salvou de um arquivo assim em outro formato continua com a tabela errada (#4118).
- **Arquivos salvos depois de uma evidência de verossimilhança:** procure nós com nome `V_…` e exclua-os. As versões anteriores podiam gravá-los no arquivo (#3972).
- **Programas Java que compilam a mesma rede de novo** depois de uma evidência de verossimilhança: confira as respostas (#3967).

### Limites conhecidos

- **Arquivos com números em uma versão anterior.** Um UnBBayes anterior ao {{core}} abre um arquivo com números como uma rede com estados, e perde os números se o salvar.
- **As janelas de amostragem** (*Amostragem lógica*, *Amostragem de Gibbs* e *Ponderação pela verossimilhança*) não recusam uma rede com um número, ao contrário dos outros algoritmos. Elas escrevem um número como o passo de cálculo em que ele cai, por exemplo `65..67.05`, e não como um valor único (#4061).
- **Pequenos morros em uma curva.** Antes de qualquer evidência, a curva de um número abaixo de outro número pode mostrar em cada extremo um pequeno morro que não existe. A média e o intervalo de 9 de 10 casos não são lidos da curva (#4077).
- **Formas de um número.** As linhas em *Distribuição* conhecem duas, *Normal* e *Uniforme*. Uma probabilidade para cada intervalo ainda não tem campos: escreva-a como texto, por exemplo `bins { 0..30: 0.2, 30..100: 0.8 }`. Os nós abaixo só podem então comparar o número com um extremo de um intervalo, por exemplo 30. Caso contrário, o texto é recusado. Um nó com estados abaixo de um número recebe as chances por limites ou de uma tabela própria, e não por uma curva.
- **Evidências muito improváveis.** Muitas evidências que juntas são muito improváveis podem ficar sem resposta em um diagrama de influência. Uma mensagem avisa (#2923).
- Depois que evidências se tornam permanentes (`JunctionTreeAlgorithm.setAsPermanentEvidence`) em uma rede com tabelas extremas, mais evidências posteriores recebem essa mensagem do que na versão 4.51.0. Nenhuma das respostas dadas estava errada (#2923).
- **Programas Java com o plug-in da árvore de junção incremental:** em uma rede com mais de 100 nós, as probabilidades podem sair erradas, sem aviso, quando o programa insere evidência e compila de novo depois. Chame `setDynamicJunctionTreeNetSizeThreshold(Integer.MAX_VALUE)` antes do primeiro `run()`; assim, ele sempre compila do zero. A janela do programa não é afetada (#3923).
- Os plug-ins LPE e MarkovEngine não mostram mensagem quando as evidências não podem ser todas verdadeiras (#2923).

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
