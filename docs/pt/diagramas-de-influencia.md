# Diagramas de influência

Um diagrama de influência acrescenta decisões e utilidades a uma rede bayesiana. O UnBBayes edita e
compila diagramas de influência na mesma janela das redes bayesianas e mostra a *utilidade esperada* de
cada opção de cada decisão. Esta página percorre o exemplo do comprador de carro que vem com o UnBBayes e
depois mostra como montar um diagrama.

*In English: [Influence diagrams](../user-guide/influence-diagrams.md).*

Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em
inglês.

!!! note "Capturas de tela pendentes (novo visual)"
    Esta página descreve o editor do `main`. As capturas de tela serão adicionadas quando o novo visual for
    integrado; as cores e formas dos nós de decisão e de utilidade podem mudar com ele
    ([#79](https://github.com/UnBBayes/unbbayes/issues/79)).

<!-- The numbers on this page are the same as on user-guide/influence-diagrams.md and are checked by
     src/test/java/unbbayes/docs/InfluenceDiagramPageTest.java. Change both pages and the test together. -->

## Os três tipos de nó

| Nó | Desenhado como (no `main`) | Estados | Tabela |
|---|---|---|---|
| Nó de **probabilidade** (variável probabilística) | elipse amarela | os valores possíveis | probabilidades dados os pais |
| Nó de **decisão** | retângulo laranja | as opções | nenhuma: uma lista das opções |
| Nó de **utilidade** | losango ciano | nenhum | um valor de utilidade para cada combinação dos estados dos pais |

O significado de um arco depende de onde ele chega:

- Um arco **que chega a um nó de probabilidade** é uma dependência probabilística, como numa rede
  bayesiana.
- Um arco **que chega a um nó de decisão** é um *arco de informação*: o pai é conhecido quando a decisão é
  tomada.
- Um arco **que chega a um nó de utilidade** diz de quais nós a utilidade depende.

As decisões são tomadas numa ordem fixa, e os arcos precisam mostrá-la: deve haver um caminho dirigido que
passe por todos os nós de decisão (no exemplo, `D1` → `D2` → `D3`). Se não houver, a compilação para com o
erro *Não existe ordenação das variáveis de decisão* (*There is no ordenation of the decision variables*).

## O exemplo do comprador de carro

Abra [`examples/bn/net/car_buyer.net`](../../examples/bn/net/car_buyer.net) (**Arquivo > Abrir...**). Um
comprador pode testar um carro usado antes de comprá-lo. Selecione um nó para ver seu nome e sua descrição
(em inglês no arquivo):

| Nó | Descrição | Tipo | Estados |
|---|---|---|---|
| `D1` | T1: Do test 1? (fazer o teste 1?) | decisão | `no test`, `steering`, `fuel/elect`, `transmission` |
| `C5` | R1: Test 1 result (resultado do teste 1) | probabilidade | `no result`, `no defect`, `one defect`, `two defect` |
| `D2` | T2: Do test 2? (fazer o teste 2?) | decisão | `no test`, `differential` |
| `C6` | R2: Test 2 result (resultado do teste 2) | probabilidade | `no result`, `no defect`, `one defect` |
| `D3` | B: Buy it? (comprar?) | decisão | `do not buy`, `buy`, `buy guaranteed` |
| `C7` | CC:Condition (estado do carro) | probabilidade | `peach` (bom, 80%), `lemon` (ruim, 20%) |
| `U4` | V:Profit (lucro) | utilidade | |

O comprador escolhe primeiro um teste (`D1`) e vê o resultado (`C5`); depois escolhe se faz um segundo teste
(`D2`) e vê o resultado (`C6`); por fim decide se compra (`D3`). O estado do carro (`C7`) nunca é observado
diretamente. `U4` dá o lucro para cada combinação de `D1`, `D2`, `D3` e `C7`: por exemplo, comprar um carro
bom sem teste rende 60 e comprar um carro ruim perde 100; cada teste tem um custo.

Os nós se sobrepõem neste arquivo: arraste-os, ou maximize a janela.

### Leia as tabelas

- Selecione `D1`: a aba **Tabela** lista as quatro opções, sem números.
- Selecione `U4`: a tabela tem uma linha, **Utilidade**, e uma coluna para cada combinação dos estados dos
  pais, que aparecem nas linhas de cabeçalho, como numa tabela de probabilidades.
- Selecione `C5`: uma tabela de probabilidades, com uma coluna para cada combinação de `D1` e `C7`. Com
  `no test`, o resultado é sempre `no result`.

## Compile e leia as utilidades esperadas

Clique em **Compilar árvore de junção** (*Compile Bayesian Network*). Na árvore de evidências, à esquerda:

- **Os nós de decisão mostram a utilidade esperada de cada opção**, não uma porcentagem. Para `D1`:

    | Opção de `D1` | Utilidade esperada |
    |---|---|
    | no test | 28 |
    | steering | 32.6 |
    | fuel/elect | 32.87 |
    | transmission | **42.8** |

    O melhor primeiro passo é testar a transmissão: o lucro esperado, 42,8, supõe que as decisões
    seguintes também serão tomadas da melhor forma, conhecendo os resultados vistos até lá.

- **Os nós de probabilidade mostram probabilidades** em porcentagem, como numa rede bayesiana: `C7` mostra
  `peach: 80` e `lemon: 20`. Antes de você inserir uma decisão, as opções contam como igualmente prováveis;
  por isso `C5` mostra `no result: 25`: uma das quatro opções de `D1` não dá resultado.
- **Os nós de utilidade não aparecem.**

Leia apenas as utilidades esperadas da **próxima** decisão. Os números mostrados para as decisões seguintes
(`D2`, `D3`) antes de você inserir as decisões e os resultados anteriores não são os valores para decidir.

## Siga as decisões

Insira cada decisão e cada resultado observado como evidência e propague, na ordem em que acontecem:

1. Sob `D1`, dê um **duplo clique** em `transmission`. A opção mostra `**` até você propagar. Clique em
   **Propagar as evidências** (*Propagate evidence*, Ctrl + P). `D1` passa a mostrar 42.8 para
   `transmission` e 0 para as outras opções, e `C5` mostra a chance de cada resultado: `no defect` 80,
   `one defect` 20.
2. Suponha que o teste não encontre defeito. Sob `C5`, dê um duplo clique em `no defect` e propague. `D2`
   mostra as utilidades esperadas da segunda decisão, e agora o carro é mais provavelmente bom (`C7`:
   `peach` 90).
3. Sob `D2`, dê um duplo clique em `differential` e propague. Sob `C6`, dê um duplo clique no resultado do
   segundo teste e propague. `D3` mostra a utilidade esperada de cada opção de compra.

| Depois de | Próxima decisão | Utilidades esperadas |
|---|---|---|
| `D1` = transmission, `C5` = no defect | `D2` | no test 34, **differential 44** |
| `D1` = transmission, `C5` = one defect | `D2` | **no test 38**, differential 18 |
| … `D2` = differential, `C6` = no result | `D3` | do not buy −14, **buy 46**, buy guaranteed 6 |
| … `D2` = differential, `C6` = no defect | `D3` | do not buy −14, buy −114, **buy guaranteed 26** |

**Reiniciar as crenças** (*Reset beliefs*, Ctrl + R) remove todas as decisões e resultados inseridos, como
numa rede bayesiana.

Num nó de decisão só o duplo clique funciona. Clicar com o botão direito num estado de decisão (o gesto da
evidência de verossimilhança nos nós de probabilidade) mostra um erro no `main`
([#291](https://github.com/UnBBayes/unbbayes/issues/291)).

## Monte um diagrama de influência

Numa rede nova (**Arquivo > Novo... > BN**):

1. Clique em **Inserir variavel de decisão** (*Insert decision variable*) e depois na área de desenho. O
   nó novo recebe o nome `D` seguido de um número (por exemplo `D2`) e tem uma opção, `Ação 0` (`Action 0`
   na interface em inglês). Com o nó selecionado, **+** (**Adicionar estado**) acrescenta `Ação 1`,
   `Ação 2`, ...; renomeie as opções na tabela, como os estados.
2. Clique em **Inserir variável de utilidade** (*Insert utility variable*) e depois na área de desenho. O
   nó novo recebe o nome `U` seguido de um número e tem uma tabela de uma célula, **Utilidade**.
3. Acrescente nós de probabilidade com **Inserir variável de probabilidade**, como numa rede bayesiana.
4. Com **Inserir Arco**, desenhe arcos dos nós de que a utilidade depende até o nó de utilidade, dos nós
   conhecidos antes de uma decisão até essa decisão, e entre as decisões, na ordem em que são tomadas.
5. Selecione o nó de utilidade e preencha a tabela: dê um duplo clique numa célula, digite o valor e tecle
   **Enter**. As utilidades podem ser qualquer número, inclusive negativo.
6. Clique em **Compilar árvore de junção**.

Por exemplo, um nó de probabilidade `C1` (estados `false` e `true`; a tabela padrão, `false` = 1) e uma
decisão `D2` (`Ação 0`, `Ação 1`), ambos pais de um nó de utilidade `U3` com as utilidades 10 (`Ação 0`,
`false`), −5 (`Ação 0`, `true`), 0 (`Ação 1`, `false`) e 3 (`Ação 1`, `true`), compilam para `Ação 0: 10`
e `Ação 1: 0`.

## Salvar e abrir

Os diagramas de influência são salvos com os nós de decisão e de utilidade no formato `.net` e no XMLBIF;
o leitor de `.dne` (Netica) do `main` lê só os nós de probabilidade. Veja
[File formats](../reference/file-formats.md) (em inglês). Diagramas de influência em `.dne` estão num pull
request aberto ([#90](https://github.com/UnBBayes/unbbayes/pull/90)).

## Pela linha de comando

O modo texto imprime as utilidades esperadas dos nós de decisão como probabilidades, um valor por opção
(veja as [opções de linha de comando](instalar.md#opções-de-linha-de-comando)):

```sh
java -jar unbbayes-4.22.18.jar -n examples/bn/net/car_buyer.net
```

```text
D1=28.0,32.6,32.866722,42.800003
D2=34.800003,38.8
D3=0.0,28.0,24.0
C5=0.25,0.56666654,0.16666678,0.016666666
C6=0.955,0.032222204,0.012777801
C7=0.8,0.20000002
```

As decisões entram no arquivo de evidências como qualquer evidência. Um estado cujo nome tem espaço deve ser
dado pelo índice (1 é o primeiro estado), porque o arquivo de evidências não consegue nomeá-lo
([#292](https://github.com/UnBBayes/unbbayes/issues/292)):

```text title="evidencias.txt"
D1: transmission
# C5 = no defect, o segundo estado
C5: 2
```

```sh
java -jar unbbayes-4.22.18.jar -n examples/bn/net/car_buyer.net -i evidencias.txt -q D2
```

```text
D2=34.0,44.000004
```

Em Java, os nós de decisão são `unbbayes.prs.id.DecisionNode`; depois de compilar com o algoritmo da árvore
de junção, `getMarginalAt(i)` devolve a utilidade esperada da opção `i`. Veja
[Using UnBBayes as a library](../developer/library.md) (em inglês).

## Problemas conhecidos

- Depois de qualquer evidência, a probabilidade da evidência de um diagrama de influência é 0, e as
  probabilidades dos nós de probabilidade podem não estar normalizadas
  ([#193](https://github.com/UnBBayes/unbbayes/issues/193)).
- Clicar com o botão direito num estado de decisão mostra um erro
  ([#291](https://github.com/UnBBayes/unbbayes/issues/291)).
- A avaliação da rede ([Evaluating a network](../user-guide/evaluation.md), em inglês) não funciona em
  diagramas de influência: para com um erro ([#306](https://github.com/UnBBayes/unbbayes/issues/306)).
