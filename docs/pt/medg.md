# Experimentar os grafos de decisão multi-entidade

Um modelo MEBN (veja [Um primeiro modelo MEBN e uma consulta](mebn.md)) responde "o que é provável?". Um
*grafo de decisão multi-entidade* (MEDG, *multi-entity decision graph*) responde também "o que devo fazer?": ele
acrescenta ao MEBN nós de **decisão** (as escolhas que você faz) e nós de **utilidade** (quanto você valoriza o
resultado). Para uma pergunta sobre uma decisão, o UnBBayes monta, a partir do modelo e dos fatos que você
carrega, um *diagrama de influência específico da situação* (SSID) e dá a utilidade esperada de cada escolha.
Neste tutorial você abre um pequeno modelo de pesca, carrega quatro anos de observações e pergunta quanto peixe
permitir pescar no Mar do Norte em 2015. Leva uns cinco minutos.

*In English: [Try multi-entity decision graphs](../tutorials/medg.md).
Sem o editor, em código Java: [Experimentar os grafos de decisão multi-entidade com a API](medg-api.md).*

!!! warning "Experimental"
    O plug-in MEDG é **experimental**: funciona nos passos abaixo, mas tem arestas (veja
    [Problemas conhecidos](#problemas-conhecidos)) e pode mudar. Use-o para experimentar a ideia, não para
    decisões importantes.

Antes de começar, [instale e execute o UnBBayes](instalar.md) e experimente
[Um primeiro modelo MEBN e uma consulta](mebn.md): esta página usa o mesmo editor MEBN. Os nomes de menus e
botões abaixo são os da interface em português; entre parênteses, os da interface em inglês. Os nomes do
plug-in, **SSID generator** e **PR-OWL 2 Decision**, aparecem em inglês em qualquer idioma.

<!-- tutorial-test: unbbayes.docs.MedgPageTest -->
<!-- MedgPageTest opens the same file with the same reader, loads the same observations, runs the same query
     with the SSID generator, and checks the three tables of this page and of docs/tutorials/medg.md (#681, #443). -->

!!! success "Verificado por um teste"
    As observações e cada número do passo 4 são recalculados a partir de `fisher.ubf` e `fisher.plm` a cada
    build por [`MedgPageTest`](../../modules/unbbayes.prs.medg/src/test/java/unbbayes/docs/MedgPageTest.java):
    os números que você vê são os que o UnBBayes calcula. Veja [Tutoriais](../tutorials/index.md) para os outros.

## Instale o plug-in MEDG

O MEDG precisa de outros dois plug-ins. Na [página de versões do GitHub](https://github.com/UnBBayes/unbbayes/releases),
baixe estes três e descompacte-os na pasta `plugins/` da sua pasta do UnBBayes:

- o plug-in MEBN, `unbbayes.prs.mebn-<versão>-dist.zip`;
- o plug-in PR-OWL 2 Protégé, `unbbayes.gui.mebn.ontology.protege-<versão>-dist.zip` (modelos MEDG são
  ontologias PR-OWL 2);
- o plug-in MEDG, `unbbayes.prs.medg-<versão>-dist.zip`.

Inicie o UnBBayes de novo (`unbbayes.sh`, ou `unbbayes.bat` no Windows).

## O modelo

A pasta do plug-in MEDG tem o exemplo em `examples/fisher/`
(`plugins/unbbayes.prs.medg-<versão>/examples/fisher/` na sua pasta do UnBBayes,
[`modules/unbbayes.prs.medg/release-examples/fisher/`](../../modules/unbbayes.prs.medg/release-examples/fisher/)
no código-fonte): o modelo, `fisher.ubf` com a sua ontologia `fisher.owl`, e as observações, `fisher.plm`.

Uma agência de pesca define, a cada ano, quanto peixe pode ser pescado num mar. A sua única MFrag,
**FisherMFrag**, tem, para um mar e um ano:

- **ActualFishVolume** (`Low`, `Medium`, `High`): quanto peixe há de fato. Depende do peixe e da pesca permitida
  no ano anterior;
- **ObservedFishVolume**: o que uma pesquisa conta, uma visão imprecisa do volume real;
- **AllowableCatchVolume** (`Low`, `Medium`, `High`), uma **decisão**: a pesca que a agência permite, escolhida
  depois de ver a pesquisa;
- **UtilitySea**, uma **utilidade**: quanto a pesca do ano vale para a agência. Neste exemplo ela olha só para
  a pesca: 100 para `High`, 1 para `Medium`, 0 para `Low`.

As observações citam um mar, NORTHSEA, e os anos de 2012 a 2016, cada um com o anterior. As pesquisas contaram:

| Ano | Volume de peixe observado |
|---|---|
| YEAR2012 | High |
| YEAR2013 | High |
| YEAR2014 | Medium |
| YEAR2015 | Low |

## 1. Abra o modelo

Escolha **Arquivo > Abrir...** (*File > Open...*) e abra `fisher.ubf`. O UnBBayes pergunta qual leitor usar:
escolha **PR-OWL 2 Decision** e clique em **OK**. (O outro leitor não conhece nós de decisão e de
utilidade.) O UnBBayes só pergunta quando o modelo tem esses nós; até o MEDG 0.1.1, ele perguntava para todo
arquivo `.ubf`.

![A pergunta "I/O extension conflict": "More than one I/O component can handle this file extension. Please, choose one.", com PR-OWL 2 Decision escolhido](../assets/tutorials/medg-pt/light/01-reader.png#only-light)
![A pergunta "I/O extension conflict": "More than one I/O component can handle this file extension. Please, choose one.", com PR-OWL 2 Decision escolhido](../assets/tutorials/medg-pt/dark/01-reader.png#only-dark)

O editor MEBN abre o modelo. Clique em **FisherMFrag** na árvore da MTheory para vê-la: a decisão é o
retângulo lilás, a utilidade o losango rosa.

![FisherMFrag: nós de contexto no alto, os nós de entrada ActualFishVolume(sea, tPrev) e AllowableCatchVolume(sea, tPrev), os nós residentes ActualFishVolume(sea, t) e ObservedFishVolume(sea, t), a decisão AllowableCatchVolume(sea, t) e a utilidade UtilitySea](../assets/tutorials/medg-pt/light/02-mtheory.png#only-light)
![FisherMFrag: nós de contexto no alto, os nós de entrada ActualFishVolume(sea, tPrev) e AllowableCatchVolume(sea, tPrev), os nós residentes ActualFishVolume(sea, t) e ObservedFishVolume(sea, t), a decisão AllowableCatchVolume(sea, t) e a utilidade UtilitySea](../assets/tutorials/medg-pt/dark/02-mtheory.png#only-dark)

Para acrescentar você mesmo um nó de decisão ou de utilidade, abra o último botão da paleta de nós (**...**): o MEDG acrescenta ali **Decision** e **Utility**, ao lado do **Identity node** do MEBN, cada um com seu ícone. Desde o MEDG 0.1.0, os ícones são desenhos SVG: ficam nítidos em qualquer escala de tela e acompanham o tema claro ou escuro.

![A lista ... da paleta de nós aberta: Utility, Identity node e Decision, cada um com seu ícone](../assets/tutorials/medg-pt/light/02-node-types.png#only-light)
![A lista ... da paleta de nós aberta: Utility, Identity node e Decision, cada um com seu ícone](../assets/tutorials/medg-pt/dark/02-node-types.png#only-dark)

## 2. Carregue as observações

O primeiro botão à direita de **KB: Default** é **Carregar Base de Conhecimento** (*Load Knowledge Base*):
clique nele, abra `fisher.plm` da mesma pasta e clique em **OK** na mensagem de que foi carregado. O modelo agora
conhece o mar, os anos e as quatro pesquisas da tabela acima.

## 3. Escolha o SSID generator

Clique em **Abrir Opções para MEBN** (*Open MEBN Options*, a engrenagem da barra de ferramentas), abra a aba
**Algoritmos de SSBN** (*SSBN Algorithm*), escolha **SSID generator** e clique em **Confirmar**. O algoritmo
padrão só monta redes bayesianas; o SSID generator mantém as decisões e utilidades e monta um diagrama de
influência.

![Opções para MEBN, aba Algoritmos de SSBN: SSID generator escolhido, ao lado de Algoritmo Padrão e Bayes-Ball Algorithm; abaixo, as opções do SSID, Ligar automaticamente as instâncias de nós de decisão desmarcada](../assets/tutorials/medg-pt/light/03-options.png#only-light)
![Opções para MEBN, aba Algoritmos de SSBN: SSID generator escolhido, ao lado de Algoritmo Padrão e Bayes-Ball Algorithm; abaixo, as opções do SSID, Ligar automaticamente as instâncias de nós de decisão desmarcada](../assets/tutorials/medg-pt/dark/03-options.png#only-dark)

## 4. Pergunte sobre a decisão de 2015

Clique no primeiro botão da barra de ferramentas, **Executar Query** (*Execute Query*). Selecione
**AllowableCatchVolume(sea, t)** e clique na seta verde. Escolha os argumentos, **NORTHSEA** para o mar e
**YEAR2015** para o ano, e clique no último botão, **Executar Query**.

O UnBBayes monta um diagrama de influência de 19 nós (o volume de peixe, a decisão de pesca e a utilidade de
cada ano de 2012 a 2016, e as pesquisas depois de 2012), compila-o e o abre numa janela com o nome da sua
pergunta, **SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)**. O desenho tem uma linha de nós por ano e abre na
decisão que você perguntou. A árvore de evidências à esquerda tem todos os nós; a figura a mostra com todos
fechados menos dois.

![A janela do SSID, com o título "SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)": na árvore de evidências, ActualFishVolume__NORTHSEA_YEAR2015 Low 99,66 % e AllowableCatchVolume__NORTHSEA_YEAR2015 High 400, Low 300, Medium 301; no desenho, a pesquisa, a decisão AllowableCatchVolume__NORTHSEA_YEAR2015 e a utilidade UtilitySea__NORTHSEA_YEAR2015 de 2015](../assets/tutorials/medg-pt/light/04-ssid.png#only-light)
![A janela do SSID, com o título "SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)": na árvore de evidências, ActualFishVolume__NORTHSEA_YEAR2015 Low 99,66 % e AllowableCatchVolume__NORTHSEA_YEAR2015 High 400, Low 300, Medium 301; no desenho, a pesquisa, a decisão AllowableCatchVolume__NORTHSEA_YEAR2015 e a utilidade UtilitySea__NORTHSEA_YEAR2015 de 2015](../assets/tutorials/medg-pt/dark/04-ssid.png#only-dark)

Para um nó de decisão a árvore mostra a **utilidade esperada** de cada escolha, dadas as observações, em vez de
uma probabilidade:

| Pesca permitida em 2015 | Utilidade esperada |
|---|---|
| High | 400 |
| Medium | 301 |
| Low | 300 |

Cada valor soma os nós de utilidade de todos os anos do diagrama, então só as diferenças importam: permitir uma
pesca `High` vale 100 a mais que `Low`, e `Medium` 1 a mais. A melhor escolha é a maior, `High`.

Os nós de chance mostram probabilidades, como numa SSBN. Depois de uma pesquisa `Low` em 2015, o peixe naquele
ano é quase certamente pouco:

| Estado | ActualFishVolume em 2015 |
|---|---|
| High | 0,16 % |
| Medium | 0,18 % |
| Low | 99,66 % |
| absurd | 0,00 % |

O peixe não muda a escolha, porque neste exemplo a utilidade olha só para a pesca. Dê a **UtilitySea** uma
tabela que olhe também para **ActualFishVolume** (uma pesca grande de um estoque pequeno vale menos) e as
observações passam a importar: é para esse tipo de compromisso que serve o MEDG.

## Problemas conhecidos

- Alguns nomes de nós têm o ano em minúsculas (`year2012`, `year2014`), embora o modelo e as observações escrevam
  `YEAR2012` ([#696](https://github.com/UnBBayes/unbbayes/issues/696)).
- Os nomes do plug-in (**SSID generator**, **PR-OWL 2 Decision**) aparecem em inglês em qualquer idioma: vêm do
  manifesto do plug-in, que não tem traduções ([#688](https://github.com/UnBBayes/unbbayes/issues/688)).
- A utilidade do exemplo olha só para a pesca, então `High` sempre ganha; o exemplo mostra como as peças se
  encaixam, não uma política de pesca real.

## Próximos passos

- [Experimentar os grafos de decisão multi-entidade com a API](medg-api.md): os mesmos passos em código Java.
- [Tomar uma decisão com um diagrama de influência](diagramas-de-influencia.md): decisões e utilidades numa única
  rede, sem MEBN.
- [Uma ontologia PR-OWL 2 no editor MEBN](prowl2.md): a linguagem de ontologias em que os modelos MEDG são
  escritos.
