# Um primeiro modelo MEBN e uma consulta

Uma rede bayesiana tem um conjunto fixo de nós. Uma *rede bayesiana multi-entidade* (MEBN) é um modelo
genérico: uma *MTheory* diz como qualquer nave, zona ou relatório de sensor se relaciona com os outros, e o
UnBBayes monta uma rede bayesiana para a situação do momento, a *rede bayesiana específica da situação*
(SSBN), quando você faz uma pergunta. Neste tutorial você abre a MTheory *Starship*, carrega uma situação com
cinco naves, pergunta quanto perigo a nossa nave corre, depois acrescenta uma evidência e pergunta de novo.
Leva uns quinze minutos.

*In English: [A first MEBN model and query](../tutorials/mebn.md).
Sem o editor, em código Java: [Um primeiro modelo MEBN e uma consulta com a API](mebn-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md): uma SSBN é uma rede bayesiana comum e se lê do mesmo jeito.
Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em
inglês. Os nomes do modelo (nós, estados, entidades) ficam em inglês, como no arquivo.

<!-- tutorial-test: unbbayes.docs.MebnPageTest -->
<!-- MebnPageTest opens the same MTheory, loads the same situation, adds the same finding and checks the
     findings table and the probabilities table of this page and of docs/tutorials/mebn.md.
     MebnNoisyMaxPageTest (Noisy-MAX module) checks the Noisy-MAX table (#420, #443), MebnGibbsPageTest
     (MEBN Gibbs module) the Gibbs table (#556). -->

!!! success "Verificado por um teste"
    As evidências e cada probabilidade desta página são recalculadas a partir de `StarTrek.ubf` a cada build
    por [`MebnPageTest`](../../modules/unbbayes.prs.mebn/src/test/java/unbbayes/docs/MebnPageTest.java), e a
    tabela do Noisy-MAX por
    [`MebnNoisyMaxPageTest`](../../modules/unbbayes.prs.mebn.ssbn.noisymax/src/test/java/unbbayes/docs/MebnNoisyMaxPageTest.java),
    e a tabela do Gibbs por
    [`MebnGibbsPageTest`](../../modules/unbbayes.prs.mebn.simulation.sampling.GibbsSampling/src/test/java/unbbayes/docs/MebnGibbsPageTest.java)
    (com semente fixa): os números que você vê são os que o UnBBayes calcula.

## Instale o plug-in MEBN

MEBN é um plug-in. Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.mebn-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua pasta do UnBBayes. Abra o
UnBBayes de novo: **Arquivo > Abrir...** (*File > Open...*) passa a abrir arquivos `.ubf` (MTheories), e a
barra de ferramentas ganha um botão para uma nova MEBN. As duas últimas seções usam também o plug-in
**MEBN Noisy-MAX** (`unbbayes.prs.mebn.ssbn.noisymax-<versão>-dist.zip`) e o plug-in **MEBN Gibbs**
(`unbbayes.prs.mebn.simulation.sampling.GibbsSampling-<versão>-dist.zip`), instalados do mesmo jeito.
O MEBN Gibbs precisa de mais dois plug-ins, instalados do mesmo jeito: o plug-in de amostragem de Gibbs
(`unbbayes.simulation.sampling.GibbsSampling-<versão>-dist.zip`) e o que ele usa, a amostragem de Monte Carlo
(`unbbayes.simulation.montecarlo.sampling-<versão>-dist.zip`). Se faltar um deles, **Grounded Gibbs Sampling**
não aparece na lista **SSBN Algorithm**, e o UnBBayes mostra na abertura um aviso com o nome do plug-in que falta:
descompacte o ZIP dele também e abra o UnBBayes de novo. (A frase que cita os plug-ins ainda aparece em inglês.)

![O aviso na abertura: a amostragem de Gibbs não pode ser usada, porque precisa do plug-in de amostragem de Monte Carlo](../assets/tutorials/mebn-pt/light/missing-plugin.png#only-light)
![O aviso na abertura: a amostragem de Gibbs não pode ser usada, porque precisa do plug-in de amostragem de Monte Carlo](../assets/tutorials/mebn-pt/dark/missing-plugin.png#only-dark)

Você também pode descompactar plug-ins em **`~/.unbbayes/plugins`**, uma pasta só sua, dentro da sua pasta pessoal,
que o UnBBayes cria na primeira vez que abre. Os plug-ins de lá continuam quando você troca a instalação. Ponha cada
plug-in em uma só das duas pastas: uma segunda cópia é recusada.

### Encontre o plug-in

Abra **Arquivo > Novo...** (*File > New...*): **MEBN** tem seu próprio ícone, uma MFrag; o mesmo ícone está no seu botão da barra de ferramentas. Desde o MEBN 1.21.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![Arquivo > Novo... com BN e MEBN e seus ícones](../assets/tutorials/mebn-pt/light/00-menu.png#only-light)
![Arquivo > Novo... com BN e MEBN e seus ícones](../assets/tutorials/mebn-pt/dark/00-menu.png#only-dark)

## O modelo

A pasta do plug-in tem o exemplo `examples/mebn/StarTrek/`
(`plugins/unbbayes.prs.mebn-<versão>/examples/mebn/StarTrek/` na sua pasta do UnBBayes,
[`modules/unbbayes.prs.mebn/examples/mebn/StarTrek`](../../modules/unbbayes.prs.mebn/examples/mebn/StarTrek)
no código-fonte). A nossa nave encontra outras naves no espaço. Cada uma pode estar camuflada, pode ser um
cargueiro (*Freighter*) ou uma nave de guerra (*WarBird*) e pode estar ao alcance de torpedos ou de phasers.
O *potencial de dano* (*HarmPotential*) de cada uma depende disso; o *perigo para si* (*DangerToSelf*) da nossa
nave depende do potencial de dano de todas as outras, quantas forem.

- `StarTrek.ubf` e `StarTrek.owl`: a MTheory, em PR-OWL. Mantenha os dois arquivos juntos.
  A partir do MEBN 1.24.0, um arquivo `.ubf` cortado, por exemplo por uma cópia que falhou, abre com uma mensagem que
  diz o que falta ([#3584](https://github.com/UnBBayes/unbbayes/issues/3584)).
- `KnowledgeBase_Situation1.plm`: uma situação, na linguagem do PowerLoom: as naves ST0 (a nossa) a ST4, três
  zonas, quatro relatórios de sensor, os instantes T0 a T3 e o que se sabe sobre eles.

## 1. Abra a MTheory

Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `StarTrek.ubf`. O editor MEBN mostra a *árvore da
MTheory* à esquerda: a MTheory, seus *MFrags* (fragmentos) e, abaixo de cada um, seus nós. Na árvore, clique
duas vezes em **DangerToSelf_MFrag**.

![O editor MEBN com DangerToSelf_MFrag aberto: três nós de contexto isA, IsOwnStarship e não s = st, os nós de entrada OperatorSpecies e HarmPotential, e o nó residente DangerToSelf(s, t)](../assets/tutorials/mebn-pt/light/01-mtheory.png#only-light)
![O editor MEBN com DangerToSelf_MFrag aberto: três nós de contexto isA, IsOwnStarship e não s = st, os nós de entrada OperatorSpecies e HarmPotential, e o nó residente DangerToSelf(s, t)](../assets/tutorials/mebn-pt/dark/01-mtheory.png#only-dark)

Um MFrag tem três tipos de nó:

- nós **residentes** (amarelos, arredondados) são as variáveis aleatórias que o MFrag define, aqui
  **DangerToSelf(s, t)**, com sua tabela de probabilidades;
- nós **de entrada** (cinza) são variáveis aleatórias definidas em outro MFrag e usadas aqui como pais:
  **HarmPotential(st, t)** de cada outra nave *st*;
- nós **de contexto** (verdes) dizem quando o MFrag vale: *s* é a nossa nave (**IsOwnStarship(s)**) e *st* é
  outra (**¬(s = st)**).

## 2. Carregue a situação

A MTheory ainda não conhece nenhuma nave. O primeiro botão à direita de **KB: Default** é **Carregar Base de
Conhecimento** (*Load Knowledge Base*): clique nele, abra `KnowledgeBase_Situation1.plm`, e o UnBBayes avisa
que carregou.

![A mensagem "Base de conhecimento carregado com sucesso" sobre o editor MEBN](../assets/tutorials/mebn-pt/light/02-kb-loaded.png#only-light)
![A mensagem "Base de conhecimento carregado com sucesso" sobre o editor MEBN](../assets/tutorials/mebn-pt/dark/02-kb-loaded.png#only-dark)

Clique em **OK**. O quinto botão acima da árvore, **Evidências** (*Show findings editing pane*), lista cada
variável aleatória com seu número de evidências em azul; selecione uma para vê-las abaixo. Para
**StarshipClass(st)**: ST2 é uma nave de guerra e ST1 um cargueiro. Arraste para baixo o divisor acima de
**Descrição** para ver a lista inteira.

![O painel de evidências: cada variável aleatória com seu número de evidências; StarshipClass(st) selecionada, com StarshipClass(ST2) = WarBird e StarshipClass(ST1) = Freighter abaixo](../assets/tutorials/mebn-pt/light/03-findings.png#only-light)
![O painel de evidências: cada variável aleatória com seu número de evidências; StarshipClass(st) selecionada, com StarshipClass(ST2) = WarBird e StarshipClass(ST1) = Freighter abaixo](../assets/tutorials/mebn-pt/dark/03-findings.png#only-dark)

As variáveis aleatórias com evidências:

| Variável aleatória | Evidências |
|---|---|
| CloakMode | 3 |
| DistFromOwn | 4 |
| IsOwnStarship | 5 |
| ItExists | 5 |
| SRClass | 3 |
| SRDistance | 3 |
| StarshipClass | 2 |
| StarshipZone | 4 |
| Subject | 3 |
| ZoneMD | 2 |
| ZoneNature | 2 |

## 3. Faça uma pergunta

Quanto perigo a nossa nave ST0 corre no instante T0? Clique no primeiro botão da barra de ferramentas,
**Executar Query** (*Execute Query*). Selecione **DangerToSelf(s, t)** e clique na seta verde.

![O diálogo Query: "Selecione uma variável:" e a lista de variáveis aleatórias, DangerToSelf(s, t) selecionada; um botão vermelho Fechar e uma seta verde](../assets/tutorials/mebn-pt/light/04-query-node.png#only-light)
![O diálogo Query: "Selecione uma variável:" e a lista de variáveis aleatórias, DangerToSelf(s, t) selecionada; um botão vermelho Fechar e uma seta verde](../assets/tutorials/mebn-pt/dark/04-query-node.png#only-dark)

Escolha os argumentos: **ST0** para a nave (argumento 0) e **T0** para o instante (argumento 1). Depois clique
no último botão, **Executar Query**.

![O diálogo Query: "Selecione os valores dos argumentos:", Starship_label ST0 e TimeStep_label T0; botões Voltar, Fechar e Executar Query](../assets/tutorials/mebn-pt/light/05-query-arguments.png#only-light)
![O diálogo Query: "Selecione os valores dos argumentos:", Starship_label ST0 e TimeStep_label T0; botões Voltar, Fechar e Executar Query](../assets/tutorials/mebn-pt/dark/05-query-arguments.png#only-dark)

O UnBBayes monta a SSBN: um nó para cada variável aleatória de cada entidade de que a pergunta precisa, com
as evidências inseridas (um visto verde), e a compila. O nó da pergunta, **DangerToSelf__ST0_T0**, é o último
da árvore à esquerda.

![A SSBN compilada: nós como ZoneNature__Z1, ZoneFShips__z1, StarshipClass__ST2 com suas probabilidades; a árvore à esquerda termina com DangerToSelf__ST0_T0, Un 74,43%](../assets/tutorials/mebn-pt/light/06-ssbn.png#only-light)
![A SSBN compilada: nós como ZoneNature__Z1, ZoneFShips__z1, StarshipClass__ST2 com suas probabilidades; a árvore à esquerda termina com DangerToSelf__ST0_T0, Un 74,43%](../assets/tutorials/mebn-pt/dark/06-ssbn.png#only-dark)

O perigo é *Un*acceptable (inaceitável) com 74,43 % (coluna **Situação 1** abaixo). O potencial de dano de
cada outra nave explica por quê: ST2 é uma nave de guerra camuflada ao alcance de torpedos (100 %), ST4 está
camuflada ao alcance de phasers (90,81 %), e não se sabe nada sobre a classe de ST3 (48,23 %). ST1 é um
cargueiro (5 %).

!!! note "74,58 % em vez de 74,43 %?"
    Você tem o MEBN 1.23.1 ou anterior. O modelo de exemplo dessas versões tem um erro de digitação no script de
    `SRDistance`, e por isso um relatório de sensor não diz nada sobre a distância de uma nave. O MEBN 1.24.0
    corrige o erro ([#3149](https://github.com/UnBBayes/unbbayes/issues/3149)).

## 4. Acrescente uma evidência e pergunte de novo

Um novo relatório de sensor diz que ST3 é um cargueiro. Volte com **Retornar ao modo de edição** (*Return to
edit mode*, o lápis da barra de ferramentas da SSBN), abra de novo o painel de evidências, selecione
**StarshipClass(st)** e clique no lápis abaixo da lista, **Editar evidências do nó selecionado** (*Edit
findings of selected node*). Escolha **ST3** como argumento e **Freighter** como estado e clique em **+**
(**Adicionar evidência**, *Add finding*).

![O painel de evidências editando StarshipClass: argumento ST3 (Starship), Valor Freighter; um botão Voltar e um botão Adicionar evidência](../assets/tutorials/mebn-pt/light/07-new-finding.png#only-light)
![O painel de evidências editando StarshipClass: argumento ST3 (Starship), Valor Freighter; um botão Voltar e um botão Adicionar evidência](../assets/tutorials/mebn-pt/dark/07-new-finding.png#only-dark)

Faça a mesma pergunta de novo, **DangerToSelf** com **ST0** e **T0**.

![A nova SSBN: StarshipClass__ST3 é Freighter com um visto verde, HarmPotential__st3_T0 true 1%, DangerToSelf__ST0_T0 Un 71,08%](../assets/tutorials/mebn-pt/light/08-ssbn-freighter.png#only-light)
![A nova SSBN: StarshipClass__ST3 é Freighter com um visto verde, HarmPotential__st3_T0 true 1%, DangerToSelf__ST0_T0 Un 71,08%](../assets/tutorials/mebn-pt/dark/08-ssbn-freighter.png#only-dark)

| Nó | Estado | Situação 1 | Com ST3 = Freighter |
|---|---|---|---|
| DangerToSelf__ST0_T0 | Un | 74,43 % | **71,08 %** |
| DangerToSelf__ST0_T0 | Hi | 13,75 % | 15,10 % |
| DangerToSelf__ST0_T0 | Medium | 7,05 % | 8,00 % |
| DangerToSelf__ST0_T0 | Low | 4,76 % | 5,83 % |
| HarmPotential__st1_T0 | true | 5,00 % | 5,00 % |
| HarmPotential__st2_T0 | true | 100,00 % | 100,00 % |
| HarmPotential__st3_T0 | true | 48,23 % | **1,00 %** |
| HarmPotential__st4_T0 | true | 90,81 % | 90,81 % |

ST3 agora quase não oferece perigo, mas o perigo cai pouco: a nave de guerra camuflada ST2 e a ST4 camuflada
continuam lá. A SSBN foi montada de novo para a nova situação; a MTheory não mudou. Alguns nomes de nós
escrevem uma entidade em minúsculas (`st3`) e outros em maiúsculas (`ST3`); são a mesma nave
([#558](https://github.com/UnBBayes/unbbayes/issues/558)).

**Se as evidências não podem ser todas verdadeiras**, não há resposta para mostrar. O MEBN 1.24.0 e os seguintes avisam
numa mensagem; as versões anteriores mostram 0 em todos os estados, sem mensagem. As suas evidências ficam. Até você
remover ou mudar uma delas, os outros nós mostram suas probabilidades sem nenhuma evidência, e a barra de status diz isso.
Para ver, abra `StarTrek_Laxmi.ubf` com a situação `KB_Laxmi.plm`, os dois nos exemplos StarTrek, e pergunte
**OperatorSpecies** para **ST0**: a situação diz Romulan, que esse modelo exclui.

## 5. Outro algoritmo de SSBN: Noisy-MAX

O plug-in **MEBN Noisy-MAX** acrescenta um algoritmo de SSBN para variáveis aleatórias que combinam muitos
pais com um máximo (um OU é o máximo de valores verdadeiro/falso). Em vez de uma tabela sobre todos os pais,
ele divide a combinação numa cadeia de nós pequenos. É preciso ter o plug-in Noisy-MAX instalado (veja
[Instale o plug-in MEBN](#instale-o-plug-in-mebn)).

A pasta do plug-in Noisy-MAX tem o exemplo `examples/or.ubf`: **OR(x)** é o OU de **Parent(y)** sobre todas
as entidades *y*, e a MTheory tem três, **a**, **b** e **c**, cada Parent valendo *Yes* com 50 %.

1. Abra `or.ubf`. Clique em **Executar Query**, selecione **OR(x)**, escolha **a** e execute:
   P(OR = Yes) = 1 − 0,5 × 0,5 × 0,5, numa SSBN com os três pais e OR.

    ![A SSBN de OR(a): Parent__A, Parent__B e Parent__C com 50% cada, todos pais de OR__a, Yes 87,5%](../assets/tutorials/mebn-noisy-max-pt/light/01-or-default.png#only-light)
    ![A SSBN de OR(a): Parent__A, Parent__B e Parent__C com 50% cada, todos pais de OR__a, Yes 87,5%](../assets/tutorials/mebn-noisy-max-pt/dark/01-or-default.png#only-dark)

2. Clique em **Retornar ao modo de edição** e depois em **Abrir Opções para MEBN** (*Open MEBN Options*, a
   engrenagem da barra de ferramentas). Na aba **Algoritmos de SSBN** (*SSBN Algorithm*), selecione
   **NoisyMaxSSBN** e clique em **Confirmar** (*Confirm*). O parâmetro ε é a margem de erro abaixo da qual uma
   tabela conta como Noisy-MAX.

    ![O diálogo Opções para MEBN, aba Algoritmos de SSBN: os algoritmos Bayes-Ball Algorithm, Algoritmo Padrão e NoisyMaxSSBN, NoisyMaxSSBN selecionado; o parâmetro ε 5.0E-5; Confirmar e Cancelar](../assets/tutorials/mebn-noisy-max-pt/light/02-options.png#only-light)
    ![O diálogo Opções para MEBN, aba Algoritmos de SSBN: os algoritmos Bayes-Ball Algorithm, Algoritmo Padrão e NoisyMaxSSBN, NoisyMaxSSBN selecionado; o parâmetro ε 5.0E-5; Confirmar e Cancelar](../assets/tutorials/mebn-noisy-max-pt/dark/02-options.png#only-dark)

3. Faça a mesma pergunta de novo. A resposta é a mesma, mas a SSBN tem um nó *Leak* abaixo de cada pai e um
   nó *Partition* que combina dois deles, de modo que OR tem dois pais em vez de três.

    ![A SSBN com NoisyMaxSSBN: Leak_Parent__A, B e C abaixo dos pais, Partition_Leak_Parent__B combinando B e C, e OR__a com Yes 87,5%](../assets/tutorials/mebn-noisy-max-pt/light/03-or-noisy-max.png#only-light)
    ![A SSBN com NoisyMaxSSBN: Leak_Parent__A, B e C abaixo dos pais, Partition_Leak_Parent__B combinando B e C, e OR__a com Yes 87,5%](../assets/tutorials/mebn-noisy-max-pt/dark/03-or-noisy-max.png#only-dark)

| Algoritmo | Nós da SSBN | P(OR__a = Yes) |
|---|---|---|
| Default Algorithm | 4 | 87,50 % |
| NoisyMaxSSBN | 8 | 87,50 % |

*Default Algorithm* é o **Algoritmo Padrão** da interface em português. Com três pais a tabela padrão já é
pequena. Com muitos pais, uma tabela sobre todos eles cresce exponencialmente, enquanto a cadeia do Noisy-MAX
cresce linearmente; é aí que este algoritmo compensa.

## 6. Outro algoritmo de SSBN: amostragem de Gibbs

O plug-in **MEBN Gibbs** acrescenta o algoritmo de SSBN **Grounded Gibbs Sampling**: ele monta a mesma SSBN e
depois *estima* as probabilidades por amostragem, em vez de calculá-las exatamente. A amostragem de Gibbs
sorteia de novo uma parte da rede por vez, dado o resto. Quando um nó é função determinística dos pais, como o
OR, sortear um nó por vez não consegue sair de um estado; por isso o plug-in sorteia o nó junto com os nós
ligados a ele (movimentos em *bloco*). Ele roda **4 cadeias**, a partir de estados iniciais diferentes que
respeitam as evidências, descarta a primeira metade de cada cadeia (*burn-in*) e para quando as cadeias
concordam (*R-hat*) e as estimativas estão precisas o bastante, após no máximo 2.000.000 de passos ou 10
segundos. Se isso não bastar, ele avisa que as probabilidades podem estar erradas. Ele precisa do plug-in Gibbs
instalado (veja [Instale o plug-in MEBN](#instale-o-plug-in-mebn)); o
[tutorial de inferência aproximada](inferencia-aproximada.md#3-amostragem-de-gibbs) explica o método numa
rede bayesiana.

1. Abra `or.ubf`. Clique em **Abrir Opções para MEBN** (*Open MEBN Options*); na aba **Algoritmos de SSBN**
   (*SSBN Algorithm*), selecione **Grounded Gibbs Sampling** e clique em **Confirmar** (*Confirm*).

    ![O diálogo Opções para MEBN, aba Algoritmos de SSBN: os algoritmos numa linha, Grounded Gibbs Sampling selecionado; Confirmar e Cancelar](../assets/tutorials/mebn-gibbs-pt/light/01-options.png#only-light)
    ![O diálogo Opções para MEBN, aba Algoritmos de SSBN: os algoritmos numa linha, Grounded Gibbs Sampling selecionado; Confirmar e Cancelar](../assets/tutorials/mebn-gibbs-pt/dark/01-options.png#only-dark)

2. Clique em **Executar Query**, selecione **OR(x)**, escolha **a** e execute. A SSBN é a do algoritmo padrão,
   e as probabilidades ficam perto das exatas. Os pais mostram exatamente 50 %: o Gibbs sorteia cada pai junto
   com o OR e faz a média das probabilidades de cada sorteio, em vez de contar estados.

    ![A SSBN de OR(a) com amostragem de Gibbs: Parent__A, Parent__B e Parent__C 50%, OR__a Yes 87,62%](../assets/tutorials/mebn-gibbs-pt/light/02-or-gibbs.png#only-light)
    ![A SSBN de OR(a) com amostragem de Gibbs: Parent__A, Parent__B e Parent__C 50%, OR__a Yes 87,62%](../assets/tutorials/mebn-gibbs-pt/dark/02-or-gibbs.png#only-dark)

3. Abra `StarTrek.ubf`, carregue `KnowledgeBase_Situation1.plm` como no passo 2, escolha **Grounded Gibbs
   Sampling** de novo (cada janela de MTheory guarda o seu algoritmo) e faça a pergunta do passo 3,
   **DangerToSelf** com **ST0** e **T0**. Depois de alguns segundos a SSBN aparece, sem alerta, e
   **DangerToSelf__ST0_T0** fica perto da resposta exata do passo 3.

    ![A SSBN das naves com amostragem de Gibbs: na lista, DangerToSelf__ST0_T0 Hi 13,73%, Low 4,63%, Medium 7,02%, Un 74,62%; sem alerta](../assets/tutorials/mebn-gibbs-pt/light/03-starship.png#only-light)
    ![A SSBN das naves com amostragem de Gibbs: na lista, DangerToSelf__ST0_T0 Hi 13,73%, Low 4,63%, Medium 7,02%, Un 74,62%; sem alerta](../assets/tutorials/mebn-gibbs-pt/dark/03-starship.png#only-dark)

| Consulta | Nó = estado | Gibbs | Exato | Gibbs avisa |
|---|---|---|---|---|
| OR(a) | OR__a = Yes | 87,62 % | 87,50 % | não |
| OR(a) | Parent__A = Yes | 50,00 % | 50,00 % | não |
| DangerToSelf(ST0, T0) | DangerToSelf__ST0_T0 = Un | 74,62 % | 74,43 % | não |

*Exato* é o Algoritmo Padrão. A amostragem é aleatória, então os seus números vão variar um pouco; uma execução
sem alerta fica a no máximo **2 pontos percentuais** do valor exato. Em 20 execuções a maior diferença foi 0,8
ponto em `or.ubf` e 0,4 ponto na pergunta das naves, que levou de 2 a 8 segundos. O Algoritmo Padrão é exato e
rápido em SSBNs deste tamanho; a amostragem de Gibbs compensa quando a SSBN é grande demais para a inferência
exata. Se o Gibbs avisar (por exemplo, quando chega ao limite de 10 segundos antes de as cadeias concordarem),
o alerta mostra o maior R-hat e o maior erro padrão, e as probabilidades podem errar por mais de 2 pontos.

**Quando a SSBN é grande demais.** A tabela de um nó tem uma célula para cada combinação dos seus estados e dos
estados dos seus pais, então ela dobra a cada pai de dois estados: com 30 entidades, `OR__a` lê 30 nós `Parent`, e uma
única tabela para ele precisaria de 2^31 células. Antes de montar qualquer tabela, a consulta compara a tabela de cada nó
com um limite que acompanha o heap (seu tamanho dividido por 2.048 bytes por célula, e no mínimo 1.048.576 células:
4.194.304 num heap de 8 GB).

O MEBN 1.24.0 e os seguintes podem dar a um nó acima desse limite uma **cadeia** de tabelas pequenas no lugar da grande, com
a mesma resposta. A cadeia é possível quando todas as condições do script são sobre as mesmas variáveis, como em
`if any y have (...) [...] else if any y have (...) [...]`. Um script com uma condição sobre `y` e outra sobre `x` ainda não
pode ter uma.

Na rede, o nó passa a ter nós auxiliares, como `OR__a__chain1`, um depois do outro. Cada um lê os pais de uma entidade e
passa adiante o que o script precisa saber até ali. **As setas dos pais vão para os nós auxiliares, e não para `OR__a`, e
isso está certo.** A descrição de um nó auxiliar diz a que nó ele pertence. Uma rede salva também os tem.

Se o nó não pode ter uma cadeia, a consulta para na hora com um erro que diz o nó, o seu tamanho, o limite e o heap, e por
que não há cadeia. Ela também para se a árvore de junção estimada passa de 100.000.000 de células, e diz o maior clique.
Consulte com menos entidades, acrescente evidências que reduzam os pais, ou aumente um limite iniciando o
UnBBayes com `-Dunbbayes.mebn.maxTableCells=<células>` ou `-Dunbbayes.mebn.maxJunctionTreeCells=<células>` (0
desliga a verificação). `-Dunbbayes.mebn.countingChains=off` desliga as cadeias.

## 7. Encontre os erros de um script

A tabela de probabilidades de um nó residente é um script, e **Compilar** o verifica. O MEBN 1.24.0 e os seguintes
mostram todos os erros de uma vez; as versões anteriores param no primeiro. Volte ao modo de edição, clique duas vezes em
**DangerToSelf(s, t)** na árvore da MTheory e clique em **Editar Tabela** (*Edit Table*), o botão com uma grade no
painel do nó residente que se abre. No editor de script, troque o script por este e clique em **Compilar** (*Compile*):

```text
if any st have ( Operatorspecies = Klingon ) [
  Un = 1 - Hgih,
  Hi = .2
] else [
  Un = "a"
]
```

![O editor de script com a mensagem "Erros no script: 3" e os três erros; Operatorspecies está selecionado no script](../assets/tutorials/mebn-script-pt/light/01-errors.png#only-light)
![O editor de script com a mensagem "Erros no script: 3" e os três erros; Operatorspecies está selecionado no script](../assets/tutorials/mebn-script-pt/dark/01-errors.png#only-dark)

O primeiro erro fica selecionado no script, e a lista diz onde está cada um:

| Linha | Coluna | Erro |
|---|---|---|
| 1 | 18 | `Operatorspecies` não é pai do nó; a mensagem sugere `OperatorSpecies`. |
| 2 | 12 | `Hgih` não tem valor: é `Hi` escrito errado. |
| 5 | 8 | `"a"` é texto, e uma probabilidade é um número. |

Um script também pode compilar e não dizer o que você queria. Compile este:

```text
[
  Un = .5,
  Hgih = .5
]
```

![A mensagem "O script compila, com avisos: 1": Hgih não é um estado de DangerToSelf, então é uma variável, e nada a usa](../assets/tutorials/mebn-script-pt/light/02-warning.png#only-light)
![A mensagem "O script compila, com avisos: 1": Hgih não é um estado de DangerToSelf, então é uma variável, e nada a usa](../assets/tutorials/mebn-script-pt/dark/02-warning.png#only-dark)

Um nome que não é um estado é uma variável, então `Hi` não recebe o .5 que você escreveu para ele: os estados sem
probabilidade (`Hi`, `Low` e `Medium`) o dividem em partes iguais. O aviso diz que nada usa `Hgih` e lista os estados.
Também há um aviso para um nome depois de `any` ou `all` que não é uma variável da MFrag, quando a condição lê um pai com
argumentos: esse nome não corresponde a nenhum deles. Um pai na condição também recebe um aviso quando nenhuma das suas
variáveis está depois de `any` ou `all`. Em `any t have (OperatorSpecies = Klingon)`, `OperatorSpecies` precisa de `st`,
e sem ela a comparação é sempre falsa.

A partir do MEBN 1.24.0, uma consulta também avisa sobre um nome assim, quando a resposta usa a tabela. As versões anteriores
deixavam o nome antigo nas tabelas quando você renomeava uma variável; por isso, um arquivo salvo com uma delas pode ter esse
nome. Corrija o nome na tabela e pergunte de novo.

Clique em **OK** e depois em **Fechar** (*Exit*). **Compilar** não muda o modelo; só **Salvar** (*Save*) muda.

**Feche a janela do modelo** quando terminar. Se você mudou o modelo, por exemplo com **Salvar** na janela da tabela, o
UnBBayes pergunta se deve salvar o arquivo dele, com a [mesma pergunta de uma rede](primeira-rede.md). Evidências e consultas
não são mudanças, porque o arquivo do modelo não as guarda. Isso precisa do MEBN 1.24.0 e do UnBBayes 4.52.0 ou posteriores;
as versões anteriores fecham sem perguntar.

## Problemas conhecidos

- [#666](https://github.com/UnBBayes/unbbayes/issues/666): Opções para MEBN lista os algoritmos de SSBN numa
  ordem aleatória, numa linha que corta o último nome; role a linha para ver todos.
- [#667](https://github.com/UnBBayes/unbbayes/issues/667): no tema escuro, a barra de botões do diálogo de
  alerta é branca e **Fechar** fica difícil de ler.
- As versões do plug-in MEBN Gibbs até a 0.0.2 dão probabilidades erradas quando um nó é função
  determinística dos pais (0 % ou 100 % em `or.ubf`) e falham na pergunta das naves
  ([#556](https://github.com/UnBBayes/unbbayes/issues/556)). A versão 0.1.3 responde à pergunta das naves
  com 76 % a 79 % e um alerta de que a estimativa não é confiável
  ([#675](https://github.com/UnBBayes/unbbayes/issues/675)); a 0.1.4 corrige as duas coisas.
- A amostragem de Gibbs não tem opção de semente, então os números mudam a cada execução
  ([#551](https://github.com/UnBBayes/unbbayes/issues/551)).
- [#558](https://github.com/UnBBayes/unbbayes/issues/558): os nomes de nós da SSBN escrevem algumas entidades
  em minúsculas (`HarmPotential__st3_T0` ao lado de `StarshipClass__ST3`); o título da janela escreve o
  arquivo em minúsculas.
- [#569](https://github.com/UnBBayes/unbbayes/issues/569): os zips do plug-in MEBN até a versão 1.20.18 não
  trazem `KnowledgeBase_Situation1.plm`. Se ele não estiver em `examples/mebn/StarTrek/`, baixe
  [KnowledgeBase_Situation1.plm](https://raw.githubusercontent.com/UnBBayes/unbbayes/main/modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm)
  para essa pasta.
- [#573](https://github.com/UnBBayes/unbbayes/issues/573): no tema escuro, alguns textos do MEBN são difíceis
  de ler (a caixa Descrição, os números de evidências, os rótulos dos argumentos do diálogo Query).
- [#574](https://github.com/UnBBayes/unbbayes/issues/574): alguns textos do editor MEBN estão errados ou em
  inglês ("Base de conhecimento carregado", "Ready", "Query").
- Os botões do MEBN têm ícones e nenhum texto; passe o mouse sobre um botão para ver o nome.

## Próximos passos

- [Um primeiro modelo MEBN e uma consulta com a API](mebn-api.md): a mesma pergunta em código Java.
- [Installing the MEBN plug-in](../wiki/installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md)
  (em inglês): links para os tutoriais antigos, sobre como construir uma MTheory.
