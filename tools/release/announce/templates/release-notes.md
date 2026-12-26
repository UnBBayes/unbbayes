**In UnBBayes {{core}}, Netica files (`.dne`) give the right answers.** It enters the evidence that such a file was saved with, and it no longer takes a saved result for a table, so **some answers change**. It follows 4.53.0 (December 2026).

- **What's new, in full:** [What's new in {{core}}](https://unbbayes.org/unbbayes/project/whats-new/{{core}}/) (English) and [Novidades da versão {{core}}](https://unbbayes.org/unbbayes/pt/novidades/{{core}}/) (Português).
- **Start here:** what UnBBayes reads from a [Netica file](https://unbbayes.org/unbbayes/reference/file-formats/#netica-dne) ([em português](https://unbbayes.org/unbbayes/pt/referencia-formatos/#netica-dne)).

## Check your own work

- **Netica files (`.dne`) with a node that has no table:** open the original file again. Earlier versions took the result that Netica had saved beside the node (`belief`) as its table, without a message, and the answers could be wrong. A network that you saved from such a file with an earlier version keeps the wrong table, also as `.dne`. Start again from the file that Netica saved (#4140).
- **Such a node with an equation:** UnBBayes doesn't read equations. A message names the node, and you fill in its table (#4140).
- **Netica files saved with evidence:** the first **Compile** now enters it, so the numbers are not those of 4.53.0. For the numbers without evidence, use **Undo** or **Reset** (#4119).

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-{{core}}.zip` below and unzip it.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. To add a plug-in, unzip its ZIP into the `plugins/` folder of the unzipped download. Some plug-ins need another plug-in too; the table below lists them.

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.org/unbbayes/get-started/install/).

## Version numbers

UnBBayes numbers each component `major.features.bugs`, counted since its first release. Core {{core}} has {{features}} new features ({{feature_first}}–{{feature_last}}) since 4.22.18 (the patch number restarts at each new feature); they are listed in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt).

## What's new

- **The evidence of a Netica file counts** (#4119). The first **Compile** after opening enters the states, the options of decisions, the likelihoods and the measured values that the file was saved with. The line below the network says how many. After that it is evidence like any other: **Undo** and **Reset** take it back. The guide lists the forms: [Netica DNE](https://unbbayes.org/unbbayes/reference/file-formats/#netica-dne).
- **More Netica files open** (#4119): nodes made from templates, states that have only numbers, the lines of a node in any order, and `@imposs` and `@undef` in a table.
- **Decisions that don't depend on each other** (#4120). An influence diagram no longer needs an arc between two decisions when their order makes no difference. When it can make one, the message names the two decisions and says which arc gives their order.
- **Text mode shows the messages about the file** beside its output, on the error stream (#4119).

## Fixed

- **A Netica node without a table** gets the same probability for every state, as in Netica, and a message names it (#4140).
- **A Netica table with too few or too many values** is refused, and the message names the node and the line (#4119). Before, the file opened with zeros in the table, or ended in a Java error.
- **The messages about Netica files** are in Portuguese too (#4119).

## For developers

- `BaseIO.getEvidence()` gives the evidence that the last file has beside its network. A reader enters nothing itself: call `FileEvidence.enter(network)` after you have compiled the network, then `propagate()` (#4119).
- `LoadWarning.DNE_PROBS_MISSING` is now one warning for all nodes without a table, with other arguments. `DNE_EQUATION_ONLY` and `DNE_PROBS_UNDEFINED` are new (#4140, #4119).
- `unbbayes.prs.id.DecisionOrder` gives the order of the decisions, or the two whose order is missing (#4120).
- **For influence diagrams, call `JunctionTreeAlgorithm.run()`.** The deprecated `ProbabilisticNetwork.compile()` can give wrong expected utilities, without a message (#4148).

Every change, and all the API changes, are in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt).

## Plug-ins in this release

The 26 plug-in ZIPs below were installed together in one copy of this download, and all of them load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.org/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

## Known limits

- **Netica files that don't open,** each with a message: a network over time (`delays`, #1178), a number that has no ranges, a table of more than 10 million values, and more than 10,000 states without names (`numstates`) (#4119).
- **Who enters the evidence of a Netica file:** the network window. MCP clients get it with the next MCP release, 1.4.0. Text mode doesn't count it and says so, and the web version doesn't count it yet (#4119).
- **Likelihood Weighting** doesn't notice evidence that is impossible, also when it comes from a file. It then shows numbers, or `NaN`, without a message (#4153).
- **MEBN, when it isn't known which object something is linked to,** such as a flight's destination: MEBN treats all candidates as equally likely, even if the model says otherwise, and what was observed behind the link doesn't change the answer about it. Such answers can be wrong, without a message. If you know the link, enter it as a finding (#4172).
- **Files with numbers in an older version.** An UnBBayes before 4.53.0 opens such a file as a network with states, and loses the numbers if it saves it.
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

- **Arquivos do Netica (`.dne`) com um nó sem tabela:** abra de novo o arquivo original. As versões anteriores usavam como tabela o resultado que o Netica tinha salvado junto do nó (`belief`), sem nenhuma mensagem, e as respostas podiam estar erradas. Uma rede que você salvou de um arquivo assim com uma versão anterior continua com a tabela errada, também como `.dne`. Comece de novo do arquivo que o Netica salvou (#4140).
- **Um nó assim com uma equação:** o UnBBayes não lê equações. Uma mensagem diz qual é o nó, e você preenche a tabela dele (#4140).
- **Arquivos do Netica salvos com evidências:** agora o primeiro **Compilar** as insere, e por isso os números não são os da 4.53.0. Para ver os números sem evidências, use **Desfazer** ou **Reiniciar** (#4119).

### Limites conhecidos

- **Arquivos do Netica que não abrem,** cada um com uma mensagem: uma rede ao longo do tempo (`delays`, #1178), um número sem faixas, uma tabela com mais de 10 milhões de valores, e mais de 10.000 estados sem nome (`numstates`) (#4119).
- **Quem insere as evidências de um arquivo do Netica:** a janela da rede. Os clientes MCP as recebem com a próxima versão do servidor MCP, a 1.4.0. O modo texto não as conta e avisa, e a versão web ainda não as conta (#4119).
- **A ponderação pela verossimilhança** não percebe evidências impossíveis, também quando elas vêm de um arquivo. Ela então mostra números, ou `NaN`, sem nenhuma mensagem (#4153).
- **MEBN, quando não se sabe a qual objeto algo está ligado,** por exemplo o destino de um voo: o MEBN trata todos os candidatos como igualmente prováveis, mesmo que o modelo diga outra coisa, e o que foi observado depois da ligação não muda a resposta sobre ela. Essas respostas podem estar erradas, sem nenhuma mensagem. Se você sabe qual é a ligação, insira-a como evidência (#4172).
- **Arquivos com números em uma versão anterior.** Um UnBBayes anterior ao 4.53.0 abre um arquivo com números como uma rede com estados, e perde os números se o salvar.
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
