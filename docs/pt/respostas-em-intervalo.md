# Veja quão certa é uma resposta

Um número publicado muitas vezes vem como intervalo: "o exame encontra entre 85% e 95% dos casos". Escolha um número
de cada intervalo e a resposta parece exata, embora não seja. A partir da versão 4.51.0, o UnBBayes guarda os
intervalos e dá a **menor e a maior probabilidade** que eles permitem. Este tutorial lê esses limites no editor,
para um exame médico. Leva uns cinco minutos.

*In English: [See how sure an answer is](../tutorials/interval-answers.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md), que mostra como abrir uma rede, compilá-la e inserir evidências.
Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em inglês.

<!-- tutorial-test: unbbayes.docs.IntervalAnswersPageTest -->
<!-- The test opens the page's network, computes its probabilities and bounds, and checks the tables of this page
     and of docs/tutorials/interval-answers.md (#2587, #2589, #2856). -->

!!! success "Verificado por um teste"
    Cada número desta página é recalculado a partir de `DiseaseTest.net` a cada build por
    [`IntervalAnswersPageTest`](../../src/test/java/unbbayes/docs/IntervalAnswersPageTest.java): o que você vê é o
    que o UnBBayes calcula.

## A pergunta

Alguém recebe um resultado positivo no exame de uma doença. Qual a chance de ter a doença? Os números são conhecidos
só como intervalos:

| O que sabemos | Intervalo | Número na tabela |
|---|---|---|
| Pessoas que têm a doença | 0,5% a 2% | 1% |
| Casos que o exame encontra | 85% a 95% | 90% |
| Pessoas saudáveis com resultado positivo | 3% a 8% | 5% |

Os números foram inventados para este exemplo; não são orientação médica.

## 1. Abra o exemplo

1. Escolha **Arquivo > Abrir...** (*File > Open...*).
2. Vá à pasta `examples/bn/net/` da pasta do UnBBayes e abra `DiseaseTest.net`.
3. Clique no nó `Disease` para ver a tabela dele.

A rede tem dois nós: `Disease` (doença: `yes`, sim, e `no`, não) aponta para `Test` (exame: `positive`, positivo, e
`negative`, negativo). As tabelas têm um número em cada posição, como sempre. Os intervalos estão num segundo arquivo
da mesma pasta, `DiseaseTest.net.provenance.json`. Mantenha os dois arquivos juntos: sem o segundo, o UnBBayes não tem
os intervalos.

![A rede aberta no modo de edição: uma seta de Disease para Test, e a tabela de Disease com 0,01 e 0,99](../assets/tutorials/interval-answers-pt/light/01-open.png#only-light)
![A rede aberta no modo de edição: uma seta de Disease para Test, e a tabela de Disease com 0,01 e 0,99](../assets/tutorials/interval-answers-pt/dark/01-open.png#only-dark)

## 2. Compile

Clique no botão **Compilar rede bayesiana** (*Compile Bayesian Network*). Sob a árvore de evidências, à esquerda,
aparece um quadro novo, **Limites pelos intervalos das tabelas** (*Bounds from the tables' ranges*). Ele só aparece
para uma rede salva com intervalos. Ao lado de **Nó:** (*Node:*), escolha o nó que interessa.

Antes de qualquer evidência:

| Antes da evidência | Probabilidade | Menor | Maior |
|---|---|---|---|
| Disease = yes | 1,00 % | 0,50 % | 2,00 % |
| Test = positive | 5,85 % | 3,41 % | 9,74 % |

![Modo compilado: sob a árvore de evidências, os limites de Disease antes da evidência, yes de 0,50% a 2,00%](../assets/tutorials/interval-answers-pt/light/02-compiled.png#only-light)
![Modo compilado: sob a árvore de evidências, os limites de Disease antes da evidência, yes de 0,50% a 2,00%](../assets/tutorials/interval-answers-pt/dark/02-compiled.png#only-dark)

## 3. Informe o resultado positivo

1. Na árvore de evidências, dê um duplo clique no estado `positive` de `Test`.
2. Clique em **Propagar as evidências** (*Propagate evidence*). Os limites mudam já no duplo clique, mas as
   probabilidades esperam esse botão; propague antes de comparar.
3. Ao lado de **Nó:**, escolha `Disease`, se ainda não estiver escolhido.

| Test = positive | Probabilidade | Menor | Maior |
|---|---|---|---|
| Disease = yes | 15,38 % | 5,07 % | 39,26 % |
| Disease = no | 84,62 % | 60,74 % | 94,93 % |

![Depois de Test = positive: Disease = yes com 15,38%, e os limites, 5,07% a 39,26%](../assets/tutorials/interval-answers-pt/light/03-positive.png#only-light)
![Depois de Test = positive: Disease = yes com 15,38%, e os limites, 5,07% a 39,26%](../assets/tutorials/interval-answers-pt/dark/03-positive.png#only-dark)

**15,38% parece preciso, mas os intervalos permitem qualquer valor entre cerca de 5% e cerca de 39%.** Mesmo na ponta
mais alta, é mais provável não ter a doença do que ter. Essa conclusão vale para quaisquer números dentro dos
intervalos.

A linha sob os limites diz como eles foram calculados: **Exato: todos os cantos dos intervalos foram testados (8).**
Cada um dos três intervalos tem duas pontas, o que dá 2 × 2 × 2 = 8 combinações. Acima de 4.096 combinações, o
UnBBayes não testa todas. Nesse caso ele diz **Externo** e dá um intervalo que com certeza contém o verdadeiro, mas
pode ser mais largo.

## 4. Experimente um resultado negativo

Dê um duplo clique no estado `negative` de `Test` e clique de novo em **Propagar as evidências**.

| Test = negative | Probabilidade | Menor | Maior |
|---|---|---|---|
| Disease = yes | 0,11 % | 0,03 % | 0,33 % |

Aqui a resposta é bem mais certa: sejam quais forem os números verdadeiros, a doença é muito improvável.

## Use com a sua rede

O editor mostra os limites, mas ainda não registra intervalos. Há dois jeitos de registrá-los:

- **Num chat com IA**, com o [servidor MCP do UnBBayes](guia-mcp.md). Peça ao assistente que monte a rede, registre o
  intervalo de cada tabela e salve. Por exemplo: "Use o UnBBayes. O exame encontra entre 85% e 95% dos casos. Registre
  esse intervalo na tabela e salve a rede." Depois abra o arquivo `.net` salvo no UnBBayes 4.51.0 ou mais novo e siga
  esta página. A partir da versão 1.3.0, o próprio servidor também
  responde com limites: veja o [passo 9 do tutorial dele](tutorial-mcp.md#9-quão-certa-é-a-resposta-intervalos-e-limites).
- **Em Java**, com a [camada de ações](../developer/action-layer.md) (em inglês): passe um `range` ao `set_cpt` e salve
  com `save_network`. A ação `bounds` dá a mesma resposta que o editor.

Se depois você mudar uma tabela no editor ou em outro programa, os intervalos das linhas mudadas deixam de valer.

## O que saber sobre os limites

- Eles aceitam só evidências da forma "o nó está neste estado". Com qualquer outro tipo de evidência, o quadro diz por
  que não há limites.
- Eles cobrem só os intervalos que você informou. Uma tabela sem intervalos conta como exata.
- Eles não são um intervalo de confiança: não dizem que 15% é mais provável que 30%, só que nada fora dos limites é
  compatível com os intervalos.

## Para onde ir depois

- [Como os limites são calculados](../design/interval-answers.md) (em inglês): a matemática e os limites do método.
- [O editor de redes bayesianas](../user-guide/editor.md) (em inglês): o resto do modo compilado.
