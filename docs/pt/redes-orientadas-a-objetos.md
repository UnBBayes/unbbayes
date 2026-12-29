# Redes orientadas a objetos

Uma rede grande muitas vezes se repete: os mesmos poucos nós para cada nave, cada zona, cada instante. Uma
*rede bayesiana orientada a objetos* (OOBN) permite desenhar essa parte uma vez, como uma **classe**, e usá-la
muitas vezes, como **instâncias**. Neste tutorial você abre um pequeno modelo de Star Trek feito de três
classes, vê como as instâncias se ligam, compila o modelo e pergunta se uma nave numa zona com duas naves
inimigas pode atacar você. Leva uns quinze minutos.

*In English: [Object-oriented networks](../tutorials/oobn.md).
Sem o editor, em código Java: [Redes orientadas a objetos com a API](redes-orientadas-a-objetos-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md): aqui você insere evidências e lê probabilidades do mesmo jeito.
Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em
inglês. Os nomes dos nós e estados do exemplo estão em inglês.

<!-- tutorial-test: unbbayes.docs.OOBNPageTest -->
<!-- The test opens the same file, reads the classes, instances, links and probabilities tables from this page
     and from docs/tutorials/oobn.md, and checks them against the plug-in (#417, #443). -->

!!! success "Verificado por um teste"
    As classes, as instâncias, as ligações entre elas e cada probabilidade desta página são recalculadas a
    partir de `HarmPotentialST4T3.oobn` a cada build por
    [`OOBNPageTest`](../../modules/unbbayes.prs.oobn/src/test/java/unbbayes/docs/OOBNPageTest.java): o que
    você vê é o que o UnBBayes calcula.

## Instale o plug-in OOBN

OOBN é um plug-in, e precisa do plug-in MSBN: o UnBBayes compila uma OOBN numa rede multisseccionada (MSBN).
Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.oobn-<versão>-dist.zip` **e** `unbbayes.prs.msbn-<versão>-dist.zip` e descompacte os dois na
pasta `plugins/` da sua pasta do UnBBayes. Abra o UnBBayes de novo: a barra de ferramentas ganha dois botões,
para uma nova MSBN e uma nova OOBN, e **Arquivo > Abrir...** (*File > Open...*) passa a abrir arquivos `.oobn`.

### Em japonês

Um terceiro ZIP, `unbbayes.oobn.resources.ja-<versão>-dist.zip`, traz a tradução para o japonês dos textos do
próprio plug-in OOBN: a lista de classes, seus botões e dicas, a barra de status, o menu que muda o tipo de um
nó e suas mensagens. Descompacte-o também em `plugins/` e abra o UnBBayes em japonês, por exemplo
`JAVA_OPTS="-Duser.language=ja" ./unbbayes.sh`. O resto do UnBBayes e a janela da MSBN continuam em inglês, e
quatro textos da OOBN ainda não estão traduzidos ([#520](https://github.com/UnBBayes/unbbayes/issues/520)).

### Encontre o plug-in

Abra **Arquivo > Novo...** (*File > New...*): **OOBN** e **MSBN** têm seus próprios ícones, ao lado de **BN**, do núcleo. Desde a OOBN 1.4.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![Arquivo > Novo... com BN, MSBN e OOBN e seus ícones](../assets/tutorials/oobn-pt/light/00-menu.png#only-light)
![Arquivo > Novo... com BN, MSBN e OOBN e seus ícones](../assets/tutorials/oobn-pt/dark/00-menu.png#only-dark)

## O modelo

A pasta do plug-in tem o exemplo `examples/oobn/StarTrek/`
(`plugins/unbbayes.prs.oobn-<versão>/examples/oobn/StarTrek/` na sua pasta do UnBBayes,
[`modules/unbbayes.prs.oobn/examples/oobn/StarTrek/`](../../modules/unbbayes.prs.oobn/examples/oobn/StarTrek/)
no código-fonte): um arquivo por classe. Você está numa nave estelar. Outra nave, *StarShip0*, está na zona
*Zone8*, e a distância dela até você foi medida em três instantes. Ela é uma ameaça?

Uma classe tem **nós de entrada**, que uma instância recebe de fora, e **nós de saída**, que outras instâncias
podem usar. As três classes:

| Classe | Nós de entrada | Nós de saída |
|---|---|---|
| StarShip | StarShip_ZoneEShips, StarShip_ZoneFShips, Starship_DistFromOwn | CloakMode, HarmPotential, OperatorSpecies, StarshipClass |
| Zone | CloakMode, ZoneMDPrev | ZoneEShips, ZoneFShips, ZoneMD, ZoneNature |
| DistanceTimeslice | DistFromOwnPrev | DistFromOwn |

- **Zone**: que tipo de lugar é (`ZoneNature`: espaço profundo, borda de um buraco negro, sistema planetário),
  quantas naves inimigas (`ZoneEShips`) e amigas (`ZoneFShips`) há nela, de `C0` (nenhuma) a `MoreThan3`, e
  sua perturbação magnética (`ZoneMD`).
- **StarShip**: quem opera a nave (`OperatorSpecies`), sua classe, se está camuflada e se pode atacar você
  (`HarmPotential`). Quem está ali depende das naves da zona; se pode atacar depende da classe da nave e da
  distância. O estado `Absurd` quer dizer "não há nave".
- **DistanceTimeslice**: a distância até a nave agora (`DistFromOwn`) dada a distância um instante antes
  (`DistFromOwnPrev`).

O quarto arquivo, `HarmPotentialST4T3.oobn`, é a classe que junta as outras.

## 1. Abra as classes

1. Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `HarmPotentialST4T3.oobn`. O UnBBayes também lê,
   da mesma pasta, as classes que ela usa.
2. A janela da OOBN abre. À esquerda, a **Lista de classes** (*Classes List*) tem as quatro classes; a
   primeira, *StarShip*, está aberta para edição. A barra de status, embaixo, diz qual é.

![A janela da OOBN: a lista de classes com StarShip, Zone, DistanceTimeslice e HarmPotentialST4T3; a classe StarShip desenhada à direita](../assets/tutorials/oobn-pt/light/01-open.png#only-light)
![A janela da OOBN: a lista de classes com StarShip, Zone, DistanceTimeslice e HarmPotentialST4T3; a classe StarShip desenhada à direita](../assets/tutorials/oobn-pt/dark/01-open.png#only-dark)

No desenho, os nós de entrada são cinza e os de saída, amarelos; um nó que não é nenhum dos dois (um nó
*privado*) é branco. Clique num nó para ver sua tabela de probabilidades acima do desenho. Para mudar o tipo de
um nó, clique nele com o botão direito. Os nomes aparecem cortados no desenho; clique no nó para ler o nome
inteiro no campo **Nome** (*Name*).

## 2. Veja como as instâncias se ligam

Clique duas vezes em **HarmPotentialST4T3** na lista de classes. O desenho não tem nós próprios, só cinco
**instâncias**, desenhadas como caixas, cada uma com os nós de entrada e de saída da sua classe:

![A classe HarmPotentialST4T3: caixas para DistanceTimeslice21, 18 e 15, Zone8 e StarShip0, com arcos entre os seus nós](../assets/tutorials/oobn-pt/light/02-top.png#only-light)
![A classe HarmPotentialST4T3: caixas para DistanceTimeslice21, 18 e 15, Zone8 e StarShip0, com arcos entre os seus nós](../assets/tutorials/oobn-pt/dark/02-top.png#only-dark)

| Instância | Da classe |
|---|---|
| StarShip0 | StarShip |
| Zone8 | Zone |
| DistanceTimeslice21 | DistanceTimeslice |
| DistanceTimeslice18 | DistanceTimeslice |
| DistanceTimeslice15 | DistanceTimeslice |

Um arco de uma saída de uma instância para uma entrada de outra diz que a entrada *é* aquela saída. Os nós de
uma instância levam o nome dela, então `Zone8_ZoneEShips` é o `ZoneEShips` de `Zone8`:

| Saída de uma instância | Entrada que ela alimenta |
|---|---|
| Zone8_ZoneEShips | StarShip0_StarShip_ZoneEShips |
| Zone8_ZoneFShips | StarShip0_StarShip_ZoneFShips |
| DistanceTimeslice21_DistFromOwn | DistanceTimeslice18_DistFromOwnPrev |
| DistanceTimeslice18_DistFromOwn | DistanceTimeslice15_DistFromOwnPrev |
| DistanceTimeslice15_DistFromOwn | StarShip0_Starship_DistFromOwn |

Assim a nave enxerga as naves da zona, e os três instantes formam uma cadeia que termina na distância atual da
nave. As entradas de `Zone8` (`CloakMode`, `ZoneMDPrev`) não são alimentadas por nada: ficam com as
probabilidades a priori da sua classe. As caixas de Zone8 e StarShip0 se sobrepõem neste exemplo; arraste uma
para ver as duas.

## 3. Compile

1. Com **HarmPotentialST4T3** aberta, clique no último botão acima da lista de classes, **Compilar a OOBN usando
   a classe selecionada** (*Compile OOBN using selected class*).

    O UnBBayes transforma a classe numa *rede bayesiana multisseccionada* (MSBN), com uma **seção** por
    instância, e a abre numa nova janela, com a lista de seções à esquerda:

    ![A janela da MSBN: cinco seções listadas à esquerda, a primeira desenhada à direita](../assets/tutorials/oobn-pt/light/03-sections.png#only-light)
    ![A janela da MSBN: cinco seções listadas à esquerda, a primeira desenhada à direita](../assets/tutorials/oobn-pt/dark/03-sections.png#only-dark)

2. Clique no terceiro botão acima da lista, **Compilar rede bayesiana** (*Compile Bayesian Network*). O
   UnBBayes liga as seções numa árvore (a *hiperárvore*) e mostra uma seção, a *ativa*, compilada: sua árvore
   de evidências e seus nós com as probabilidades.

    ![A MSBN compilada: a árvore de seções à esquerda, as probabilidades de uma seção à direita](../assets/tutorials/oobn-pt/light/04-compiled.png#only-light)
    ![A MSBN compilada: a árvore de seções à esquerda, as probabilidades de uma seção à direita](../assets/tutorials/oobn-pt/dark/04-compiled.png#only-dark)

    Qual seção vem primeiro, e portanto a forma da árvore, pode mudar de uma execução para outra
    ([#522](https://github.com/UnBBayes/unbbayes/issues/522)); as probabilidades, não.

## 4. Duas naves inimigas

Seus sensores contam duas naves inimigas na zona. É uma evidência para a seção Zone8.

1. Na árvore de seções, clique em **Zone8(Zone8)**. O UnBBayes pergunta *Mudar a atenção para esta
   seção?*: clique em **Sim**.

    ![A pergunta "Mudar a atenção para esta seção?" com os botões Cancelar, Não e Sim](../assets/tutorials/oobn-pt/light/05-shift.png#only-light)
    ![A pergunta "Mudar a atenção para esta seção?" com os botões Cancelar, Não e Sim](../assets/tutorials/oobn-pt/dark/05-shift.png#only-dark)

2. Na árvore de evidências, em **Zone8_ZoneEShips**, clique duas vezes em **C2** e depois em **Propagar as
   evidências** (*Propagate evidence*). Agora a zona é provavelmente um sistema planetário.

    ![Zone8 depois de Zone8_ZoneEShips = C2: ZoneNature é PlanetarySystem com 74,69%](../assets/tutorials/oobn-pt/light/06-evidence.png#only-light)
    ![Zone8 depois de Zone8_ZoneEShips = C2: ZoneNature é PlanetarySystem com 74,69%](../assets/tutorials/oobn-pt/dark/06-evidence.png#only-dark)

3. Clique em **StarShip0(StarShip0)** na árvore e em **Sim** de novo. Mudar a atenção leva a evidência de Zone8
   para StarShip0 pelo que as duas seções compartilham, `Zone8_ZoneEShips` e `Zone8_ZoneFShips`.

    ![StarShip0 depois da mudança: HarmPotential é True com 57,45%](../assets/tutorials/oobn-pt/light/07-starship.png#only-light)
    ![StarShip0 depois da mudança: HarmPotential é True com 57,45%](../assets/tutorials/oobn-pt/dark/07-starship.png#only-dark)

A seção StarShip0 antes de qualquer evidência (o que ela mostra se você mudar a atenção para ela logo depois
de compilar) e depois das duas naves inimigas:

| Nó | Estado | Antes | Dado Zone8_ZoneEShips = C2 |
|---|---|---|---|
| Zone8_ZoneEShips | C2 | 2,41 % | 100,00 % |
| StarShip0_OperatorSpecies | Absurd | 86,07 % | 0,19 % |
| StarShip0_OperatorSpecies | Romulan | 2,72 % | 24,59 % |
| StarShip0_OperatorSpecies | Cardassian | 2,90 % | 37,62 % |
| StarShip0_StarshipClass | WarBird | 4,08 % | 35,92 % |
| StarShip0_CloakMode | True | 3,13 % | 24,05 % |
| StarShip0_HarmPotential | True | 8,12 % | **57,45 %** |

Antes da evidência, o estado mais provável de `OperatorSpecies` é `Absurd`: a maioria das zonas não tem nave
nenhuma. Duas naves inimigas tornam uma nave quase certa (`Absurd` cai para 0,19 %), provavelmente cardassiana
ou romulana, muitas vezes uma *warbird*, e a chance de ela atacar você sobe de 8,12 % para 57,45 %.

## Problemas conhecidos

- [#518](https://github.com/UnBBayes/unbbayes/issues/518): textos errados na interface em inglês (*left click*,
  *editting*).
- [#520](https://github.com/UnBBayes/unbbayes/issues/520): faltam quatro textos na tradução para o japonês.
- As instâncias não podem compartilhar os nós em círculo: por exemplo, se a saída de uma é a entrada de outra, ambas dependem da
  classe em volta, e nada ali liga esses nós. *Compilar* diz então o nome de um nó e das instâncias
  ([#4407](https://github.com/UnBBayes/unbbayes/issues/4407)).
- Na rede compilada, um nó `m` da instância `x` se chama `x_m`. Se outro nó recebe o mesmo nome, *Compilar* diz quais são os dois e
  para: dê outro nome a um deles ([#4422](https://github.com/UnBBayes/unbbayes/issues/4422)).
- [#522](https://github.com/UnBBayes/unbbayes/issues/522): a ordem das seções muda entre execuções.

## Próximos passos

- [Redes orientadas a objetos com a API](redes-orientadas-a-objetos-api.md): os mesmos passos em código
  Java.
- [Redes multisseccionadas](redes-multisseccionadas.md): seções, a hiperárvore e a
  mudança de atenção, na MSBN em que este modelo se compila.
