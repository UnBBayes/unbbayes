# O que editar faz com as tabelas

Excluir, recortar e colar mudam mais do que os nós que você seleciona. Uma tabela tem uma linha por estado
do nó e uma coluna por combinação dos estados dos pais; quando um pai some, as colunas dele também. Esta página
diz o que acontece, na rede da clínica de doenças do tórax (a *Chest Clinic*). Os nomes de menus são os da
interface em português: **Editar > Recortar, Copiar, Colar, Excluir, Desfazer**.

*In English: [The Bayesian network editor](../user-guide/editor.md#what-editing-does-to-your-tables).*

Cada item abaixo é fixado por um teste de
[`EditNetworkIntegrityTest`](https://github.com/UnBBayes/unbbayes/blob/main/src/test/java/unbbayes/gui/EditNetworkIntegrityTest.java),
com o nome entre parênteses.

## Copiar e colar

Ctrl+C copia os nós selecionados, Ctrl+X recorta, Ctrl+V cola, Ctrl+A seleciona todos: copiar `A` e colar
dá um nó `A_1`. Os nós colados mantêm os arcos entre eles e as tabelas. Um nó copiado sozinho mantém o arco
para um pai que ainda está na rede (`copyingANodeKeepsItsLinkToAParentThatIsStillThere`).

## Os quatro casos

- **Excluir ou recortar um nó: os arcos dele somem, e os filhos que ficam ganham uma tabela com médias.**
  Cada filho perde esse pai. A tabela dele é reescrita, não mantida: cada coluna da tabela nova é a média simples das
  colunas antigas, uma para cada estado do pai removido, e continua somando 1. Excluir *Smoker* deixa
  *Bronchitis* com uma coluna só, `0,3; 0,467; 0,233`, a média das três colunas antigas; os outros nós mantêm
  pais e tabelas (`deletingAParentLeavesItsChildrenWithAveragedTables`,
  `cuttingNodesRemovesThemAndRewritesTheTableOfTheNodeLeftBehind`). Excluir um nó do meio encolhe a tabela do
  filho do mesmo jeito (`deletingAMiddleNodeKeepsTheOtherLinksAndShrinksTheChildsTable`); excluir uma folha
  não muda mais nada (`deletingALeafChangesNothingElse`).
- **Colar um grupo recortado: os arcos e as tabelas dele voltam, mas não os arcos para nós que ficaram.**
  Recortar *Asia* e *Tuberculosis* e colar devolve os dois, ligados entre si, com as tabelas. Não liga
  *Tuberculosis* a *TuberculosisOrCancer* de novo, e esse nó fica com a tabela de médias que o recorte lhe
  deu (`cutThenPasteRestoresTheCutGroupButNotItsLinksToTheNodesLeftBehind`). Para recolocar esses arcos,
  desenhe-os ou use Desfazer (abaixo).
- **Colar depois de o pai da origem ter sido excluído: o vínculo cai, a tabela vira média e aparece um
  aviso.** Copie *LungCancer*, exclua *Smoker* e cole: o nó novo não tem pai, a tabela dele é a média das
  colunas antigas, e uma mensagem cita o nó e o pai que falta
  (`pastingAfterTheParentWasDeletedDropsTheLinkAveragesTheTableAndWarns`).
- **Desfazer devolve as tabelas antigas.** Depois de recortar ou excluir, **Editar > Desfazer** (Ctrl+Z)
  restaura a rede toda: os nós, os estados, os arcos e todas as tabelas
  (`undoAfterACutRestoresTheWholeNetwork`, `undoAfterADeleteRestoresTheWholeNetwork`). Se você excluir algo e
  notar que uma tabela mudou, use Desfazer para ter as tabelas antigas de volta.
