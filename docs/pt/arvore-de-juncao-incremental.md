# Escolher a árvore de junção incremental

Para responder perguntas, o UnBBayes primeiro *compila* a rede numa árvore de junção. Para uma rede grande que
você edita e recompila com frequência, o plug-in *incrementalJT* acrescenta a **árvore de junção incremental**:
depois de uma edição pequena, ela tenta reaproveitar a árvore de junção da compilação anterior em vez de montar
uma nova. Ela faz isso só em redes com mais de 100 nós. Esta página a escolhe no editor e compila uma rede de 135
nós. Leva uns cinco minutos.

*In English: [Choose the incremental junction tree](../tutorials/incremental-junction-tree.md).
Em código Java, onde o reaproveitamento funciona hoje (em inglês):
[The incremental junction tree with the API](../tutorials/incremental-junction-tree-api.md).*

!!! warning "No editor ela compila do zero toda vez"
    No editor, a árvore de junção incremental não consegue reaproveitar a árvore de junção anterior: cada
    compilação tenta, falha e monta uma nova sem avisar
    ([#582](https://github.com/UnBBayes/unbbayes/issues/582)). Assim ela dá as mesmas probabilidades da árvore de
    junção comum, em mais ou menos o mesmo tempo. O reaproveitamento funciona em código Java; veja
    [o tutorial da API](../tutorials/incremental-junction-tree-api.md).

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md), que mostra como abrir e compilar uma rede. Os nomes de menus e
botões abaixo são os da interface em português; entre parênteses, os da interface em inglês.

<!-- tutorial-test: unbbayes.docs.IncrementalJunctionTreePageTest -->
<!-- The test compiles examples/bn/net/Pathfinder.net with the incremental junction tree, as the editor does, and
     checks the table of this page and of docs/tutorials/incremental-junction-tree.md against it and against the
     ordinary junction tree (#419, #443). -->

!!! success "Verificado por um teste"
    Cada número desta página é recalculado a partir de `Pathfinder.net` a cada build por
    [`IncrementalJunctionTreePageTest`](../../modules/unbbayes.prs.bn.incrementalJT/src/test/java/unbbayes/docs/IncrementalJunctionTreePageTest.java):
    o que você vê é o que o UnBBayes calcula.

## Instale o plug-in

Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.bn.incrementalJT-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua pasta do UnBBayes.
Inicie o UnBBayes de novo. O plug-in não acrescenta menus: acrescenta um algoritmo ao diálogo **Opções Globais**
da janela de uma rede (passo 2).

## 1. Abra uma rede grande

O zip da versão não inclui o exemplo. Baixe o `Pathfinder.net` do GitHub
([arquivo bruto](https://raw.githubusercontent.com/UnBBayes/unbbayes/v4.48.85/examples/bn/net/Pathfinder.net), ou a
[página do arquivo](https://github.com/UnBBayes/unbbayes/blob/v4.48.85/examples/bn/net/Pathfinder.net) e o botão de download), escolha **Arquivo > Abrir...** (*File > Open...*) e abra-o de
onde você o salvou. O
*Pathfinder* é um sistema especialista para doenças dos linfonodos: o nó `Fault` é o diagnóstico, com mais de 70
doenças possíveis, e a maioria dos outros 134 nós são coisas que um patologista vê ao microscópio.

## 2. Escolha a árvore de junção incremental

1. Na barra de ferramentas da janela da rede, clique em **Opções Globais** (*Global Option*, o ícone de
   engrenagem; passe o mouse sobre os botões para ver os nomes).
2. Na aba **Algoritmo de Inferência** (*Inference Algorithm*), escolha **Árvore de Junção (incremental)**
   (*Junction tree (incremental)*). Ela não tem parâmetros.
3. Clique em **Confirmar** (*Confirm*).

![O diálogo Opções Globais com Árvore de Junção (incremental) escolhida](../assets/tutorials/incremental-junction-tree-pt/light/01-algorithm.png#only-light)
![O diálogo Opções Globais com Árvore de Junção (incremental) escolhida](../assets/tutorials/incremental-junction-tree-pt/dark/01-algorithm.png#only-dark)

## 3. Compile

Clique em **Compilar árvore de junção** (*Compile Bayesian Network*) na barra de ferramentas.

![O Pathfinder compilado: a árvore de evidências à esquerda, os nós com suas probabilidades à direita](../assets/tutorials/incremental-junction-tree-pt/light/02-compiled.png#only-light)
![O Pathfinder compilado: a árvore de evidências à esquerda, os nós com suas probabilidades à direita](../assets/tutorials/incremental-junction-tree-pt/dark/02-compiled.png#only-dark)

As probabilidades são as da árvore de junção comum. Na árvore de evidências, por exemplo:

| Nó | Estado | Probabilidade |
|---|---|---|
| HIV_ST | Negative | 88,47 % |
| PI | Absent | 53,57 % |
| SINUSES | Completely_obliterated | 66,02 % |

Agora você pode inserir evidências como em [Sua primeira rede bayesiana](primeira-rede.md), voltar ao modo de
edição, mudar a rede e compilar de novo. No editor, cada compilação monta uma árvore de junção nova (veja o
quadro no início).

## Problemas conhecidos

- [#582](https://github.com/UnBBayes/unbbayes/issues/582): no editor, a árvore de junção incremental nunca
  reaproveita a árvore de junção anterior; ela compila do zero toda vez.
- [#578](https://github.com/UnBBayes/unbbayes/issues/578): quando ela reaproveita (em código Java), uma tabela
  alterada, um arco novo ou um nó novo com pais davam probabilidades erradas. Corrigido no plug-in 1.0.4: agora
  ela compila do zero depois dessas edições.
- [#532](https://github.com/UnBBayes/unbbayes/issues/532): o diálogo **Opções Globais** corta o nome do algoritmo e
  lista os algoritmos numa ordem diferente a cada vez.

## Próximos passos

- [The incremental junction tree with the API](../tutorials/incremental-junction-tree-api.md) (em inglês): o
  reaproveitamento, em código Java.
