# Redes multisseccionadas

Uma *rede bayesiana multisseccionada* (MSBN, *multiply-sectioned Bayesian network*) é uma rede grande cortada
em **seções**: redes menores que compartilham alguns nós. Cada seção pode ser construída, guardada e atualizada
sozinha, e a evidência passa de uma seção para outra pelos nós compartilhados quando você *muda a atenção*.
Neste tutorial você abre um modelo de Star Trek cortado em cinco seções, insere evidências em duas delas e vê
essas evidências chegarem a uma terceira. Leva uns quinze minutos.

*In English: [Multiply-sectioned networks](../tutorials/msbn.md).
Sem o editor, em código Java: [Redes multisseccionadas com a API](redes-multisseccionadas-api.md).*

Antes de começar, [instale e execute o UnBBayes](instalar.md) e leia
[Sua primeira rede bayesiana](primeira-rede.md): aqui você insere evidências e lê probabilidades do mesmo jeito.
Os nomes de menus e botões abaixo são os da interface em português; entre parênteses, os da interface em inglês.

<!-- tutorial-test: unbbayes.docs.MSBNPageTest -->
<!-- The test opens the same folder, reads the sections, shared nodes and probabilities tables from this page
     and from docs/tutorials/msbn.md, and checks them against the plug-in (#418, #443). -->

!!! success "Verificado por um teste"
    As seções, os nós que elas compartilham e cada probabilidade desta página são recalculados a partir da
    pasta `starTrek` a cada build por
    [`MSBNPageTest`](../../modules/unbbayes.prs.msbn/src/test/java/unbbayes/docs/MSBNPageTest.java):
    os números que você vê são os que o UnBBayes calcula.

## Instale o plug-in MSBN

MSBN é um plug-in. Na [página de releases do GitHub](https://github.com/UnBBayes/unbbayes/releases), baixe
`unbbayes.prs.msbn-<versão>-dist.zip` e descompacte-o na pasta `plugins/` da sua pasta do UnBBayes. Abra o
UnBBayes de novo: a barra de ferramentas ganha um botão para uma nova MSBN, e **Arquivo > Abrir...**
(*File > Open...*) passa a abrir uma pasta de arquivos `.net` como uma MSBN.

### Encontre o plug-in

Abra **Arquivo > Novo...** (*File > New...*): **MSBN** tem seu próprio ícone, ao lado de **BN**, do núcleo. Desde a MSBN 1.2.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![Arquivo > Novo... com BN e MSBN e seus ícones](../assets/tutorials/msbn-pt/light/00-menu.png#only-light)
![Arquivo > Novo... com BN e MSBN e seus ícones](../assets/tutorials/msbn-pt/dark/00-menu.png#only-dark)

## O modelo

Uma MSBN é uma **pasta**, com um arquivo `.net` por seção. A pasta do plug-in tem o exemplo
`examples/msbn/starTrek/` (`plugins/unbbayes.prs.msbn-<versão>/examples/msbn/starTrek/` na sua pasta do
UnBBayes,
[`modules/unbbayes.prs.msbn/examples/msbn/starTrek/`](../../modules/unbbayes.prs.msbn/examples/msbn/starTrek/)
no código-fonte). Você está numa nave. Outra nave, *StarShip0*, está na zona *Zone8*, e a distância dela até
você foi medida em três instantes, 21, 18 e 15 (o mais recente). Ela é uma ameaça?

| Seção | Seus nós |
|---|---|
| Zone8 | Zone8_CloakMode, Zone8_ZoneEShips, Zone8_ZoneFShips, Zone8_ZoneMD, Zone8_ZoneMDPrev, Zone8_ZoneNature |
| StarShip0 | DistanceTimeslice15_DistFromOwn, StarShip0_CloakMode, StarShip0_HarmPotential, StarShip0_OperatorSpecies, StarShip0_StarshipClass, Zone8_ZoneEShips, Zone8_ZoneFShips |
| DistanceTimeslice21 | DistanceTimeslice21_DistFromOwn, DistanceTimeslice21_DistFromOwnPrev |
| DistanceTimeslice18 | DistanceTimeslice18_DistFromOwn, DistanceTimeslice21_DistFromOwn |
| DistanceTimeslice15 | DistanceTimeslice15_DistFromOwn, DistanceTimeslice18_DistFromOwn |

- **Zone8**: que tipo de lugar é a zona (`ZoneNature`), quantas naves inimigas (`ZoneEShips`) e amigas
  (`ZoneFShips`) há nela, de `C0` (nenhuma) a `MoreThan3`, e a perturbação magnética.
- **StarShip0**: quem opera a nave (`OperatorSpecies`), a classe dela, se está camuflada e se pode fazer mal a
  você (`HarmPotential`), o que depende da classe e da distância agora. O estado `Absurd` quer dizer
  "não há nave".
- **DistanceTimeslice21, 18 e 15**: a distância até a nave em cada instante, dada a do instante anterior.

Um nó com o mesmo nome em dois arquivos é um nó só, **compartilhado** pelas duas seções. É assim que as seções
se ligam:

| Seções | Nós compartilhados |
|---|---|
| StarShip0 e Zone8 | Zone8_ZoneEShips, Zone8_ZoneFShips |
| DistanceTimeslice15 e StarShip0 | DistanceTimeslice15_DistFromOwn |
| DistanceTimeslice15 e DistanceTimeslice18 | DistanceTimeslice18_DistFromOwn |
| DistanceTimeslice18 e DistanceTimeslice21 | DistanceTimeslice21_DistFromOwn |

Uma rede orientada a objetos pode montar esta mesma MSBN a partir de classes, com cada seção sendo uma
instância de uma classe (veja [Redes orientadas a objetos](redes-orientadas-a-objetos.md)).

## 1. Abra a pasta

1. Escolha **Arquivo > Abrir...** (*File > Open...*). Na janela de arquivos, selecione a pasta `starTrek`
   (sem entrar nela) e clique em **Abrir** (*Open*).
2. A janela da MSBN se abre. À esquerda, a lista de seções, uma por arquivo; à direita, a primeira seção, como
   no editor de redes.

![A janela da MSBN: cinco seções listadas à esquerda, a primeira desenhada à direita](../assets/tutorials/msbn-pt/light/01-open.png#only-light)
![A janela da MSBN: cinco seções listadas à esquerda, a primeira desenhada à direita](../assets/tutorials/msbn-pt/dark/01-open.png#only-dark)

Clique numa seção da lista para vê-la. As seções aparecem na ordem em que o sistema operacional entrega os
arquivos ([#549](https://github.com/UnBBayes/unbbayes/issues/549)), então a sua lista pode vir em outra ordem.

## 2. Compile

Clique no terceiro botão acima da lista, **Compilar rede bayesiana** (*Compile Bayesian Network*). O UnBBayes
liga as seções numa árvore, a *hiperárvore*, pelos nós compartilhados, e compila cada uma. A lista vira essa
árvore, e uma seção, a *ativa*, mostra a árvore de evidências e os nós com suas probabilidades.

![A MSBN compilada: a hiperárvore de seções à esquerda, as probabilidades da seção ativa à direita](../assets/tutorials/msbn-pt/light/02-compiled.png#only-light)
![A MSBN compilada: a hiperárvore de seções à esquerda, as probabilidades da seção ativa à direita](../assets/tutorials/msbn-pt/dark/02-compiled.png#only-dark)

Só a seção ativa está atualizada. Para ler ou mudar outra seção, você muda a atenção para ela: o UnBBayes então
percorre a hiperárvore da seção ativa até ela, e cada seção passa à seguinte o que sabe sobre os nós que as duas
compartilham.

## 3. Mude a atenção para a zona

Na árvore, clique em **Zone8(Zone8)**. O UnBBayes pergunta *Mudar a atenção para esta seção?*: clique em
**Sim**.

![A pergunta "Mudar a atenção para esta seção?" com os botões Cancelar, Não e Sim](../assets/tutorials/msbn-pt/light/03-shift.png#only-light)
![A pergunta "Mudar a atenção para esta seção?" com os botões Cancelar, Não e Sim](../assets/tutorials/msbn-pt/dark/03-shift.png#only-dark)

## 4. Duas naves inimigas

Seus sensores contam duas naves inimigas na zona. Na árvore de evidências, em **Zone8_ZoneEShips**, clique duas
vezes em **C2** e depois em **Propagar as evidências** (*Propagate evidence*). Zone8 está atualizada: a zona
provavelmente é um sistema planetário.

![Zone8 depois de Zone8_ZoneEShips = C2: ZoneNature fica PlanetarySystem com 74,69%](../assets/tutorials/msbn-pt/light/04-zone.png#only-light)
![Zone8 depois de Zone8_ZoneEShips = C2: ZoneNature fica PlanetarySystem com 74,69%](../assets/tutorials/msbn-pt/dark/04-zone.png#only-dark)

StarShip0 ainda não sabe. Clique em **StarShip0(StarShip0)** na árvore e em **Sim**: a evidência chega a ela
pelos nós compartilhados `Zone8_ZoneEShips` e `Zone8_ZoneFShips`, e a chance de a nave fazer mal a você sobe de
8,12 % para 57,45 %.

![StarShip0 depois da mudança de atenção: HarmPotential fica True com 57,45%](../assets/tutorials/msbn-pt/light/05-starship.png#only-light)
![StarShip0 depois da mudança de atenção: HarmPotential fica True com 57,45%](../assets/tutorials/msbn-pt/dark/05-starship.png#only-dark)

## 5. A nave estava fora de alcance

Seus registros dizem que dois instantes atrás, no instante 21, a nave estava fora de alcance.

1. Clique em **DistanceTimeslice21(DistanceTimeslice21)** na árvore e em **Sim**.
2. Em **DistanceTimeslice21_DistFromOwn**, clique duas vezes em **OutOfRange** e depois em **Propagar as
   evidências**.

    ![DistanceTimeslice21 depois de DistanceTimeslice21_DistFromOwn = OutOfRange](../assets/tutorials/msbn-pt/light/06-distance.png#only-light)
    ![DistanceTimeslice21 depois de DistanceTimeslice21_DistFromOwn = OutOfRange](../assets/tutorials/msbn-pt/dark/06-distance.png#only-dark)

3. Clique em **StarShip0(StarShip0)** e em **Sim**. No caminho, a evidência passa por DistanceTimeslice18 e
   DistanceTimeslice15: uma nave que estava fora de alcance provavelmente ainda está longe, e é menos provável
   que faça mal a você.

    ![StarShip0 depois das duas evidências: HarmPotential fica True com 36,33%](../assets/tutorials/msbn-pt/light/07-starship-again.png#only-light)
    ![StarShip0 depois das duas evidências: HarmPotential fica True com 36,33%](../assets/tutorials/msbn-pt/dark/07-starship-again.png#only-dark)

A seção StarShip0 depois de compilar (o que ela mostra quando você muda a atenção para ela antes de qualquer
evidência) e depois de cada evidência:

| Nó | Estado | Antes | Duas naves inimigas | E fora de alcance no instante 21 |
|---|---|---|---|---|
| Zone8_ZoneEShips | C2 | 2,41 % | 100,00 % | 100,00 % |
| StarShip0_OperatorSpecies | Cardassian | 2,90 % | 37,62 % | 37,62 % |
| DistanceTimeslice15_DistFromOwn | Phaser2Range | 22,14 % | 22,14 % | 13,60 % |
| DistanceTimeslice15_DistFromOwn | OutOfRange | 18,81 % | 18,81 % | 43,93 % |
| StarShip0_HarmPotential | True | 8,12 % | 57,45 % | 36,33 % |

As naves inimigas mudam quem a nave é, mas não onde ela está; a distância antiga muda onde ela está, mas não
quem ela é. As duas evidências chegam a StarShip0 só pelos nós que ela compartilha com as vizinhas, e você obtém
os mesmos números que uma rede grande com todos os nós daria.

## Problemas conhecidos

- [#549](https://github.com/UnBBayes/unbbayes/issues/549): a ordem das seções depende do sistema operacional.
- Uma MSBN sempre usa o algoritmo de árvore de junção. Uma evidência incerta é inserida como verossimilhança, não como novas
  probabilidades, e não é possível observar um número: escolha um dos passos dele.
- Uma seção não pode ter decisões nem utilidades: *Compilar* diz qual é o nó e para.
- As seções não podem compartilhar os nós em círculo: *Compilar* diz o nome de um nó e das seções em que ele falta. Adicione-o ali ou
  junte seções ([#4407](https://github.com/UnBBayes/unbbayes/issues/4407)).
- As probabilidades foram comparadas com as da rede inteira em redes aleatórias com até 12 nós e quatro seções. Redes maiores não
  foram conferidas assim.

## Próximos passos

- [Redes multisseccionadas com a API](redes-multisseccionadas-api.md): os mesmos passos em código
  Java.
